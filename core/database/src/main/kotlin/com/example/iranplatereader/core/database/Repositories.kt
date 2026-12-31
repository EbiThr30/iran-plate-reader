package com.example.iranplatereader.core.database

import com.example.iranplatereader.core.model.Project
import com.example.iranplatereader.core.model.ProjectId
import com.example.iranplatereader.core.model.VehicleResult

interface ProjectRepository {
    suspend fun insert(project: Project)
    suspend fun update(project: Project)
    suspend fun getById(id: ProjectId): Project?
    suspend fun listRecent(): List<Project>
    suspend fun delete(id: ProjectId)
}

interface VehicleResultRepository {
    suspend fun upsert(result: VehicleResult)
    suspend fun getById(id: String): VehicleResult?
    suspend fun listByProject(projectId: ProjectId): List<VehicleResult>
    suspend fun listNeedsReview(): List<VehicleResult>
    suspend fun delete(id: String)
}

class RoomProjectRepository(private val dao: ProjectDao) : ProjectRepository {
    override suspend fun insert(project: Project) { dao.insert(project.toEntity()) }
    override suspend fun update(project: Project) { dao.upsert(project.toEntity()) }
    override suspend fun getById(id: ProjectId): Project? =
        dao.findById(id.toString())?.toDomain()
    override suspend fun listRecent(): List<Project> =
        dao.getAll().map(ProjectEntity::toDomain)
    override suspend fun delete(id: ProjectId) { dao.deleteById(id.toString()) }
}

class RoomVehicleResultRepository(private val dao: VehicleResultDao) : VehicleResultRepository {
    override suspend fun upsert(result: VehicleResult) { dao.upsert(result.toEntity()) }
    override suspend fun getById(id: String): VehicleResult? =
        dao.findById(id)?.toDomain()
    override suspend fun listByProject(projectId: ProjectId): List<VehicleResult> =
        dao.listByProject(projectId.toString()).map(VehicleResultEntity::toDomain)
    override suspend fun listNeedsReview(): List<VehicleResult> =
        dao.listNeedsReview().map(VehicleResultEntity::toDomain)
    override suspend fun delete(id: String) { dao.deleteById(id) }
}
