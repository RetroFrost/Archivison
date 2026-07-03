package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

enum class ToolType {
    SELECT, WALL_SOLID, WALL_DOOR, WALL_WINDOW, FURNITURE_PLACE, PAINT_WALL
}

class ProjectViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: ProjectRepository
    val allProjects: StateFlow<List<HouseProject>>

    // Current selected project
    private val _currentProject = MutableStateFlow<HouseProject?>(null)
    val currentProject: StateFlow<HouseProject?> = _currentProject.asStateFlow()

    // Loaded project data
    private val _walls = MutableStateFlow<List<Wall>>(emptyList())
    val walls: StateFlow<List<Wall>> = _walls.asStateFlow()

    private val _furniture = MutableStateFlow<List<Furniture>>(emptyList())
    val furniture: StateFlow<List<Furniture>> = _furniture.asStateFlow()

    // Editor state
    val currentTool = MutableStateFlow(ToolType.SELECT)
    val selectedFurnitureTypeToPlace = MutableStateFlow(FurnitureType.COUCH)
    val selectedColorHex = MutableStateFlow("#3B82F6") // Primary Blue
    
    val selectedWall = MutableStateFlow<Wall?>(null)
    val selectedFurniture = MutableStateFlow<Furniture?>(null)

    // 1st Person Simulator Camera States
    val camX = MutableStateFlow(6f)
    val camY = MutableStateFlow(6f)
    val camZ = MutableStateFlow(1.5f) // eye level
    val camYaw = MutableStateFlow(0f)  // horizontal rotation
    val camPitch = MutableStateFlow(0f) // vertical look

    // Interaction prompt
    val interactivePrompt = MutableStateFlow<String?>(null)
    private var activeInteractiveId: String? = null
    private var activeInteractiveType: String? = null // "wall" or "furniture"

    init {
        val database = AppDatabase.getDatabase(application)
        repository = ProjectRepository(database.projectDao())
        allProjects = repository.allProjects.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        // Seed default templates if database is empty
        viewModelScope.launch {
            allProjects.collectLatest { list ->
                if (list.isEmpty()) {
                    seedDefaultTemplates()
                } else if (_currentProject.value == null && list.isNotEmpty()) {
                    // Auto-select first project
                    selectProject(list.first())
                }
            }
        }

        // Track what camera is looking at for first-person interaction
        viewModelScope.launch {
            combine(camX, camY, walls, furniture) { cx, cy, wList, fList ->
                findLookedAtObject(cx, cy, wList, fList)
            }.collect { result ->
                if (result != null) {
                    activeInteractiveId = result.id
                    activeInteractiveType = result.category
                    interactivePrompt.value = result.prompt
                } else {
                    activeInteractiveId = null
                    activeInteractiveType = null
                    interactivePrompt.value = null
                }
            }
        }
    }

    private fun findLookedAtObject(
        cx: Float,
        cy: Float,
        wList: List<Wall>,
        fList: List<Furniture>
    ): LookedAtResult? {
        // Find nearest doors within 2.0 meters
        val nearestDoor = wList.filter { it.type == WallType.DOOR }.map { wall ->
            val mx = (wall.x1 + wall.x2) / 2f
            val my = (wall.y1 + wall.y2) / 2f
            val dist = Math.hypot((cx - mx).toDouble(), (cy - my).toDouble()).toFloat()
            Pair(wall, dist)
        }.filter { it.second < 2.0f }.minByOrNull { it.second }

        if (nearestDoor != null) {
            val wall = nearestDoor.first
            val prompt = if (wall.isOpen) "Tap to Close Door" else "Tap to Open Door"
            return LookedAtResult(wall.id, "wall", prompt)
        }

        // Find nearest furniture (Lamps, TV, Picture Frame) within 2.0 meters
        val nearestFurniture = fList.filter { 
            it.type == FurnitureType.LAMP || it.type == FurnitureType.TV
        }.map { item ->
            val dist = Math.hypot((cx - item.x).toDouble(), (cy - item.y).toDouble()).toFloat()
            Pair(item, dist)
        }.filter { it.second < 2.0f }.minByOrNull { it.second }

        if (nearestFurniture != null) {
            val item = nearestFurniture.first
            val prompt = when (item.type) {
                FurnitureType.LAMP -> if (item.isOn) "Turn Lamp Off" else "Turn Lamp On"
                FurnitureType.TV -> if (item.isOn) "Turn TV Off" else "Turn TV On"
                else -> "Interact"
            }
            return LookedAtResult(item.id, "furniture", prompt)
        }

        return null
    }

    data class LookedAtResult(val id: String, val category: String, val prompt: String)

    fun selectProject(project: HouseProject) {
        _currentProject.value = project
        _walls.value = SerializationHelper.deserializeWalls(project.wallsRaw)
        _furniture.value = SerializationHelper.deserializeFurniture(project.furnitureRaw)
        
        // Reset camera to a reasonable starting position inside the bounds
        camX.value = project.width / 2f
        camY.value = project.height / 2f
        camYaw.value = 0f
        camPitch.value = 0f

        // Clear selection
        selectedWall.value = null
        selectedFurniture.value = null
    }

    fun createNewProject(name: String, desc: String, width: Float = 16f, height: Float = 16f) {
        viewModelScope.launch {
            val newProject = HouseProject(
                name = name,
                description = desc,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                width = width,
                height = height,
                wallsRaw = "",
                furnitureRaw = ""
            )
            val newId = repository.insertProject(newProject)
            selectProject(newProject.copy(id = newId))
        }
    }

    fun deleteCurrentProject() {
        val proj = _currentProject.value ?: return
        viewModelScope.launch {
            repository.deleteProject(proj)
            _currentProject.value = null
            _walls.value = emptyList()
            _furniture.value = emptyList()
        }
    }

    fun saveCurrentProject() {
        val proj = _currentProject.value ?: return
        viewModelScope.launch {
            val updated = proj.copy(
                wallsRaw = SerializationHelper.serializeWalls(_walls.value),
                furnitureRaw = SerializationHelper.serializeFurniture(_furniture.value),
                updatedAt = System.currentTimeMillis()
            )
            repository.updateProject(updated)
            _currentProject.value = updated
        }
    }

    // --- Wall placement ---
    fun addWall(x1: Float, y1: Float, x2: Float, y2: Float, type: WallType) {
        val newWall = Wall(
            id = UUID.randomUUID().toString(),
            x1 = x1,
            y1 = y1,
            x2 = x2,
            y2 = y2,
            type = type,
            colorHex = selectedColorHex.value
        )
        _walls.value = _walls.value + newWall
        saveCurrentProject()
    }

    fun deleteWall(wall: Wall) {
        _walls.value = _walls.value.filter { it.id != wall.id }
        if (selectedWall.value?.id == wall.id) {
            selectedWall.value = null
        }
        saveCurrentProject()
    }

    fun updateWallColor(wall: Wall, colorHex: String) {
        _walls.value = _walls.value.map {
            if (it.id == wall.id) it.copy(colorHex = colorHex) else it
        }
        saveCurrentProject()
    }

    fun toggleWallOpen(wall: Wall) {
        _walls.value = _walls.value.map {
            if (it.id == wall.id) it.copy(isOpen = !it.isOpen) else it
        }
        saveCurrentProject()
    }

    // --- Furniture operations ---
    fun addFurniture(x: Float, y: Float, type: FurnitureType) {
        val defaultColor = when (type) {
            FurnitureType.COUCH -> "#4F46E5" // Indigo
            FurnitureType.CHAIR -> "#10B981" // Emerald
            FurnitureType.TABLE -> "#F59E0B" // Amber
            FurnitureType.BED -> "#EC4899"   // Pink
            FurnitureType.LAMP -> "#EAB308"  // Yellow
            FurnitureType.PLANT -> "#22C55E" // Green
            FurnitureType.TV -> "#1E293B"    // Slate
            FurnitureType.CABINET -> "#8B5CF6" // Purple
            FurnitureType.WALL_PICTURE -> "#F43F5E" // Rose
        }

        val scale = when (type) {
            FurnitureType.COUCH -> Triple(1.8f, 0.9f, 0.8f)
            FurnitureType.CHAIR -> Triple(0.6f, 0.6f, 0.9f)
            FurnitureType.TABLE -> Triple(1.4f, 0.8f, 0.75f)
            FurnitureType.BED -> Triple(2.0f, 1.6f, 0.6f)
            FurnitureType.LAMP -> Triple(0.4f, 0.4f, 1.6f)
            FurnitureType.PLANT -> Triple(0.5f, 0.5f, 1.0f)
            FurnitureType.TV -> Triple(1.6f, 0.2f, 1.0f)
            FurnitureType.CABINET -> Triple(1.2f, 0.5f, 1.8f)
            FurnitureType.WALL_PICTURE -> Triple(1.0f, 0.1f, 0.8f)
        }

        val newF = Furniture(
            id = UUID.randomUUID().toString(),
            x = x,
            y = y,
            rotation = 0f,
            type = type,
            colorHex = defaultColor,
            scaleX = scale.first,
            scaleY = scale.second,
            scaleZ = scale.third
        )
        _furniture.value = _furniture.value + newF
        saveCurrentProject()
    }

    fun deleteFurniture(f: Furniture) {
        _furniture.value = _furniture.value.filter { it.id != f.id }
        if (selectedFurniture.value?.id == f.id) {
            selectedFurniture.value = null
        }
        saveCurrentProject()
    }

    fun updateFurnitureColor(f: Furniture, colorHex: String) {
        _furniture.value = _furniture.value.map {
            if (it.id == f.id) it.copy(colorHex = colorHex) else it
        }
        saveCurrentProject()
    }

    fun rotateFurniture(f: Furniture, angle: Float) {
        _furniture.value = _furniture.value.map {
            if (it.id == f.id) {
                var newRot = (it.rotation + angle) % 360f
                if (newRot < 0) newRot += 360f
                it.copy(rotation = newRot)
            } else it
        }
        saveCurrentProject()
    }

    fun moveFurniture(f: Furniture, newX: Float, newY: Float) {
        _furniture.value = _furniture.value.map {
            if (it.id == f.id) it.copy(x = newX, y = newY) else it
        }
        saveCurrentProject()
    }

    fun toggleFurnitureOn(f: Furniture) {
        _furniture.value = _furniture.value.map {
            if (it.id == f.id) it.copy(isOn = !it.isOn) else it
        }
        saveCurrentProject()
    }

    // First person interactions
    fun performActiveInteraction() {
        val id = activeInteractiveId ?: return
        val type = activeInteractiveType ?: return
        if (type == "wall") {
            val wall = _walls.value.find { it.id == id } ?: return
            toggleWallOpen(wall)
        } else if (type == "furniture") {
            val f = _furniture.value.find { it.id == id } ?: return
            toggleFurnitureOn(f)
        }
    }

    // Seeding templates
    private suspend fun seedDefaultTemplates() {
        // --- 1. Cozy Mountain Cabin ---
        val cabinWalls = listOf(
            Wall("cw1", 2f, 2f, 10f, 2f, WallType.SOLID, "#8B5A2B"), // Back Wall (rustic log wood color)
            Wall("cw2", 2f, 2f, 2f, 10f, WallType.SOLID, "#8B5A2B"), // Left Wall
            Wall("cw3", 10f, 2f, 10f, 10f, WallType.SOLID, "#8B5A2B"), // Right Wall
            // Front wall divided with window and door
            Wall("cw4_1", 2f, 10f, 5f, 10f, WallType.SOLID, "#8B5A2B"),
            Wall("cw4_2", 5f, 10f, 7f, 10f, WallType.DOOR, "#5C4033", isOpen = false), // Dark brown cabin door
            Wall("cw4_3", 7f, 10f, 10f, 10f, WallType.WINDOW, "#8B5A2B"),
            // Interior divider for bathroom/closet
            Wall("cw_div1", 2f, 6f, 6f, 6f, WallType.SOLID, "#8B5A2B"),
            Wall("cw_div2", 6f, 6f, 6f, 2f, WallType.SOLID, "#8B5A2B"),
            Wall("cw_div3", 6f, 4f, 6f, 6f, WallType.DOOR, "#5C4033", isOpen = true)
        )

        val cabinFurniture = listOf(
            Furniture("cf1", 4f, 4f, 0f, FurnitureType.BED, "#CD853F", 1.8f, 1.4f, 0.6f, false), // Wood Bed
            Furniture("cf2", 8f, 5f, 270f, FurnitureType.COUCH, "#8B0000", 1.8f, 0.9f, 0.8f, false), // Dark Red Couch
            Furniture("cf3", 9.5f, 5f, 90f, FurnitureType.TV, "#1C1C1C", 1.4f, 0.15f, 0.9f, false), // TV
            Furniture("cf4", 9f, 3f, 0f, FurnitureType.LAMP, "#FFD700", 0.3f, 0.3f, 1.6f, true), // Golden lamp (On!)
            Furniture("cf5", 8f, 9f, 0f, FurnitureType.PLANT, "#2E8B57", 0.5f, 0.5f, 1.1f, false), // Pine green plant
            Furniture("cf6", 4f, 8f, 0f, FurnitureType.TABLE, "#A0522D", 1.2f, 0.8f, 0.7f, false), // Dinner table
            Furniture("cf7", 4f, 7.2f, 0f, FurnitureType.CHAIR, "#A0522D", 0.5f, 0.5f, 0.85f, false) // Dining chair
        )

        val cabinProject = HouseProject(
            name = "Cozy Log Cabin",
            description = "A compact, warm mountain escape with premium log-wood walls, separate bedroom layout, and custom light-source interaction.",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis() - 2000,
            width = 12f,
            height = 12f,
            wallsRaw = SerializationHelper.serializeWalls(cabinWalls),
            furnitureRaw = SerializationHelper.serializeFurniture(cabinFurniture),
            isTemplate = true
        )

        // --- 2. Modern Glass Penthouse ---
        val villaWalls = listOf(
            Wall("vw1", 2f, 2f, 14f, 2f, WallType.SOLID, "#E5E7EB"), // Clean concrete light wall
            Wall("vw2", 2f, 2f, 2f, 14f, WallType.WINDOW, "#1F2937"), // Massive glass panel wall
            Wall("vw3", 14f, 2f, 14f, 14f, WallType.SOLID, "#E5E7EB"),
            Wall("vw4_1", 2f, 14f, 7f, 14f, WallType.SOLID, "#E5E7EB"),
            Wall("vw4_2", 7f, 14f, 9f, 14f, WallType.DOOR, "#3B82F6", isOpen = false), // Modern visual blue glass door
            Wall("vw4_3", 9f, 14f, 14f, 14f, WallType.WINDOW, "#1F2937"),
            // Sleek interior central divider
            Wall("vw_div1", 8f, 5f, 8f, 11f, WallType.SOLID, "#1F2937") // Charcoal separator
        )

        val villaFurniture = listOf(
            Furniture("vf1", 5f, 5f, 180f, FurnitureType.COUCH, "#F3F4F6", 2.2f, 1.0f, 0.75f, false), // Luxury White Couch
            Furniture("vf2", 5f, 7f, 0f, FurnitureType.TABLE, "#374151", 1.6f, 0.9f, 0.75f, false), // Marble coffee table
            Furniture("vf3", 7.8f, 8f, 270f, FurnitureType.TV, "#0F172A", 1.8f, 0.1f, 1.1f, true), // Large TV (On!)
            Furniture("vf4", 11f, 4f, 90f, FurnitureType.BED, "#3B82F6", 2.1f, 1.8f, 0.65f, false), // Royal blue bed
            Furniture("vf5", 13f, 3f, 0f, FurnitureType.LAMP, "#EAB308", 0.4f, 0.4f, 1.8f, false), // Modern black fixture lamp
            Furniture("vf6", 3f, 12f, 0f, FurnitureType.PLANT, "#10B981", 0.6f, 0.6f, 1.4f, false), // Tall fiddle leaf plant
            Furniture("vf7", 12f, 10f, 90f, FurnitureType.CABINET, "#4B5563", 1.5f, 0.5f, 1.6f, false) // Minimalist glass wardrobe
        )

        val villaProject = HouseProject(
            name = "Modernist Villa",
            description = "Spacious luxury estate showcasing sleek charcoal partitions, wall-to-wall viewing glass, custom ambient lamps, and active media setups.",
            createdAt = System.currentTimeMillis() + 1000,
            updatedAt = System.currentTimeMillis() - 1000,
            width = 16f,
            height = 16f,
            wallsRaw = SerializationHelper.serializeWalls(villaWalls),
            furnitureRaw = SerializationHelper.serializeFurniture(villaFurniture),
            isTemplate = true
        )

        // --- 3. Compact Studio Loft ---
        val studioWalls = listOf(
            Wall("sw1", 1f, 1f, 9f, 1f, WallType.SOLID, "#F5F5DC"), // Warm cream solid walls
            Wall("sw2", 1f, 1f, 1f, 13f, WallType.SOLID, "#F5F5DC"),
            Wall("sw3", 9f, 1f, 9f, 13f, WallType.SOLID, "#F5F5DC"),
            Wall("sw4_1", 1f, 13f, 4f, 13f, WallType.SOLID, "#F5F5DC"),
            Wall("sw4_2", 4f, 13f, 6f, 13f, WallType.DOOR, "#8B7D6B", isOpen = false), // Warm wooden door
            Wall("sw4_3", 6f, 13f, 9f, 13f, WallType.WINDOW, "#F5F5DC")
        )

        val studioFurniture = listOf(
            Furniture("sf1", 3f, 3f, 0f, FurnitureType.BED, "#8A2BE2", 1.9f, 1.2f, 0.6f, false), // Compact Bed
            Furniture("sf2", 6.5f, 5f, 90f, FurnitureType.COUCH, "#D2691E", 1.5f, 0.8f, 0.7f, false), // Terracotta couch
            Furniture("sf3", 8.8f, 5f, 270f, FurnitureType.TV, "#111827", 1.2f, 0.1f, 0.8f, false), // Wall-mounted TV
            Furniture("sf4", 5f, 9f, 0f, FurnitureType.TABLE, "#DEB887", 1.0f, 0.6f, 0.75f, false), // Bistro study table
            Furniture("sf5", 5f, 9.7f, 180f, FurnitureType.CHAIR, "#DEB887", 0.5f, 0.5f, 0.8f, false), // Bistro chair
            Furniture("sf6", 2f, 11f, 0f, FurnitureType.PLANT, "#059669", 0.4f, 0.4f, 0.8f, false), // Succulent table plant
            Furniture("sf7", 1.5f, 7f, 0f, FurnitureType.LAMP, "#FBBF24", 0.3f, 0.3f, 1.5f, true)  // Task light (On!)
        )

        val studioProject = HouseProject(
            name = "Smart Urban Studio",
            description = "Highly optimized, open-concept layout tailored for modern micro-living, packing multi-functional spaces, task illumination, and study nooks.",
            createdAt = System.currentTimeMillis() + 2000,
            updatedAt = System.currentTimeMillis(),
            width = 10f,
            height = 14f,
            wallsRaw = SerializationHelper.serializeWalls(studioWalls),
            furnitureRaw = SerializationHelper.serializeFurniture(studioFurniture),
            isTemplate = true
        )

        // Insert into database
        val cId = repository.insertProject(cabinProject)
        val vId = repository.insertProject(villaProject)
        val sId = repository.insertProject(studioProject)

        // Select the Cozy Cabin by default
        selectProject(cabinProject.copy(id = cId))
    }
}
