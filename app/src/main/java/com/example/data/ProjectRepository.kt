package com.example.data

import kotlinx.coroutines.flow.Flow

class ProjectRepository(private val projectDao: ProjectDao) {
    val allProjects: Flow<List<HouseProject>> = projectDao.getAllProjects()

    suspend fun getProjectById(id: Long): HouseProject? {
        return projectDao.getProjectById(id)
    }

    suspend fun insertProject(project: HouseProject): Long {
        return projectDao.insertProject(project)
    }

    suspend fun updateProject(project: HouseProject) {
        projectDao.updateProject(project)
    }

    suspend fun deleteProject(project: HouseProject) {
        projectDao.deleteProject(project)
    }
}
