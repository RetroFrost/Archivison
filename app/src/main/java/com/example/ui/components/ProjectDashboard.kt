package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.ProjectViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectDashboard(
    viewModel: ProjectViewModel,
    modifier: Modifier = Modifier
) {
    val projects by viewModel.allProjects.collectAsState()
    val currentProject by viewModel.currentProject.collectAsState()
    val walls by viewModel.walls.collectAsState()
    val furniture by viewModel.furniture.collectAsState()

    var showCreateDialog by remember { mutableStateOf(false) }
    var newProjName by remember { mutableStateOf("") }
    var newProjDesc by remember { mutableStateOf("") }
    var selectedSize by remember { mutableStateOf(16f) } // default 16x16 meters

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ARCH3D STUDIO",
                        color = Color(0xFF38BDF8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Professional Architectural Studio",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Design 2D blueprints, arrange custom interiors on our drafting table, and simulate 1st person walkthrough walkthroughs in real-time.",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // Project selection list
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MY PROJECTS & TEMPLATES",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )

                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("create_project_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Project", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Project", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // List projects
        items(projects) { proj ->
            val isSelected = currentProject?.id == proj.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.selectProject(proj) },
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) Color(0xFF1E293B) else Color(0xFF0F172A)
                ),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) Color(0xFF38BDF8) else Color(0xFF334155)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (proj.isTemplate) Icons.Default.MapsHomeWork else Icons.Default.CorporateFare,
                        contentDescription = "Project Type",
                        tint = if (isSelected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(32.dp)
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = proj.name,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (proj.isTemplate) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color(0xFFFBBF24).copy(alpha = 0.15f),
                                    border = BorderStroke(0.5.dp, Color(0xFFFBBF24))
                                ) {
                                    Text(
                                        text = "TEMPLATE",
                                        color = Color(0xFFFBBF24),
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = proj.description,
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Size: ${proj.width.toInt()}x${proj.height.toInt()}m  |  Last update: ${android.text.format.DateFormat.format("MMM dd, yyyy HH:mm", proj.updatedAt)}",
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 10.sp
                        )
                    }

                    if (isSelected && !proj.isTemplate) {
                        IconButton(
                            onClick = { viewModel.deleteCurrentProject() },
                            colors = IconButtonDefaults.iconButtonColors(contentColor = Color(0xFFEF4444))
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Project")
                        }
                    }
                }
            }
        }

        // Project Analytics Card (Only displayed when there is a selected project)
        if (currentProject != null) {
            item {
                val proj = currentProject!!
                val wallCount = walls.size
                val windowCount = walls.count { it.type == WallType.WINDOW }
                val doorCount = walls.count { it.type == WallType.DOOR }
                val furnitureCount = furniture.size

                // Estimations
                val totalWallLength = walls.sumOf {
                    Math.hypot((it.x2 - it.x1).toDouble(), (it.y2 - it.y1).toDouble())
                }.toFloat()

                val wallCost = totalWallLength * 180f
                val windowCost = windowCount * 650f
                val doorCost = doorCount * 450f
                val furnitureCost = furnitureCount * 800f
                val totalEstimate = wallCost + windowCost + doorCost + furnitureCost

                // Ratings
                val spaceIndex = (totalWallLength / (proj.width * proj.height)) * 100f
                val densityRating = when {
                    spaceIndex < 25f -> "Spacious Minimalist"
                    spaceIndex < 55f -> "Standard Balanced"
                    else -> "Dense Cellular Partitioning"
                }

                val ecoRating = minOf(10, maxOf(1, (windowCount * 1.5f + furniture.count { it.type == FurnitureType.PLANT } * 2).toInt()))

                Text(
                    text = "ARCHITECTURAL STATS & SPEC SHEET",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Footprint:", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
                            Text("${proj.width.toInt() * proj.height.toInt()} sq. meters", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFF334155))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Partition Length:", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
                            Text("${String.format("%.1f", totalWallLength)} meters", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFF334155))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Apertures (Windows / Doors):", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
                            Text("$windowCount Glass / $doorCount Doors", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFF334155))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Placed Furniture:", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
                            Text("$furnitureCount pieces", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFF334155))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Structural Density Model:", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
                            Text(densityRating, color = Color(0xFF10B981), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFF334155))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Daylighting Solar Index:", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)
                            Text("★".repeat(ecoRating.coerceIn(1, 5)) + "☆".repeat((5 - ecoRating).coerceIn(0, 4)), color = Color(0xFFFBBF24), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFF334155))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Estimated Project Cost:", color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
                            Text(
                                text = "$${String.format("%,d", totalEstimate.toInt())}",
                                color = Color(0xFF10B981),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal creation dialog
    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = Color(0xFF0F172A),
            title = {
                Text(
                    text = "CREATE NEW BLUEPRINT",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    fontFamily = FontFamily.Monospace
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = newProjName,
                        onValueChange = { newProjName = it },
                        label = { Text("Project Name (e.g., Summer Villa)") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF38BDF8),
                            unfocusedBorderColor = Color(0xFF334155),
                            focusedLabelColor = Color(0xFF38BDF8),
                            unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("new_project_name_input")
                    )

                    OutlinedTextField(
                        value = newProjDesc,
                        onValueChange = { newProjDesc = it },
                        label = { Text("Short Description") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF38BDF8),
                            unfocusedBorderColor = Color(0xFF334155),
                            focusedLabelColor = Color(0xFF38BDF8),
                            unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Grid Dimensions: ${selectedSize.toInt()}m x ${selectedSize.toInt()}m",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    )

                    Slider(
                        value = selectedSize,
                        onValueChange = { selectedSize = it },
                        valueRange = 8f..24f,
                        steps = 3, // Snap to 8, 12, 16, 20, 24
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF38BDF8),
                            activeTrackColor = Color(0xFF38BDF8),
                            inactiveTrackColor = Color(0xFF334155)
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newProjName.isNotBlank()) {
                            viewModel.createNewProject(
                                name = newProjName,
                                desc = newProjDesc.ifBlank { "Architect blueprint custom layout." },
                                width = selectedSize,
                                height = selectedSize
                            )
                            newProjName = ""
                            newProjDesc = ""
                            showCreateDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Create Blueprint")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.6f))
                }
            }
        )
    }
}
