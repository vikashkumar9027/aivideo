package com.example.data

import kotlinx.coroutines.flow.Flow

class EditorRepository(private val editorDao: EditorDao) {
    val allProjects: Flow<List<EditorProject>> = editorDao.getAllProjects()

    fun getProject(projectId: Int): Flow<EditorProject?> = editorDao.getProjectById(projectId)

    fun getLayers(projectId: Int): Flow<List<EditorLayer>> = editorDao.getLayersByProjectId(projectId)

    suspend fun insertProject(project: EditorProject): Long = editorDao.insertProject(project)

    suspend fun insertLayers(layers: List<EditorLayer>) = editorDao.insertLayers(layers)

    suspend fun saveProjectState(project: EditorProject, layers: List<EditorLayer>) {
        editorDao.saveProjectState(project, layers)
    }

    suspend fun deleteProject(projectId: Int) = editorDao.deleteProject(projectId)

    suspend fun deleteLayer(layerId: String) = editorDao.deleteLayer(layerId)
}
