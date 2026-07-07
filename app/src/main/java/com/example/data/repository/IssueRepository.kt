package com.example.data.repository

import com.example.data.local.*
import com.example.data.remote.BugTrackerApiService
import com.example.data.remote.IssueDto
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import java.io.IOException

class IssueRepository(
    private val issueDao: IssueDao,
    private val apiService: BugTrackerApiService
) {
    val allIssues: Flow<List<IssueEntity>> = issueDao.getAllIssuesFlow()

    // CRUD - Create
    suspend fun createIssue(title: String, description: String, priority: IssuePriority): IssueEntity {
        val id = java.util.UUID.randomUUID().toString()
        val newIssue = IssueEntity(
            id = id,
            title = title,
            description = description,
            priority = priority,
            status = IssueStatus.OPEN,
            syncState = SyncState.PENDING_INSERT
        )
        issueDao.insertIssue(newIssue)
        return newIssue
    }

    // CRUD - Update
    suspend fun updateIssue(issue: IssueEntity) {
        val updatedIssue = issue.copy(
            syncState = if (issue.syncState == SyncState.PENDING_INSERT) SyncState.PENDING_INSERT else SyncState.PENDING_UPDATE
        )
        issueDao.insertIssue(updatedIssue)
    }

    // CRUD - Delete
    suspend fun deleteIssue(issue: IssueEntity) {
        if (issue.syncState == SyncState.PENDING_INSERT) {
            // Never synced to server, can just delete locally
            issueDao.deleteIssueById(issue.id)
        } else {
            // Mark as pending delete
            val pendingDeleteIssue = issue.copy(syncState = SyncState.PENDING_DELETE)
            issueDao.insertIssue(pendingDeleteIssue)
        }
    }

    // Persist in-progress drafts
    suspend fun getDraft(): IssueDraftEntity {
        return issueDao.getDraft() ?: IssueDraftEntity()
    }

    suspend fun saveDraft(title: String, description: String, priority: String) {
        issueDao.saveDraft(
            IssueDraftEntity(
                title = title,
                description = description,
                priority = priority,
                lastUpdated = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearDraft() {
        issueDao.clearDraft()
    }

    // Sync remote updates into local database
    suspend fun refreshIssues() {
        try {
            // 1. Get issues from server
            val remoteIssues = apiService.getIssues()
            
            // 2. Resolve merge conflicts: update local db with remote copies,
            // but PRESERVE local pending items (not synced yet)
            remoteIssues.forEach { remoteDto ->
                val localCopy = issueDao.getIssueById(remoteDto.id)
                if (localCopy == null) {
                    issueDao.insertIssue(remoteDto.toEntity(SyncState.SYNCED))
                } else if (localCopy.syncState == SyncState.SYNCED) {
                    // Update if locally clean to reflect server truth
                    issueDao.insertIssue(remoteDto.toEntity(SyncState.SYNCED))
                }
                // If localCopy has pending insert/update/delete, we preserve local changes
            }
        } catch (e: Exception) {
            throw IOException("Failed to refresh issues from remote backend", e)
        }
    }

    // Push local offline modifications to server
    suspend fun syncPendingIssues(): SyncResult {
        val pendingIssues = issueDao.getPendingIssues()
        if (pendingIssues.isEmpty()) {
            return SyncResult.Success(0)
        }

        var successCount = 0
        var failedCount = 0
        var lastError: Exception? = null

        for (issue in pendingIssues) {
            try {
                // Wrap each individual sync operation in retry logic with backoff
                retryWithBackoff(times = 3, initialDelay = 500L) {
                    when (issue.syncState) {
                        SyncState.PENDING_INSERT -> {
                            val dto = IssueDto.fromEntity(issue)
                            apiService.createIssue(dto)
                            // Mark local as successfully synced
                            issueDao.insertIssue(issue.copy(syncState = SyncState.SYNCED, syncAttempts = 0))
                            successCount++
                        }
                        SyncState.PENDING_UPDATE -> {
                            val dto = IssueDto.fromEntity(issue)
                            apiService.updateIssue(issue.id, dto)
                            issueDao.insertIssue(issue.copy(syncState = SyncState.SYNCED, syncAttempts = 0))
                            successCount++
                        }
                        SyncState.PENDING_DELETE -> {
                            apiService.deleteIssue(issue.id)
                            issueDao.deleteIssueById(issue.id)
                            successCount++
                        }
                        SyncState.SYNCED -> { /* no-op */ }
                    }
                }
            } catch (e: Exception) {
                failedCount++
                lastError = e
                // Increment failed sync attempts inside local DB for diagnostics/retry policies
                issueDao.insertIssue(
                    issue.copy(
                        syncAttempts = issue.syncAttempts + 1,
                        lastSyncAttempt = System.currentTimeMillis()
                    )
                )
            }
        }

        return if (failedCount > 0) {
            SyncResult.Error(failedCount, lastError ?: IOException("Synchronization failed for some issues"))
        } else {
            SyncResult.Success(successCount)
        }
    }

    // Helper utility for Exponential Backoff Retry Mechanism
    private suspend fun <T> retryWithBackoff(
        times: Int,
        initialDelay: Long,
        factor: Double = 2.0,
        block: suspend () -> T
    ): T {
        var currentDelay = initialDelay
        repeat(times - 1) { attempt ->
            try {
                return block()
            } catch (e: Exception) {
                // Only retry on network issues, server errors, etc.
                if (e is IOException || e.message?.contains("500") == true) {
                    delay(currentDelay)
                    currentDelay = (currentDelay * factor).toLong()
                } else {
                    throw e
                }
            }
        }
        return block() // Last attempt without catch
    }
}

sealed class SyncResult {
    data class Success(val syncedCount: Int) : SyncResult()
    data class Error(val failedCount: Int, val exception: Throwable) : SyncResult()
}
