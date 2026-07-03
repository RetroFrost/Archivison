package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.ProjectViewModel
import com.example.ui.ToolType
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlueprintPlanner(
    viewModel: ProjectViewModel,
    modifier: Modifier = Modifier
) {
    val walls by viewModel.walls.collectAsState()
    val furniture by viewModel.furniture.collectAsState()
    val currentTool by viewModel.currentTool.collectAsState()
    val selectedFurnitureType by viewModel.selectedFurnitureTypeToPlace.collectAsState()
    val selectedColorHex by viewModel.selectedColorHex.collectAsState()
    val selectedWall by viewModel.selectedWall.collectAsState()
    val selectedFurniture by viewModel.selectedFurniture.collectAsState()
    val currentProject by viewModel.currentProject.collectAsState()

    val proj = currentProject ?: return

    // Screen draw state
    var firstWallPoint by remember { mutableStateOf<Offset?>(null) }
    var hoveredCell by remember { mutableStateOf<Offset?>(null) }

    val gridWidth = proj.width
    val gridHeight = proj.height

    Card(
        modifier = modifier
            .fillMaxSize()
            .padding(8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)), // Architectural drafting table color
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF334155))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Blueprint toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "BLUEPRINT DRAFTSMAN",
                        color = Color(0xFF38BDF8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = when (currentTool) {
                            ToolType.SELECT -> "SELECT & EDIT: Tap elements to inspect / move / recolor"
                            ToolType.WALL_SOLID -> "WALL DRAW: Tap start grid, then tap end grid"
                            ToolType.WALL_DOOR -> "DOOR DRAW: Tap start, then tap end to place opening door"
                            ToolType.WALL_WINDOW -> "WINDOW DRAW: Tap start, then tap end to place architectural glass"
                            ToolType.FURNITURE_PLACE -> "PLACE FURNITURE: Tap cell to place ${selectedFurnitureType.name}"
                            ToolType.PAINT_WALL -> "PAINT RECOLOR: Tap any wall segment to paint it ${selectedColorHex}"
                        },
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }

                if (firstWallPoint != null) {
                    Button(
                        onClick = { firstWallPoint = null },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Cancel Line", fontSize = 11.sp)
                    }
                }
            }

            // Grid draft area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0F172A)) // Blueprint background
                        .testTag("blueprint_canvas")
                        .pointerInput(proj.id) {
                            detectTapGestures { offset ->
                                val canvasWidth = size.width
                                val canvasHeight = size.height

                                // Calculate scale
                                val paddingRatio = 0.05f
                                val drawWidth = canvasWidth * (1f - paddingRatio * 2)
                                val drawHeight = canvasHeight * (1f - paddingRatio * 2)

                                val scaleX = drawWidth / gridWidth
                                val scaleY = drawHeight / gridHeight
                                val scale = minOf(scaleX, scaleY)

                                val startOffsetX = (canvasWidth - gridWidth * scale) / 2f
                                val startOffsetY = (canvasHeight - gridHeight * scale) / 2f

                                // Translate click to world coordinates
                                val worldX = (offset.x - startOffsetX) / scale
                                val worldY = (offset.y - startOffsetY) / scale

                                // Snap to nearest 0.5 units
                                val snappedX = Math.round(worldX * 2f) / 2f
                                val snappedY = Math.round(worldY * 2f) / 2f

                                if (snappedX in 0f..gridWidth && snappedY in 0f..gridHeight) {
                                    when (currentTool) {
                                        ToolType.SELECT -> {
                                            // Check if tapped a furniture item
                                            val clickedFurniture = furniture.find { f ->
                                                Math.hypot(
                                                    (f.x - worldX).toDouble(),
                                                    (f.y - worldY).toDouble()
                                                ) < 0.8f
                                            }
                                            if (clickedFurniture != null) {
                                                viewModel.selectedFurniture.value = clickedFurniture
                                                viewModel.selectedWall.value = null
                                            } else {
                                                // Check if tapped a wall segment
                                                val clickedWall = walls.find { wall ->
                                                    distanceToSegment(
                                                        worldX,
                                                        worldY,
                                                        wall.x1,
                                                        wall.y1,
                                                        wall.x2,
                                                        wall.y2
                                                    ) < 0.4f
                                                }
                                                if (clickedWall != null) {
                                                    viewModel.selectedWall.value = clickedWall
                                                    viewModel.selectedFurniture.value = null
                                                } else {
                                                    viewModel.selectedWall.value = null
                                                    viewModel.selectedFurniture.value = null
                                                }
                                            }
                                        }

                                        ToolType.WALL_SOLID, ToolType.WALL_DOOR, ToolType.WALL_WINDOW -> {
                                            val first = firstWallPoint
                                            if (first == null) {
                                                firstWallPoint = Offset(snappedX, snappedY)
                                            } else {
                                                if (first.x != snappedX || first.y != snappedY) {
                                                    val type = when (currentTool) {
                                                        ToolType.WALL_DOOR -> WallType.DOOR
                                                        ToolType.WALL_WINDOW -> WallType.WINDOW
                                                        else -> WallType.SOLID
                                                    }
                                                    viewModel.addWall(
                                                        first.x,
                                                        first.y,
                                                        snappedX,
                                                        snappedY,
                                                        type
                                                    )
                                                }
                                                firstWallPoint = null
                                            }
                                        }

                                        ToolType.FURNITURE_PLACE -> {
                                            viewModel.addFurniture(
                                                snappedX,
                                                snappedY,
                                                selectedFurnitureType
                                            )
                                        }

                                        ToolType.PAINT_WALL -> {
                                            val wallToPaint = walls.find { wall ->
                                                distanceToSegment(
                                                    worldX,
                                                    worldY,
                                                    wall.x1,
                                                    wall.y1,
                                                    wall.x2,
                                                    wall.y2
                                                ) < 0.5f
                                            }
                                            if (wallToPaint != null) {
                                                viewModel.updateWallColor(
                                                    wallToPaint,
                                                    selectedColorHex
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    val canvasWidth = size.width
                    val canvasHeight = size.height

                    // Drawing boundaries padding
                    val paddingRatio = 0.05f
                    val drawWidth = canvasWidth * (1f - paddingRatio * 2)
                    val drawHeight = canvasHeight * (1f - paddingRatio * 2)

                    val scaleX = drawWidth / gridWidth
                    val scaleY = drawHeight / gridHeight
                    val scale = minOf(scaleX, scaleY)

                    val startOffsetX = (canvasWidth - gridWidth * scale) / 2f
                    val startOffsetY = (canvasHeight - gridHeight * scale) / 2f

                    // Helper projection lambda
                    val toOffset = { x: Float, y: Float ->
                        Offset(startOffsetX + x * scale, startOffsetY + y * scale)
                    }

                    // 1. Draw architectural grid lines
                    for (i in 0..gridWidth.toInt()) {
                        val strokeAlpha = if (i % 5 == 0) 0.35f else 0.15f
                        drawLine(
                            color = Color(0xFF38BDF8).copy(alpha = strokeAlpha),
                            start = toOffset(i.toFloat(), 0f),
                            end = toOffset(i.toFloat(), gridHeight),
                            strokeWidth = if (i % 5 == 0) 1.5.dp.toPx() else 0.5.dp.toPx()
                        )
                    }
                    for (j in 0..gridHeight.toInt()) {
                        val strokeAlpha = if (j % 5 == 0) 0.35f else 0.15f
                        drawLine(
                            color = Color(0xFF38BDF8).copy(alpha = strokeAlpha),
                            start = toOffset(0f, j.toFloat()),
                            end = toOffset(gridWidth, j.toFloat()),
                            strokeWidth = if (j % 5 == 0) 1.5.dp.toPx() else 0.5.dp.toPx()
                        )
                    }

                    // 2. Draw outer workspace border
                    drawRect(
                        color = Color(0xFF38BDF8).copy(alpha = 0.3f),
                        topLeft = toOffset(0f, 0f),
                        size = Size(gridWidth * scale, gridHeight * scale),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(10f, 10f),
                                0f
                            )
                        )
                    )

                    // 3. Draw active wall segment being placed (pre-visualization)
                    val first = firstWallPoint
                    if (first != null) {
                        drawCircle(
                            color = Color(0xFF38BDF8),
                            radius = 6.dp.toPx(),
                            center = toOffset(first.x, first.y)
                        )
                    }

                    // 4. Draw placed walls
                    walls.forEach { wall ->
                        val start = toOffset(wall.x1, wall.y1)
                        val end = toOffset(wall.x2, wall.y2)

                        val isSel = selectedWall?.id == wall.id
                        val color = if (isSel) Color(0xFFF43F5E) else try {
                            Color(android.graphics.Color.parseColor(wall.colorHex))
                        } catch (e: Exception) {
                            Color.LightGray
                        }

                        when (wall.type) {
                            WallType.SOLID -> {
                                drawLine(
                                    color = color,
                                    start = start,
                                    end = end,
                                    strokeWidth = if (isSel) 8.dp.toPx() else 6.dp.toPx()
                                )
                            }

                            WallType.WINDOW -> {
                                // Double lines representing architect window glass
                                drawLine(
                                    color = color.copy(alpha = 0.6f),
                                    start = start,
                                    end = end,
                                    strokeWidth = 6.dp.toPx()
                                )
                                drawLine(
                                    color = Color(0xFF38BDF8),
                                    start = start,
                                    end = end,
                                    strokeWidth = 2.dp.toPx()
                                )
                            }

                            WallType.DOOR -> {
                                // Draw wall ends, swing arc & diagonal door panel
                                drawLine(
                                    color = color.copy(alpha = 0.4f),
                                    start = start,
                                    end = end,
                                    strokeWidth = 2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(
                                        floatArrayOf(5f, 5f),
                                        0f
                                    )
                                )

                                // Midpoint and circle swing arc
                                val dx = wall.x2 - wall.x1
                                val dy = wall.y2 - wall.y1
                                val len = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()

                                val angle = Math.atan2(dy.toDouble(), dx.toDouble()).toFloat()
                                val swingAngle = if (wall.isOpen) angle + 1.2f else angle

                                val doorEnd = Offset(
                                    start.x + cos(swingAngle) * len * scale,
                                    start.y + sin(swingAngle) * len * scale
                                )

                                // Draw door slab
                                drawLine(
                                    color = Color(0xFFF59E0B),
                                    start = start,
                                    end = doorEnd,
                                    strokeWidth = 4.dp.toPx()
                                )

                                // Draw circular swing trajectory arc
                                drawCircle(
                                    color = Color(0xFFF59E0B).copy(alpha = 0.2f),
                                    radius = len * scale,
                                    center = start,
                                    style = Stroke(
                                        width = 1.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(
                                            floatArrayOf(4f, 4f),
                                            0f
                                        )
                                    )
                                )
                            }
                        }
                    }

                    // 5. Draw placed furniture items
                    furniture.forEach { item ->
                        val pos = toOffset(item.x, item.y)
                        val isSel = selectedFurniture?.id == item.id
                        val color = if (isSel) Color(0xFFF43F5E) else try {
                            Color(android.graphics.Color.parseColor(item.colorHex))
                        } catch (e: Exception) {
                            Color.Blue
                        }

                        // Draw centered rotated box or icon representation
                        val sx = item.scaleX * scale
                        val sy = item.scaleY * scale

                        // Rotate matrix for canvas representation
                        val rad = Math.toRadians(item.rotation.toDouble()).toFloat()
                        val cosR = cos(rad)
                        val sinR = sin(rad)

                        val drawFurnitureBox = {
                            val corners = listOf(
                                Offset(-sx / 2, -sy / 2),
                                Offset(sx / 2, -sy / 2),
                                Offset(sx / 2, sy / 2),
                                Offset(-sx / 2, sy / 2)
                            ).map {
                                Offset(
                                    pos.x + (it.x * cosR - it.y * sinR),
                                    pos.y + (it.x * sinR + it.y * cosR)
                                )
                            }

                            // Draw filled polygon
                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(corners[0].x, corners[0].y)
                                lineTo(corners[1].x, corners[1].y)
                                lineTo(corners[2].x, corners[2].y)
                                lineTo(corners[3].x, corners[3].y)
                                close()
                            }
                            drawPath(path = path, color = color.copy(alpha = 0.75f))
                            drawPath(
                                path = path,
                                color = if (isSel) Color(0xFFEF4444) else color,
                                style = Stroke(width = 2.dp.toPx())
                            )

                            // Directional arrow representing rotation
                            val arrowEnd = Offset(
                                pos.x + (0f * cosR - (-sy / 2 - 10f) * sinR),
                                pos.y + (0f * sinR + (-sy / 2 - 10f) * cosR)
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.8f),
                                start = pos,
                                end = arrowEnd,
                                strokeWidth = 2.dp.toPx()
                            )
                        }

                        // Type-specific custom geometric styling on 2D blueprints
                        when (item.type) {
                            FurnitureType.COUCH -> {
                                drawFurnitureBox()
                            }

                            FurnitureType.TABLE -> {
                                drawFurnitureBox()
                                // Table circle chairs decor
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.3f),
                                    radius = minOf(sx, sy) * 0.4f,
                                    center = pos,
                                    style = Stroke(1.5.dp.toPx())
                                )
                            }

                            FurnitureType.CHAIR -> {
                                drawCircle(
                                    color = color.copy(alpha = 0.8f),
                                    radius = sx * 0.5f,
                                    center = pos
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = sx * 0.5f,
                                    center = pos,
                                    style = Stroke(2.dp.toPx())
                                )
                                // Chair back rotation-aligned
                                val backCenter = Offset(
                                    pos.x - (sx * 0.4f * sinR),
                                    pos.y + (sx * 0.4f * cosR)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 3.dp.toPx(),
                                    center = backCenter
                                )
                            }

                            FurnitureType.LAMP -> {
                                // Draw lamp stand
                                drawCircle(
                                    color = color,
                                    radius = 8.dp.toPx(),
                                    center = pos
                                )
                                if (item.isOn) {
                                    // Glow circle representing light emission!
                                    drawCircle(
                                        color = Color(0xFFFBBF24).copy(alpha = 0.3f),
                                        radius = 28.dp.toPx(),
                                        center = pos
                                    )
                                }
                                drawCircle(
                                    color = Color.White,
                                    radius = 3.dp.toPx(),
                                    center = pos
                                )
                            }

                            FurnitureType.TV -> {
                                drawFurnitureBox()
                                if (item.isOn) {
                                    // Glow fan representing TV emission
                                    drawCircle(
                                        color = Color(0xFF38BDF8).copy(alpha = 0.25f),
                                        radius = 35.dp.toPx(),
                                        center = pos
                                    )
                                }
                            }

                            else -> {
                                drawFurnitureBox()
                            }
                        }
                    }
                }
            }

            // Quick element inspector
            if (selectedWall != null || selectedFurniture != null) {
                Surface(
                    color = Color(0xFF0F172A),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            if (selectedWall != null) {
                                val wall = selectedWall!!
                                Text(
                                    text = "Selected: ${wall.type.name} WALL",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Length: ${String.format("%.1f", Math.hypot((wall.x2 - wall.x1).toDouble(), (wall.y2 - wall.y1).toDouble()))}m | Color: ${wall.colorHex}",
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontSize = 12.sp
                                )
                            } else {
                                val f = selectedFurniture!!
                                Text(
                                    text = "Selected: ${f.type.name}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Pos: (${f.x}, ${f.y}) | Rot: ${f.rotation.toInt()}°",
                                    color = Color.White.copy(alpha = 0.7f),
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (selectedFurniture != null) {
                                val f = selectedFurniture!!
                                IconButton(
                                    onClick = { viewModel.rotateFurniture(f, -45f) },
                                    colors = IconButtonDefaults.iconButtonColors(containerColor = Color(0xFF334155))
                                ) {
                                    Icon(
                                        Icons.Default.RotateLeft,
                                        contentDescription = "Rotate Left",
                                        tint = Color.White
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.rotateFurniture(f, 45f) },
                                    colors = IconButtonDefaults.iconButtonColors(containerColor = Color(0xFF334155))
                                ) {
                                    Icon(
                                        Icons.Default.RotateRight,
                                        contentDescription = "Rotate Right",
                                        tint = Color.White
                                    )
                                }
                                if (f.type == FurnitureType.LAMP || f.type == FurnitureType.TV) {
                                    IconButton(
                                        onClick = { viewModel.toggleFurnitureOn(f) },
                                        colors = IconButtonDefaults.iconButtonColors(
                                            containerColor = if (f.isOn) Color(0xFFEAB308) else Color(0xFF334155)
                                        )
                                    ) {
                                        Icon(
                                            Icons.Default.PowerSettingsNew,
                                            contentDescription = "Toggle Power",
                                            tint = if (f.isOn) Color.Black else Color.White
                                        )
                                    }
                                }
                            }

                            if (selectedWall != null && selectedWall!!.type == WallType.DOOR) {
                                IconButton(
                                    onClick = { viewModel.toggleWallOpen(selectedWall!!) },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = if (selectedWall!!.isOpen) Color(0xFFEAB308) else Color(0xFF334155)
                                    )
                                ) {
                                    Icon(
                                        Icons.Default.MeetingRoom,
                                        contentDescription = "Toggle Door State",
                                        tint = Color.White
                                    )
                                }
                            }

                            // Delete button
                            Button(
                                onClick = {
                                    selectedWall?.let { viewModel.deleteWall(it) }
                                    selectedFurniture?.let { viewModel.deleteFurniture(it) }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Delete", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

// Distance from point (px, py) to line segment (x1, y1) - (x2, y2)
fun distanceToSegment(
    px: Float, py: Float,
    x1: Float, y1: Float,
    x2: Float, y2: Float
): Float {
    val l2 = (x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1)
    if (l2 == 0f) return Math.hypot((px - x1).toDouble(), (py - y1).toDouble()).toFloat()

    // Consider the line extending the segment, parameterized as p1 + t (p2 - p1).
    // We find projection of point p onto the line.
    // It falls where t = [(p - p1) . (p2 - p1)] / |p2 - p1|^2
    val t = maxOf(0f, minOf(1f, ((px - x1) * (x2 - x1) + (py - y1) * (y2 - y1)) / l2))
    val projectionX = x1 + t * (x2 - x1)
    val projectionY = y1 + t * (y2 - y1)

    return Math.hypot((px - projectionX).toDouble(), (py - projectionY).toDouble()).toFloat()
}
