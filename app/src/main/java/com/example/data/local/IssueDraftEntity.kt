package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "issue_drafts")
data class IssueDraftEntity(
    @PrimaryKey val id: String = "current_draft",
    val title: String = "",
    val description: String = "",
    val priority: String = "MEDIUM",
    val lastUpdated: Long = System.currentTimeMillis()
)
