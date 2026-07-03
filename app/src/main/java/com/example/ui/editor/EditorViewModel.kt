package com.example.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.Furniture
import com.example.data.FurnitureType
import com.example.data.HouseProject
import com.example.data.ProjectRepository
import com.example.data.SerializationHelper
import com.example.data.Wall
import com.example.data.WallType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

enum class EditorMode {
    FLOORPLAN_2D, VIEW_3D, FIRST_PERSON
}

enum class ToolType {
    SELECT, WALL, DOOR, WINDOW, CHAIR, TABLE, BED, PLANT
}

class EditorViewModel(
    private val projectId: Long,
    private val repository: ProjectRepository
) : ViewModel() {

    private val _project = MutableStateFlow<HouseProject?>(null)
    val project: StateFlow<HouseProject?> = _project.asStateFlow()

    private val _walls = MutableStateFlow<List<Wall>>(emptyList())
    val walls: StateFlow<List<Wall>> = _walls.asStateFlow()

    private val _furniture = MutableStateFlow<List<Furniture>>(emptyList())
    val furniture: StateFlow<List<Furniture>> = _furniture.asStateFlow()

    private val _editorMode = MutableStateFlow(EditorMode.FLOORPLAN_2D)
    val editorMode: StateFlow<EditorMode> = _editorMode.asStateFlow()

    private val _selectedTool = MutableStateFlow(ToolType.SELECT)
    val selectedTool: StateFlow<ToolType> = _selectedTool.asStateFlow()

    private val _selectedObjectId = MutableStateFlow<String?>(null)
    val selectedObjectId: StateFlow<String?> = _selectedObjectId.asStateFlow()
    
    // For drawing walls
    private val _tempWallStart = MutableStateFlow<Pair<Float, Float>?>(null)
    val tempWallStart: StateFlow<Pair<Float, Float>?> = _tempWallStart.asStateFlow()

    init {
        loadProject()
    }

    private fun loadProject() {
        viewModelScope.launch {
            val proj = repository.getProjectById(projectId)
            if (proj != null) {
                _project.value = proj
                _walls.value = SerializationHelper.deserializeWalls(proj.wallsRaw)
                _furniture.value = SerializationHelper.deserializeFurniture(proj.furnitureRaw)
            }
        }
    }

    private fun saveProject() {
        val proj = _project.value ?: return
        val currentWalls = _walls.value
        val currentFurn = _furniture.value
        
        val updatedProj = proj.copy(
            wallsRaw = SerializationHelper.serializeWalls(currentWalls),
            furnitureRaw = SerializationHelper.serializeFurniture(currentFurn),
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.updateProject(updatedProj)
            _project.value = updatedProj
        }
    }

    fun setMode(mode: EditorMode) {
        _editorMode.value = mode
        if (mode != EditorMode.FLOORPLAN_2D) {
            _selectedTool.value = ToolType.SELECT
            _tempWallStart.value = null
        }
    }

    fun setTool(tool: ToolType) {
        _selectedTool.value = tool
        _selectedObjectId.value = null
        _tempWallStart.value = null
    }

    fun selectObject(id: String?) {
        _selectedObjectId.value = id
    }

    fun onCanvasClick(x: Float, y: Float) {
        when (_selectedTool.value) {
            ToolType.SELECT -> {
                val hitWall = _walls.value.find { distanceToLine(x, y, it.x1, it.y1, it.x2, it.y2) < 20f }
                if (hitWall != null) {
                    selectObject(hitWall.id)
                    return
                }
                
                val hitFurniture = _furniture.value.find { Math.hypot((it.x - x).toDouble(), (it.y - y).toDouble()) < 30f }
                if (hitFurniture != null) {
                    selectObject(hitFurniture.id)
                    return
                }
                selectObject(null)
            }
            ToolType.WALL -> {
                val start = _tempWallStart.value
                if (start == null) {
                    _tempWallStart.value = Pair(x, y)
                } else {
                    val newWall = Wall(
                        id = UUID.randomUUID().toString(),
                        x1 = start.first,
                        y1 = start.second,
                        x2 = x,
                        y2 = y,
                        type = WallType.SOLID
                    )
                    _walls.value = _walls.value + newWall
                    saveProject()
                    _tempWallStart.value = Pair(x, y)
                }
            }
            else -> {
                val (type, furnType) = when (_selectedTool.value) {
                    ToolType.DOOR -> Pair(WallType.DOOR, null)
                    ToolType.WINDOW -> Pair(WallType.WINDOW, null)
                    ToolType.CHAIR -> Pair(null, FurnitureType.CHAIR)
                    ToolType.TABLE -> Pair(null, FurnitureType.TABLE)
                    ToolType.BED -> Pair(null, FurnitureType.BED)
                    ToolType.PLANT -> Pair(null, FurnitureType.PLANT)
                    else -> Pair(null, FurnitureType.CHAIR)
                }
                
                if (type != null) {
                    // Adding Door/Window as a Wall segment for simplicity
                    val newWall = Wall(
                        id = UUID.randomUUID().toString(),
                        x1 = x - 25f,
                        y1 = y,
                        x2 = x + 25f,
                        y2 = y,
                        type = type
                    )
                    _walls.value = _walls.value + newWall
                } else if (furnType != null) {
                    val newFurn = Furniture(
                        id = UUID.randomUUID().toString(),
                        x = x,
                        y = y,
                        rotation = 0f,
                        type = furnType
                    )
                    _furniture.value = _furniture.value + newFurn
                }
                saveProject()
                _selectedTool.value = ToolType.SELECT
            }
        }
    }
    
    fun deleteSelected() {
        val selectedId = _selectedObjectId.value ?: return
        if (_walls.value.any { it.id == selectedId }) {
            _walls.value = _walls.value.filter { it.id != selectedId }
            saveProject()
        }
        if (_furniture.value.any { it.id == selectedId }) {
            _furniture.value = _furniture.value.filter { it.id != selectedId }
            saveProject()
        }
        _selectedObjectId.value = null
    }

    private fun distanceToLine(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val a = px - x1
        val b = py - y1
        val c = x2 - x1
        val d = y2 - y1
        val dot = a * c + b * d
        val lenSq = c * c + d * d
        val param = if (lenSq != 0f) dot / lenSq else -1f
        val xx = if (param < 0) x1 else if (param > 1) x2 else x1 + param * c
        val yy = if (param < 0) y1 else if (param > 1) y2 else y1 + param * d
        val dx = px - xx
        val dy = py - yy
        return Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
    }
}

class EditorViewModelFactory(
    private val projectId: Long,
    private val repository: ProjectRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(EditorViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return EditorViewModel(projectId, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
