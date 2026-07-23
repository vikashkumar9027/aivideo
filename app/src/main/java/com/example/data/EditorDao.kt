package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface EditorDao {
    @Query("SELECT * FROM projects ORDER BY lastModified DESC")
    fun getAllProjects(): Flow<List<EditorProject>>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    fun getProjectById(projectId: Int): Flow<EditorProject?>

    @Query("SELECT * FROM layers WHERE projectId = :projectId")
    fun getLayersByProjectId(projectId: Int): Flow<List<EditorLayer>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: EditorProject): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLayers(layers: List<EditorLayer>)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProject(projectId: Int)

    @Query("DELETE FROM layers WHERE id = :layerId")
    suspend fun deleteLayer(layerId: String)

    @Query("DELETE FROM layers WHERE projectId = :projectId")
    suspend fun deleteLayersByProjectId(projectId: Int)

    @Transaction
    suspend fun saveProjectState(project: EditorProject, layers: List<EditorLayer>) {
        insertProject(project)
        deleteLayersByProjectId(project.id)
        insertLayers(layers)
    }
}
