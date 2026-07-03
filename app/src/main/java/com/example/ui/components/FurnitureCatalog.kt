package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FurnitureType
import com.example.ui.ProjectViewModel
import com.example.ui.ToolType

@Composable
fun FurnitureCatalog(
    viewModel: ProjectViewModel,
    modifier: Modifier = Modifier
) {
    val currentTool by viewModel.currentTool.collectAsState()
    val selectedFurnitureType by viewModel.selectedFurnitureTypeToPlace.collectAsState()
    val selectedColorHex by viewModel.selectedColorHex.collectAsState()
    val selectedFurniture by viewModel.selectedFurniture.collectAsState()
    val selectedWall by viewModel.selectedWall.collectAsState()

    // Premium Color Palette
    val colorsList = listOf(
        "#E5E7EB" to "Alabaster White",
        "#1E293B" to "Carbon Gray",
        "#8B5A2B" to "Walnut Wood",
        "#059669" to "Forest Green",
        "#3B82F6" to "Sapphire Blue",
        "#F59E0B" to "Golden Amber",
        "#F43F5E" to "Crimson Rose",
        "#8B5CF6" to "Royal Purple"
    )

    val tools = listOf(
        ToolItem(ToolType.SELECT, Icons.Default.PanTool, "Select"),
        ToolItem(ToolType.WALL_SOLID, Icons.Default.Straight, "Wall"),
        ToolItem(ToolType.WALL_DOOR, Icons.Default.SensorDoor, "Door"),
        ToolItem(ToolType.WALL_WINDOW, Icons.Default.Window, "Window"),
        ToolItem(ToolType.FURNITURE_PLACE, Icons.Default.Chair, "Interior"),
        ToolItem(ToolType.PAINT_WALL, Icons.Default.FormatPaint, "Paint")
    )

    val furnitureOptions = listOf(
        FurnitureCatalogItem(FurnitureType.COUCH, Icons.Default.SingleBed, "Couch"),
        FurnitureCatalogItem(FurnitureType.TABLE, Icons.Default.TableRestaurant, "Table"),
        FurnitureCatalogItem(FurnitureType.CHAIR, Icons.Default.Chair, "Chair"),
        FurnitureCatalogItem(FurnitureType.BED, Icons.Default.Bed, "Bed"),
        FurnitureCatalogItem(FurnitureType.LAMP, Icons.Default.Lightbulb, "Lamp"),
        FurnitureCatalogItem(FurnitureType.PLANT, Icons.Default.LocalFlorist, "Plant"),
        FurnitureCatalogItem(FurnitureType.TV, Icons.Default.Tv, "Widescreen TV"),
        FurnitureCatalogItem(FurnitureType.CABINET, Icons.Default.Kitchen, "Cabinet"),
        FurnitureCatalogItem(FurnitureType.WALL_PICTURE, Icons.Default.Wallpaper, "Art")
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
        border = BorderStroke(1.dp, Color(0xFF334155)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Tool Selection Row
            Column {
                Text(
                    text = "DESIGN TOOLBOX",
                    color = Color(0xFF38BDF8),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(tools) { item ->
                        val isSel = currentTool == item.type
                        CustomFilterChip(
                            selected = isSel,
                            onClick = {
                                viewModel.currentTool.value = item.type
                                // Clear selections when changing tools to avoid confusion
                                if (item.type != ToolType.SELECT) {
                                    viewModel.selectedWall.value = null
                                    viewModel.selectedFurniture.value = null
                                }
                            },
                            label = item.label,
                            icon = item.icon,
                            selectedColor = Color(0xFF38BDF8),
                            modifier = Modifier.testTag("tool_chip_${item.type.name.lowercase()}")
                        )
                    }
                }
            }

            // 2. Conditional: Furniture Catalogue Options
            if (currentTool == ToolType.FURNITURE_PLACE) {
                Column {
                    Text(
                        text = "FURNITURE CATALOGUE",
                        color = Color(0xFF38BDF8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(furnitureOptions) { item ->
                            val isSel = selectedFurnitureType == item.type
                            CustomFilterChip(
                                selected = isSel,
                                onClick = { viewModel.selectedFurnitureTypeToPlace.value = item.type },
                                label = item.label,
                                icon = item.icon,
                                selectedColor = Color(0xFFFBBF24) // Golden Amber for interior furniture placement
                            )
                        }
                    }
                }
            }

            // 3. Dynamic Inspector Palette OR Selection recolor
            val isEditing = selectedWall != null || selectedFurniture != null || currentTool == ToolType.PAINT_WALL
            if (isEditing) {
                Column {
                    Text(
                        text = if (selectedWall != null) "PAINT WALL SEGMENT"
                               else if (selectedFurniture != null) "RECOLOR INTERIOR ITEM"
                               else "WALL PAINTING PALETTE",
                        color = Color(0xFF10B981), // Green highlight for paint/recolor action
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(colorsList) { (hex, name) ->
                                val isSelectedColor = selectedColorHex == hex
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .background(Color(android.graphics.Color.parseColor(hex)), CircleShape)
                                        .border(
                                            width = if (isSelectedColor) 2.5.dp else 1.dp,
                                            color = if (isSelectedColor) Color.White else Color(0xFF334155),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            viewModel.selectedColorHex.value = hex
                                            // Real-time repaint
                                            selectedWall?.let { viewModel.updateWallColor(it, hex) }
                                            selectedFurniture?.let { viewModel.updateFurnitureColor(it, hex) }
                                        }
                                )
                            }
                        }

                        // Label
                        Text(
                            text = colorsList.find { it.first == selectedColorHex }?.second ?: "Custom",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

data class ToolItem(val type: ToolType, val icon: ImageVector, val label: String)
data class FurnitureCatalogItem(val type: FurnitureType, val icon: ImageVector, val label: String)
