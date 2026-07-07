package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class IssuePriority {
    LOW, MEDIUM, HIGH
}

enum class IssueStatus {
    OPEN, IN_PROGRESS, CLOSED
}

enum class SyncState {
    SYNCED,
    PENDING_INSERT,
    PENDING_UPDATE,
    PENDING_DELETE
}

@Entity(tableName = "issues")
data class IssueEntity(
    @PrimaryKey val id: String, // UUID generated offline or remote ID
    val title: String,
    val description: String,
    val priority: IssuePriority,
    val status: IssueStatus,
    val createdAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING_INSERT,
    val lastSyncAttempt: Long = 0L,
    val syncAttempts: Int = 0
)
