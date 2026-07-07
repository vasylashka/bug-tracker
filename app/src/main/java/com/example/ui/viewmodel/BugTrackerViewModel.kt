package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.IssueEntity
import com.example.data.local.IssuePriority
import com.example.data.local.IssueStatus
import com.example.data.remote.MockServerState
import com.example.data.local.SyncState
import com.example.data.remote.BugTrackerApiService
import com.example.data.remote.MockInterceptor
import com.example.data.repository.IssueRepository
import com.example.data.repository.SyncResult
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

sealed class SyncUiState {
    object Idle : SyncUiState()
    object Syncing : SyncUiState()
    data class Success(val count: Int) : SyncUiState()
    data class Error(val failedCount: Int, val errorMessage: String) : SyncUiState()
}

class BugTrackerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: IssueRepository

    // Expose flows for state management
    val issues: StateFlow<List<IssueEntity>>
    
    private val _syncState = MutableStateFlow<SyncUiState>(SyncUiState.Idle)
    val syncState: StateFlow<SyncUiState> = _syncState.asStateFlow()

    // Form states (Drafts)
    private val _draftTitle = MutableStateFlow("")
    val draftTitle = _draftTitle.asStateFlow()

    private val _draftDescription = MutableStateFlow("")
    val draftDescription = _draftDescription.asStateFlow()

    private val _draftPriority = MutableStateFlow(IssuePriority.MEDIUM)
    val draftPriority = _draftPriority.asStateFlow()

    // Network Simulation Toggles
    private val _isServerOnline = MutableStateFlow(MockServerState.isOnline)
    val isServerOnline = _isServerOnline.asStateFlow()

    private val _simulateError500 = MutableStateFlow(MockServerState.simulateError500)
    val simulateError500 = _simulateError500.asStateFlow()

    init {
        // Initialize Database and DAO
        val database = AppDatabase.getDatabase(application)
        val dao = database.issueDao()

        // Configure Retrofit client with custom MockInterceptor
        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(MockInterceptor())
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl("https://api.github-issues-mock.com/") // Fictional URL intercepted locally
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()

        val apiService = retrofit.create(BugTrackerApiService::class.java)

        // Initialize repository
        repository = IssueRepository(dao, apiService)
        issues = repository.allIssues.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        // Load persisted draft on startup (lifecycle resilient!)
        viewModelScope.launch {
            val savedDraft = repository.getDraft()
            _draftTitle.value = savedDraft.title
            _draftDescription.value = savedDraft.description
            _draftPriority.value = try {
                IssuePriority.valueOf(savedDraft.priority)
            } catch (e: Exception) {
                IssuePriority.MEDIUM
            }
        }
    }

    // Update Draft on user input change and auto-save to Room DB
    fun onDraftTitleChanged(newTitle: String) {
        _draftTitle.value = newTitle
        saveDraftToDb()
    }

    fun onDraftDescriptionChanged(newDesc: String) {
        _draftDescription.value = newDesc
        saveDraftToDb()
    }

    fun onDraftPriorityChanged(newPriority: IssuePriority) {
        _draftPriority.value = newPriority
        saveDraftToDb()
    }

    private fun saveDraftToDb() {
        viewModelScope.launch {
            repository.saveDraft(
                title = _draftTitle.value,
                description = _draftDescription.value,
                priority = _draftPriority.value.name
            )
        }
    }

    // CRUD: Create Issue
    fun createIssue() {
        val title = _draftTitle.value.trim()
        val description = _draftDescription.value.trim()
        val priority = _draftPriority.value

        if (title.isEmpty()) return

        viewModelScope.launch {
            // Save locally
            repository.createIssue(title, description, priority)
            
            // Clear drafts locally and in DB
            _draftTitle.value = ""
            _draftDescription.value = ""
            _draftPriority.value = IssuePriority.MEDIUM
            repository.clearDraft()

            // Trigger sync immediately (non-blocking)
            syncNow()
        }
    }

    // CRUD: Update Issue Status
    fun updateIssueStatus(issue: IssueEntity, newStatus: IssueStatus) {
        viewModelScope.launch {
            repository.updateIssue(issue.copy(status = newStatus))
            syncNow()
        }
    }

    // CRUD: Delete Issue
    fun deleteIssue(issue: IssueEntity) {
        viewModelScope.launch {
            repository.deleteIssue(issue)
            syncNow()
        }
    }

    // Synchronization Trigger
    fun syncNow() {
        viewModelScope.launch {
            _syncState.value = SyncUiState.Syncing
            
            // 1. Refresh latest issues from backend (PULL)
            try {
                repository.refreshIssues()
            } catch (e: Exception) {
                // If pull fails, we still try to push local pending changes
            }

            // 2. Sync pending offline creations/updates/deletions (PUSH)
            when (val pushResult = repository.syncPendingIssues()) {
                is SyncResult.Success -> {
                    _syncState.value = SyncUiState.Success(pushResult.syncedCount)
                }
                is SyncResult.Error -> {
                    _syncState.value = SyncUiState.Error(
                        pushResult.failedCount,
                        pushResult.exception.message ?: "Sync failed"
                    )
                }
            }
        }
    }

    // Interactive network controls for assignment testing/demonstration
    fun toggleServerOnline() {
        MockServerState.isOnline = !MockServerState.isOnline
        _isServerOnline.value = MockServerState.isOnline
        if (MockServerState.isOnline) {
            syncNow() // Auto-sync as soon as server returns online
        }
    }

    fun toggleSimulateError500() {
        MockServerState.simulateError500 = !MockServerState.simulateError500
        _simulateError500.value = MockServerState.simulateError500
    }
}
