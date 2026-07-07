package com.example.data.remote

import com.example.data.local.IssueEntity
import com.example.data.local.IssuePriority
import com.example.data.local.IssueStatus
import com.example.data.local.SyncState
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class IssueDto(
    @Json(name = "id") val id: String,
    @Json(name = "title") val title: String,
    @Json(name = "description") val description: String,
    @Json(name = "priority") val priority: String, // "LOW", "MEDIUM", "HIGH"
    @Json(name = "status") val status: String,     // "OPEN", "IN_PROGRESS", "CLOSED"
    @Json(name = "createdAt") val createdAt: Long
) {
    fun toEntity(syncState: SyncState = SyncState.SYNCED): IssueEntity {
        return IssueEntity(
            id = id,
            title = title,
            description = description,
            priority = try { IssuePriority.valueOf(priority) } catch (e: Exception) { IssuePriority.MEDIUM },
            status = try { IssueStatus.valueOf(status) } catch (e: Exception) { IssueStatus.OPEN },
            createdAt = createdAt,
            syncState = syncState
        )
    }

    companion object {
        fun fromEntity(entity: IssueEntity): IssueDto {
            return IssueDto(
                id = entity.id,
                title = entity.title,
                description = entity.description,
                priority = entity.priority.name,
                status = entity.status.name,
                createdAt = entity.createdAt
            )
        }
    }
}
