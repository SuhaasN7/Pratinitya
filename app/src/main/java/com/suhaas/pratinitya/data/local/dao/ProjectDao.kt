package com.suhaas.pratinitya.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.suhaas.pratinitya.data.local.entity.ProjectEntity
import com.suhaas.pratinitya.data.local.entity.ProjectHeadingEntity
import com.suhaas.pratinitya.data.local.relation.ProjectWithDetails
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

    @Query("SELECT * FROM projects ORDER BY sortOrder ASC, createdAt ASC")
    fun getAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE areaId = :areaId ORDER BY sortOrder ASC, createdAt ASC")
    fun getProjectsByArea(areaId: Long): Flow<List<ProjectEntity>>

    @Transaction
    @Query("SELECT * FROM projects ORDER BY sortOrder ASC, createdAt ASC")
    fun getAllProjectsWithDetails(): Flow<List<ProjectWithDetails>>

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM projects")
    suspend fun getMaxSortOrder(): Int

    @Query("UPDATE projects SET areaId = NULL, updatedAt = :updatedAt WHERE areaId = :areaId")
    suspend fun clearAreaForProjects(areaId: Long, updatedAt: Long)

    @Transaction
    @Query("SELECT * FROM projects WHERE id = :projectId")
    fun getProjectWithDetails(projectId: Long): Flow<ProjectWithDetails?>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    suspend fun getProjectById(projectId: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Delete
    suspend fun deleteProject(project: ProjectEntity)

    // Headings
    @Query("SELECT * FROM project_headings WHERE projectId = :projectId ORDER BY sortOrder ASC, createdAt ASC")
    fun getHeadingsForProject(projectId: Long): Flow<List<ProjectHeadingEntity>>

    @Query("SELECT * FROM project_headings WHERE id = :headingId")
    suspend fun getHeadingById(headingId: Long): ProjectHeadingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHeading(heading: ProjectHeadingEntity): Long

    @Update
    suspend fun updateHeading(heading: ProjectHeadingEntity)

    @Delete
    suspend fun deleteHeading(heading: ProjectHeadingEntity)
}
