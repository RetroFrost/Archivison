package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM house_projects ORDER BY updatedAt DESC")
    fun getAllProjects(): Flow<List<HouseProject>>

    @Query("SELECT * FROM house_projects WHERE id = :id")
    suspend fun getProjectById(id: Long): HouseProject?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: HouseProject): Long

    @Update
    suspend fun updateProject(project: HouseProject)

    @Delete
    suspend fun deleteProject(project: HouseProject)
}
