package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.ProjectViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.*

@Composable
fun Simulator3D(
    viewModel: ProjectViewModel,
    modifier: Modifier = Modifier
) {
    val walls by viewModel.walls.collectAsState()
    val furniture by viewModel.furniture.collectAsState()
    val currentProject by viewModel.currentProject.collectAsState()

    val camX by viewModel.camX.collectAsState()
    val camY by viewModel.camY.collectAsState()
    val camZ by viewModel.camZ.collectAsState()
    val camYaw by viewModel.camYaw.collectAsState()
    val camPitch by viewModel.camPitch.collectAsState()

    val interactivePrompt by viewModel.interactivePrompt.collectAsState()

    val proj = currentProject ?: return

    // Movement continuous variables
    var moveForwardActive by remember { mutableStateOf(false) }
    var moveBackwardActive by remember { mutableStateOf(false) }
    var strafeLeftActive by remember { mutableStateOf(false) }
    var strafeRightActive by remember { mutableStateOf(false) }

    // Tick-loop for smooth movement
    LaunchedEffect(moveForwardActive, moveBackwardActive, strafeLeftActive, strafeRightActive) {
        val speed = 0.12f // speed in meters per tick
        while (moveForwardActive || moveBackwardActive || strafeLeftActive || strafeRightActive) {
            var dx = 0f
            var dy = 0f

            val cy = cos(camYaw)
            val sy = sin(camYaw)

            if (moveForwardActive) {
                dx += cy * speed
                dy += sy * speed
            }
            if (moveBackwardActive) {
                dx -= cy * speed
                dy -= sy * speed
            }
            if (strafeLeftActive) {
                dx -= -sy * speed
                dy -= cy * speed
            }
            if (strafeRightActive) {
                dx += -sy * speed
                dy += cy * speed
            }

            // Simple boundaries collision check
            val nextX = (camX + dx).coerceIn(0.2f, proj.width - 0.2f)
            val nextY = (camY + dy).coerceIn(0.2f, proj.height - 0.2f)

            // Basic wall-collision checking
            var collided = false
            for (wall in walls) {
                if (wall.type == WallType.SOLID || (wall.type == WallType.DOOR && !wall.isOpen)) {
                    val dist = distanceToSegment3D(nextX, nextY, wall.x1, wall.y1, wall.x2, wall.y2)
                    if (dist < 0.35f) {
                        collided = true
                        break
                    }
                }
            }

            if (!collided) {
                viewModel.camX.value = nextX
                viewModel.camY.value = nextY
            } else {
                // Allow sliding along walls: try X-only move
                var slideXCollided = false
                for (wall in walls) {
                    if (wall.type == WallType.SOLID || (wall.type == WallType.DOOR && !wall.isOpen)) {
                        if (distanceToSegment3D(camX + dx, camY, wall.x1, wall.y1, wall.x2, wall.y2) < 0.35f) {
                            slideXCollided = true
                            break
                        }
                    }
                }
                if (!slideXCollided) {
                    viewModel.camX.value = (camX + dx).coerceIn(0.2f, proj.width - 0.2f)
                } else {
                    // Try Y-only move
                    var slideYCollided = false
                    for (wall in walls) {
                        if (wall.type == WallType.SOLID || (wall.type == WallType.DOOR && !wall.isOpen)) {
                            if (distanceToSegment3D(camX, camY + dy, wall.x1, wall.y1, wall.x2, wall.y2) < 0.35f) {
                                slideYCollided = true
                                break
                            }
                        }
                    }
                    if (!slideYCollided) {
                        viewModel.camY.value = (camY + dy).coerceIn(0.2f, proj.height - 0.2f)
                    }
                }
            }
            delay(16) // ~60fps movement tick
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(8.dp)
    ) {
        // Main 3D Canvas
        Card(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Black),
            border = BorderStroke(1.dp, Color(0xFF334155))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("renderer_3d_canvas")
                        // Drag right side to look around
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val sensitivity = 0.005f
                                // Update Camera rotation yaw (horizontal) and pitch (vertical)
                                var newYaw = viewModel.camYaw.value + dragAmount.x * sensitivity
                                // wrap yaw around 2PI
                                val twoPi = (2 * PI).toFloat()
                                newYaw %= twoPi
                                if (newYaw < 0) newYaw += twoPi
                                viewModel.camYaw.value = newYaw

                                val newPitch = (viewModel.camPitch.value - dragAmount.y * sensitivity)
                                    .coerceIn(-1.2f, 1.2f) // Cap look up/down to prevent flip
                                viewModel.camPitch.value = newPitch
                            }
                        }
                ) {
                    val width = size.width
                    val height = size.height

                    // 1. Draw Architectural Sky/Ground Horizon Gradients
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF0B132B), Color(0xFF1C2541))
                        ),
                        topLeft = Offset.Zero,
                        size = Size(width, height / 2f)
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF111827), Color(0xFF030712))
                        ),
                        topLeft = Offset(0f, height / 2f),
                        size = Size(width, height / 2f)
                    )

                    // 2. Perspective math helpers
                    val cosYaw = cos(-camYaw)
                    val sinYaw = sin(-camYaw)
                    val cosPitch = cos(-camPitch)
                    val sinPitch = sin(-camPitch)

                    val projectWorld = { px: Float, py: Float, pz: Float ->
                        // Translate relative to camera
                        val dx = px - camX
                        val dy = py - camY
                        val dz = pz - camZ

                        // Z-rotation (Yaw)
                        val rx = dx * cosYaw - dy * sinYaw
                        val ry = dx * sinYaw + dy * cosYaw // depth
                        val rz = dz

                        // X-rotation (Pitch)
                        val depth = ry * cosPitch - rz * sinPitch
                        val heightVal = ry * sinPitch + rz * cosPitch

                        if (depth < 0.05f) {
                            null
                        } else {
                            val fovScale = width * 0.85f
                            val sx = (width / 2f) + (rx / depth) * fovScale
                            val sy = (height / 2f) - (heightVal / depth) * fovScale
                            Offset(sx, sy)
                        }
                    }

                    // 3. Draw Perspective Floor grid (Z = 0)
                    for (i in 0..proj.width.toInt() step 2) {
                        val path = Path()
                        var first = true
                        for (j in 0..proj.height.toInt()) {
                            val p = projectWorld(i.toFloat(), j.toFloat(), 0f)
                            if (p != null) {
                                if (first) {
                                    path.moveTo(p.x, p.y)
                                    first = false
                                } else {
                                    path.lineTo(p.x, p.y)
                                }
                            }
                        }
                        if (!first) {
                            drawPath(
                                path = path,
                                color = Color(0xFF38BDF8).copy(alpha = 0.12f),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }
                    for (j in 0..proj.height.toInt() step 2) {
                        val path = Path()
                        var first = true
                        for (i in 0..proj.width.toInt()) {
                            val p = projectWorld(i.toFloat(), j.toFloat(), 0f)
                            if (p != null) {
                                if (first) {
                                    path.moveTo(p.x, p.y)
                                    first = false
                                } else {
                                    path.lineTo(p.x, p.y)
                                }
                            }
                        }
                        if (!first) {
                            drawPath(
                                path = path,
                                color = Color(0xFF38BDF8).copy(alpha = 0.12f),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }

                    // 4. Depth sort walls and furniture for painter's rendering order
                    val renderQueue = ArrayList<RenderItem>()

                    // Add Walls
                    walls.forEach { wall ->
                        val mx = (wall.x1 + wall.x2) / 2f
                        val my = (wall.y1 + wall.y2) / 2f
                        val dist = (mx - camX) * (mx - camX) + (my - camY) * (my - camY)
                        renderQueue.add(RenderItem.WallItem(wall, dist))
                    }

                    // Add Furniture
                    furniture.forEach { f ->
                        val dist = (f.x - camX) * (f.x - camX) + (f.y - camY) * (f.y - camY)
                        renderQueue.add(RenderItem.FurnitureItem(f, dist))
                    }

                    // Sort back to front (descending distance)
                    renderQueue.sortByDescending { it.distance }

                    // 5. Draw Render items
                    renderQueue.forEach { item ->
                        when (item) {
                            is RenderItem.WallItem -> {
                                val wall = item.wall
                                val wallHeight = 2.8f // standard ceiling height in meters

                                // Near-clipping in 2D Camera Space
                                val dxA = wall.x1 - camX
                                val dyA = wall.y1 - camY
                                var ax = dxA * cosYaw - dyA * sinYaw
                                var ay = dxA * sinYaw + dyA * cosYaw // depth A

                                val dxB = wall.x2 - camX
                                val dyB = wall.y2 - camY
                                var bx = dxB * cosYaw - dyB * sinYaw
                                var by = dxB * sinYaw + dyB * cosYaw // depth B

                                val nearPlane = 0.08f
                                var visible = true

                                if (ay < nearPlane && by < nearPlane) {
                                    visible = false
                                } else if (ay < nearPlane) {
                                    // Interpolate wall start to clip boundary
                                    val t = (nearPlane - ay) / (by - ay)
                                    ax = ax + t * (bx - ax)
                                    ay = nearPlane
                                } else if (by < nearPlane) {
                                    // Interpolate wall end to clip boundary
                                    val t = (nearPlane - by) / (ay - by)
                                    bx = bx + t * (ax - bx)
                                    by = nearPlane
                                }

                                if (visible) {
                                    val projCamSpace = { rx: Float, ry: Float, elevation: Float ->
                                        val dz = elevation - camZ
                                        val depth = ry * cosPitch - dz * sinPitch
                                        val heightVal = ry * sinPitch + dz * cosPitch
                                        val cappedDepth = maxOf(depth, 0.01f)

                                        val fovScale = width * 0.85f
                                        val sx = (width / 2f) + (rx / cappedDepth) * fovScale
                                        val sy = (height / 2f) - (heightVal / cappedDepth) * fovScale
                                        Offset(sx, sy)
                                    }

                                    // For standard doors, render door swing or opening
                                    if (wall.type == WallType.DOOR && wall.isOpen) {
                                        val angleA = atan2(wall.y2 - wall.y1, wall.x2 - wall.x1)
                                        val openAngle = angleA + 1.3f
                                        val len = hypot(wall.x2 - wall.x1, wall.y2 - wall.y1)

                                        val newX2 = wall.x1 + cos(openAngle) * len
                                        val newY2 = wall.y1 + sin(openAngle) * len

                                        val dxBOpen = newX2 - camX
                                        val dyBOpen = newY2 - camY
                                        var bxOpen = dxBOpen * cosYaw - dyBOpen * sinYaw
                                        var byOpen = dxBOpen * sinYaw + dyBOpen * cosYaw

                                        if (byOpen >= nearPlane) {
                                            val pBottomStart = projCamSpace(ax, ay, 0f)
                                            val pBottomEnd = projCamSpace(bxOpen, byOpen, 0f)
                                            val pTopEnd = projCamSpace(bxOpen, byOpen, wallHeight)
                                            val pTopStart = projCamSpace(ax, ay, wallHeight)

                                            // Draw door frame opening trace
                                            val pFrameEnd = projCamSpace(bx, by, wallHeight)
                                            drawLine(
                                                color = Color(0xFFF59E0B).copy(alpha = 0.5f),
                                                start = pTopStart,
                                                end = pFrameEnd,
                                                strokeWidth = 2.dp.toPx()
                                            )

                                            // Render swing door face
                                            val wallPath = Path().apply {
                                                moveTo(pBottomStart.x, pBottomStart.y)
                                                lineTo(pBottomEnd.x, pBottomEnd.y)
                                                lineTo(pTopEnd.x, pTopEnd.y)
                                                lineTo(pTopStart.x, pTopStart.y)
                                                close()
                                            }

                                            val wallColor = Color(0xFFF59E0B) // Amber wood slab
                                            drawPath(
                                                path = wallPath,
                                                color = wallColor.copy(alpha = 0.5f)
                                            )
                                            drawPath(
                                                path = wallPath,
                                                color = wallColor,
                                                style = Stroke(width = 3.dp.toPx())
                                            )
                                        }
                                    } else {
                                        val pBottomStart = projCamSpace(ax, ay, 0f)
                                        val pBottomEnd = projCamSpace(bx, by, 0f)
                                        val pTopEnd = projCamSpace(bx, by, wallHeight)
                                        val pTopStart = projCamSpace(ax, ay, wallHeight)

                                        val wallPath = Path().apply {
                                            moveTo(pBottomStart.x, pBottomStart.y)
                                            lineTo(pBottomEnd.x, pBottomEnd.y)
                                            lineTo(pTopEnd.x, pTopEnd.y)
                                            lineTo(pTopStart.x, pTopStart.y)
                                            close()
                                        }

                                        val baseColor = try {
                                            Color(android.graphics.Color.parseColor(wall.colorHex))
                                        } catch (e: Exception) {
                                            Color.LightGray
                                        }

                                        if (wall.type == WallType.WINDOW) {
                                            drawPath(
                                                path = wallPath,
                                                color = Color(0xFF38BDF8).copy(alpha = 0.25f)
                                            )
                                            drawPath(
                                                path = wallPath,
                                                color = Color(0xFF38BDF8),
                                                style = Stroke(width = 2.dp.toPx())
                                            )
                                            val midBottom = Offset((pBottomStart.x + pBottomEnd.x)/2, (pBottomStart.y + pBottomEnd.y)/2)
                                            val midTop = Offset((pTopStart.x + pTopEnd.x)/2, (pTopStart.y + pTopEnd.y)/2)
                                            drawLine(
                                                color = Color.White.copy(alpha = 0.4f),
                                                start = midBottom,
                                                end = pTopEnd,
                                                strokeWidth = 1.dp.toPx()
                                            )
                                            drawLine(
                                                color = Color.White.copy(alpha = 0.4f),
                                                start = pBottomStart,
                                                end = midTop,
                                                strokeWidth = 1.dp.toPx()
                                            )
                                        } else {
                                            val shadeFactor = (1f - (item.distance / 160f).coerceIn(0f, 0.7f))
                                            val finalColor = Color(
                                                red = baseColor.red * shadeFactor,
                                                green = baseColor.green * shadeFactor,
                                                blue = baseColor.blue * shadeFactor,
                                                alpha = 0.85f
                                            )
                                            drawPath(path = wallPath, color = finalColor)
                                            drawPath(
                                                path = wallPath,
                                                color = baseColor.copy(alpha = 0.9f),
                                                style = Stroke(width = 3.dp.toPx())
                                            )
                                        }
                                    }
                                }
                            }

                            is RenderItem.FurnitureItem -> {
                                val f = item.furniture
                                val fColor = try {
                                    Color(android.graphics.Color.parseColor(f.colorHex))
                                } catch (e: Exception) {
                                    Color.Cyan
                                }

                                val angleRad = Math.toRadians(f.rotation.toDouble()).toFloat()
                                val cosF = cos(angleRad)
                                val sinF = sin(angleRad)

                                val sx = f.scaleX
                                val sy = f.scaleY
                                val sz = f.scaleZ

                                val localCorners = listOf(
                                    Triple(-sx/2, -sy/2, 0f),
                                    Triple(sx/2, -sy/2, 0f),
                                    Triple(sx/2, sy/2, 0f),
                                    Triple(-sx/2, sy/2, 0f),
                                    Triple(-sx/2, -sy/2, sz),
                                    Triple(sx/2, -sy/2, sz),
                                    Triple(sx/2, sy/2, sz),
                                    Triple(-sx/2, sy/2, sz)
                                )

                                val projectedCorners = localCorners.map { lc ->
                                    val rx = lc.first * cosF - lc.second * sinF
                                    val ry = lc.first * sinF + lc.second * cosF
                                    val rz = lc.third

                                    val wx = f.x + rx
                                    val wy = f.y + ry
                                    val wz = rz

                                    projectWorld(wx, wy, wz)
                                }

                                if (projectedCorners.none { it == null }) {
                                    val pc = projectedCorners.filterNotNull()

                                    val drawFace = { idxs: List<Int>, faceColor: Color, outlineColor: Color ->
                                        val facePath = Path().apply {
                                            moveTo(pc[idxs[0]].x, pc[idxs[0]].y)
                                            for (k in 1 until idxs.size) {
                                                lineTo(pc[idxs[k]].x, pc[idxs[k]].y)
                                            }
                                            close()
                                        }
                                        drawPath(path = facePath, color = faceColor)
                                        drawPath(path = facePath, color = outlineColor, style = Stroke(1.5.dp.toPx()))
                                    }

                                    val shade = 1f - (item.distance / 140f).coerceIn(0f, 0.5f)
                                    val baseFaceColor = fColor.copy(alpha = 0.7f)
                                    val faceShaded = Color(baseFaceColor.red * shade, baseFaceColor.green * shade, baseFaceColor.blue * shade, 0.75f)

                                    drawFace(listOf(0, 1, 2, 3), faceShaded.copy(alpha = 0.3f), fColor.copy(alpha = 0.4f)) // Bottom
                                    drawFace(listOf(0, 1, 5, 4), faceShaded, fColor) // Front
                                    drawFace(listOf(1, 2, 6, 5), faceShaded, fColor) // Right
                                    drawFace(listOf(2, 3, 7, 6), faceShaded, fColor) // Back
                                    drawFace(listOf(3, 0, 4, 7), faceShaded, fColor) // Left
                                    drawFace(listOf(4, 5, 6, 7), faceShaded.copy(alpha = 0.85f), Color.White) // Top cap

                                    if (f.type == FurnitureType.LAMP && f.isOn) {
                                        val centerProj = projectWorld(f.x, f.y, sz)
                                        if (centerProj != null) {
                                            drawCircle(
                                                color = Color(0xFFFBBF24).copy(alpha = 0.35f),
                                                radius = 35.dp.toPx(),
                                                center = centerProj
                                            )
                                            drawCircle(
                                                color = Color.White,
                                                radius = 12.dp.toPx(),
                                                center = centerProj
                                            )
                                        }
                                    } else if (f.type == FurnitureType.TV && f.isOn) {
                                        val centerProj = projectWorld(f.x, f.y, sz / 2)
                                        if (centerProj != null) {
                                            drawCircle(
                                                color = Color(0xFF38BDF8).copy(alpha = 0.2f),
                                                radius = 45.dp.toPx(),
                                                center = centerProj
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6. Draw 1st Person Crosshair
                    val crosshairSize = 10.dp.toPx()
                    val colorCrosshair = if (interactivePrompt != null) Color(0xFFF59E0B) else Color.White.copy(alpha = 0.5f)
                    drawLine(
                        color = colorCrosshair,
                        start = Offset(width / 2f - crosshairSize, height / 2f),
                        end = Offset(width / 2f + crosshairSize, height / 2f),
                        strokeWidth = 2.dp.toPx()
                    )
                    drawLine(
                        color = colorCrosshair,
                        start = Offset(width / 2f, height / 2f - crosshairSize),
                        end = Offset(width / 2f, height / 2f + crosshairSize),
                        strokeWidth = 2.dp.toPx()
                    )
                }

                // First Person HUD/Controls
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top stats row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "POS: X ${String.format("%.1f", camX)}m  Y ${String.format("%.1f", camY)}m  Z ${String.format("%.1f", camZ)}m",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        // Elevation Toggle Button
                        Button(
                            onClick = {
                                if (viewModel.camZ.value < 2.5f) {
                                    viewModel.camZ.value = 4.5f // Fly overview
                                    viewModel.camPitch.value = -0.5f // look down
                                } else {
                                    viewModel.camZ.value = 1.5f // eye walking height
                                    viewModel.camPitch.value = 0f
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Black.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                if (camZ > 2.5f) Icons.Default.DirectionsWalk else Icons.Default.Visibility,
                                contentDescription = "Toggle Height",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (camZ > 2.5f) "First-Person" else "Drone Overview", fontSize = 11.sp)
                        }
                    }

                    // Interactive Action Prompter
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (interactivePrompt != null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Spacer(modifier = Modifier.height(40.dp))
                                Button(
                                    onClick = { viewModel.performActiveInteraction() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFF59E0B),
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                                    modifier = Modifier.testTag("interaction_button")
                                ) {
                                    Icon(Icons.Default.TouchApp, contentDescription = "Interact")
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = interactivePrompt!!,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Control joystick area
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // Left joystick movement panel
                        Box(
                            modifier = Modifier
                                .size(140.dp)
                                .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                                .padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                // UP
                                IconButton(
                                    onClick = {},
                                    modifier = Modifier
                                        .size(36.dp)
                                        .pointerInput(Unit) {
                                            awaitEachGesture {
                                                awaitFirstDown()
                                                moveForwardActive = true
                                                waitForUpOrCancellation()
                                                moveForwardActive = false
                                            }
                                        },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = if (moveForwardActive) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.15f)
                                    )
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Forward", tint = Color.White)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // LEFT
                                    IconButton(
                                        onClick = {},
                                        modifier = Modifier
                                            .size(36.dp)
                                            .pointerInput(Unit) {
                                                awaitEachGesture {
                                                    awaitFirstDown()
                                                    strafeLeftActive = true
                                                    waitForUpOrCancellation()
                                                    strafeLeftActive = false
                                                }
                                            },
                                        colors = IconButtonDefaults.iconButtonColors(
                                            containerColor = if (strafeLeftActive) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.15f)
                                        )
                                    ) {
                                        Icon(Icons.Default.ArrowBack, contentDescription = "Strafe Left", tint = Color.White)
                                    }

                                    // RIGHT
                                    IconButton(
                                        onClick = {},
                                        modifier = Modifier
                                            .size(36.dp)
                                            .pointerInput(Unit) {
                                                awaitEachGesture {
                                                    awaitFirstDown()
                                                    strafeRightActive = true
                                                    waitForUpOrCancellation()
                                                    strafeRightActive = false
                                                }
                                            },
                                        colors = IconButtonDefaults.iconButtonColors(
                                            containerColor = if (strafeRightActive) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.15f)
                                        )
                                    ) {
                                        Icon(Icons.Default.ArrowForward, contentDescription = "Strafe Right", tint = Color.White)
                                    }
                                }

                                // DOWN
                                IconButton(
                                    onClick = {},
                                    modifier = Modifier
                                        .size(36.dp)
                                        .pointerInput(Unit) {
                                            awaitEachGesture {
                                                awaitFirstDown()
                                                moveBackwardActive = true
                                                waitForUpOrCancellation()
                                                moveBackwardActive = false
                                            }
                                        },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = if (moveBackwardActive) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.15f)
                                    )
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Backward", tint = Color.White)
                                }
                            }
                        }

                        // Right swipe hint panel
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Swipe screen to rotate view",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// Sealed class for sorted Painter's rendering list
sealed class RenderItem {
    abstract val distance: Float

    data class WallItem(val wall: Wall, override val distance: Float) : RenderItem()
    data class FurnitureItem(val furniture: Furniture, override val distance: Float) : RenderItem()
}

// Private distance helper for segment mapping inside 3D walkthrough bounds
private fun distanceToSegment3D(
    px: Float, py: Float,
    x1: Float, y1: Float,
    x2: Float, y2: Float
): Float {
    val l2 = (x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1)
    if (l2 == 0f) return Math.hypot((px - x1).toDouble(), (py - y1).toDouble()).toFloat()
    val t = maxOf(0f, minOf(1f, ((px - x1) * (x2 - x1) + (py - y1) * (y2 - y1)) / l2))
    val projectionX = x1 + t * (x2 - x1)
    val projectionY = y1 + t * (y2 - y1)
    return Math.hypot((px - projectionX).toDouble(), (py - projectionY).toDouble()).toFloat()
}
