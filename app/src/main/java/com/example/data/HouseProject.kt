package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "house_projects")
data class HouseProject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String,
    val createdAt: Long,
    val updatedAt: Long,
    val width: Float = 20f,  // size in meters
    val height: Float = 20f, // size in meters
    val wallsRaw: String = "",       // Custom serialized walls
    val furnitureRaw: String = "",   // Custom serialized furniture
    val isTemplate: Boolean = false
)

data class Wall(
    val id: String,
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val type: WallType,
    val colorHex: String = "#D1D5DB", // Modern light grey
    val isOpen: Boolean = false       // for interactive doors
)

enum class WallType {
    SOLID, DOOR, WINDOW
}

data class Furniture(
    val id: String,
    val x: Float,
    val y: Float,
    val rotation: Float, // in degrees
    val type: FurnitureType,
    val colorHex: String = "#3B82F6", // Default visual primary
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val scaleZ: Float = 1f,
    val isOn: Boolean = false // for interactive elements (e.g., lights or TV screens)
)

enum class FurnitureType {
    COUCH, CHAIR, TABLE, BED, LAMP, PLANT, TV, CABINET, WALL_PICTURE
}

object SerializationHelper {
    fun serializeWalls(walls: List<Wall>): String {
        if (walls.isEmpty()) return ""
        return walls.joinToString(";") { wall ->
            "${wall.id},${wall.x1},${wall.y1},${wall.x2},${wall.y2},${wall.type.name},${wall.colorHex},${if (wall.isOpen) 1 else 0}"
        }
    }

    fun deserializeWalls(raw: String?): List<Wall> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";").mapNotNull { part ->
            try {
                val tokens = part.split(",")
                if (tokens.size >= 8) {
                    Wall(
                        id = tokens[0],
                        x1 = tokens[1].toFloat(),
                        y1 = tokens[2].toFloat(),
                        x2 = tokens[3].toFloat(),
                        y2 = tokens[4].toFloat(),
                        type = WallType.valueOf(tokens[5]),
                        colorHex = tokens[6],
                        isOpen = tokens[7] == "1"
                    )
                } else null
            } catch (e: Exception) {
                null
            }
        }
    }

    fun serializeFurniture(furniture: List<Furniture>): String {
        if (furniture.isEmpty()) return ""
        return furniture.joinToString(";") { f ->
            "${f.id},${f.x},${f.y},${f.rotation},${f.type.name},${f.colorHex},${f.scaleX},${f.scaleY},${f.scaleZ},${if (f.isOn) 1 else 0}"
        }
    }

    fun deserializeFurniture(raw: String?): List<Furniture> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";").mapNotNull { part ->
            try {
                val tokens = part.split(",")
                if (tokens.size >= 10) {
                    Furniture(
                        id = tokens[0],
                        x = tokens[1].toFloat(),
                        y = tokens[2].toFloat(),
                        rotation = tokens[3].toFloat(),
                        type = FurnitureType.valueOf(tokens[4]),
                        colorHex = tokens[5],
                        scaleX = tokens[6].toFloat(),
                        scaleY = tokens[7].toFloat(),
                        scaleZ = tokens[8].toFloat(),
                        isOn = tokens[9] == "1"
                    )
                } else null
            } catch (e: Exception) {
                null
            }
        }
    }
}
