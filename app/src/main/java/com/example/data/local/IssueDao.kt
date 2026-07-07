package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface IssueDao {
    @Query("SELECT * FROM issues ORDER BY createdAt DESC")
    fun getAllIssuesFlow(): Flow<List<IssueEntity>>

    @Query("SELECT * FROM issues WHERE id = :id")
    suspend fun getIssueById(id: String): IssueEntity?

    @Query("SELECT * FROM issues WHERE syncState != 'SYNCED'")
    suspend fun getPendingIssues(): List<IssueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIssue(issue: IssueEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIssues(issues: List<IssueEntity>)

    @Update
    suspend fun updateIssue(issue: IssueEntity)

    @Delete
    suspend fun deleteIssue(issue: IssueEntity)

    @Query("DELETE FROM issues WHERE id = :id")
    suspend fun deleteIssueById(id: String)

    @Query("DELETE FROM issues")
    suspend fun clearAll()

    // Draft persistence
    @Query("SELECT * FROM issue_drafts WHERE id = :id")
    suspend fun getDraft(id: String = "current_draft"): IssueDraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDraft(draft: IssueDraftEntity)

    @Query("DELETE FROM issue_drafts WHERE id = :id")
    suspend fun clearDraft(id: String = "current_draft")
}
