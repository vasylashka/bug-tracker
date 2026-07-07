package com.example.ui.screens

import android.text.format.DateUtils
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.IssueEntity
import com.example.data.local.IssuePriority
import com.example.data.local.IssueStatus
import com.example.data.local.SyncState
import com.example.ui.viewmodel.BugTrackerViewModel
import com.example.ui.viewmodel.SyncUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BugTrackerScreen(
    viewModel: BugTrackerViewModel,
    modifier: Modifier = Modifier
) {
    val issues by viewModel.issues.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val isServerOnline by viewModel.isServerOnline.collectAsStateWithLifecycle()
    val simulateError500 by viewModel.simulateError500.collectAsStateWithLifecycle()

    val draftTitle by viewModel.draftTitle.collectAsStateWithLifecycle()
    val draftDescription by viewModel.draftDescription.collectAsStateWithLifecycle()
    val draftPriority by viewModel.draftPriority.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedFilterStatus by remember { mutableStateOf<IssueStatus?>(null) }
    var selectedFilterPriority by remember { mutableStateOf<IssuePriority?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.BugReport,
                            contentDescription = "Bug Tracker Logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Bug Tracker",
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                },
                actions = {
                    // Sync Button with animation
                    IconButton(
                        onClick = { viewModel.syncNow() },
                        modifier = Modifier.testTag("manual_sync_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sync Now",
                            tint = if (syncState is SyncUiState.Syncing) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_issue_fab")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Issue Ticket")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // 1. Connection Simulation Control Panel (FOR ASSIGNMENT TESTING)
            NetworkControlDashboard(
                isServerOnline = isServerOnline,
                simulateError500 = simulateError500,
                syncState = syncState,
                pendingCount = issues.count { it.syncState != SyncState.SYNCED },
                onToggleOnline = { viewModel.toggleServerOnline() },
                onToggle500 = { viewModel.toggleSimulateError500() },
                onSyncNow = { viewModel.syncNow() }
            )

            // 2. Filters Row
            FilterRow(
                selectedStatus = selectedFilterStatus,
                onStatusSelected = { selectedFilterStatus = it },
                selectedPriority = selectedFilterPriority,
                onPrioritySelected = { selectedFilterPriority = it }
            )

            // 3. Issue List
            val filteredIssues = issues.filter { issue ->
                val statusMatch = selectedFilterStatus == null || issue.status == selectedFilterStatus
                val priorityMatch = selectedFilterPriority == null || issue.priority == selectedFilterPriority
                val activeDeletedMatch = issue.syncState != SyncState.PENDING_DELETE
                statusMatch && priorityMatch && activeDeletedMatch
            }

            if (filteredIssues.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "No Issues",
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "All clean!",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No matching issues found. Create a new bug issue ticket to get started.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 80.dp)
                ) {
                    items(filteredIssues, key = { it.id }) { issue ->
                        IssueItemCard(
                            issue = issue,
                            onStatusChange = { newStatus ->
                                viewModel.updateIssueStatus(issue, newStatus)
                            },
                            onDelete = {
                                viewModel.deleteIssue(issue)
                            }
                        )
                    }
                }
            }
        }
    }

    // 4. Create Issue Dialog / Form (persisted to Drafts inside the Database!)
    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.BugReport,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Report Bug Ticket", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Inputs auto-save as drafts, preventing loss on crash or closure.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { viewModel.onDraftTitleChanged(it) },
                        label = { Text("Issue Title") },
                        placeholder = { Text("e.g. Crash on login screen") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("issue_title_input"),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = draftDescription,
                        onValueChange = { viewModel.onDraftDescriptionChanged(it) },
                        label = { Text("Description") },
                        placeholder = { Text("Describe steps to reproduce the bug...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .padding(bottom = 16.dp)
                            .testTag("issue_desc_input")
                    )

                    Text(
                        "Priority Level",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IssuePriority.values().forEach { priority ->
                            val isSelected = draftPriority == priority
                            val chipColor = when (priority) {
                                IssuePriority.LOW -> Color(0xFF4CAF50)
                                IssuePriority.MEDIUM -> Color(0xFFFF9800)
                                IssuePriority.HIGH -> Color(0xFFF44336)
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.onDraftPriorityChanged(priority) },
                                label = { Text(priority.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = chipColor.copy(alpha = 0.2f),
                                    selectedLabelColor = chipColor,
                                    selectedLeadingIconColor = chipColor
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    selectedBorderColor = chipColor,
                                    selectedBorderWidth = 1.5.dp,
                                    enabled = true,
                                    selected = isSelected
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createIssue()
                        showCreateDialog = false
                    },
                    enabled = draftTitle.trim().isNotEmpty() && draftTitle.length <= 80,
                    modifier = Modifier.testTag("submit_issue_button")
                ) {
                    Text("Submit Ticket")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
fun NetworkControlDashboard(
    isServerOnline: Boolean,
    simulateError500: Boolean,
    syncState: SyncUiState,
    pendingCount: Int,
    onToggleOnline: () -> Unit,
    onToggle500: () -> Unit,
    onSyncNow: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        shape = RoundedCornerShape(16.dp),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Dashboard header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sync & Connection Simulator",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                // Connection Indicator Badge
                Surface(
                    color = if (isServerOnline) Color(0xFF4CAF50).copy(alpha = 0.15f) else Color(0xFFF44336).copy(alpha = 0.15f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isServerOnline) Color(0xFF4CAF50) else Color(0xFFF44336))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isServerOnline) "SERVER ONLINE" else "SERVER OFFLINE",
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (isServerOnline) Color(0xFF4CAF50) else Color(0xFFF44336)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Switch controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Online/Offline switch
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onToggleOnline() },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(12.dp),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Online State", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(
                                if (isServerOnline) "Connected" else "Disconnected",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                        Switch(
                            checked = isServerOnline,
                            onCheckedChange = { onToggleOnline() },
                            thumbContent = if (isServerOnline) {
                                { Icon(Icons.Default.Wifi, null, modifier = Modifier.size(12.dp)) }
                            } else {
                                { Icon(Icons.Default.WifiOff, null, modifier = Modifier.size(12.dp)) }
                            }
                        )
                    }
                }

                // Simulate 500 switch
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onToggle500() },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(12.dp),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Simulate 500", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(
                                if (simulateError500) "Internal Error" else "Normal Response",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                        Switch(
                            checked = simulateError500,
                            onCheckedChange = { onToggle500() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFFF44336),
                                checkedTrackColor = Color(0xFFF44336).copy(alpha = 0.3f)
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Sync Status Indicator and Info Row
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                border = CardDefaults.outlinedCardBorder()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Local Outbox Queue: $pendingCount pending items",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = if (pendingCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                        
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        // Sync UI text
                        val statusText = when (syncState) {
                            is SyncUiState.Idle -> "Ready to sync"
                            is SyncUiState.Syncing -> "Sync in progress (exponential retries active)..."
                            is SyncUiState.Success -> "All changes successfully uploaded!"
                            is SyncUiState.Error -> "Failed: ${syncState.errorMessage} (queued offline)"
                        }
                        
                        val statusColor = when (syncState) {
                            is SyncUiState.Idle -> MaterialTheme.colorScheme.outline
                            is SyncUiState.Syncing -> MaterialTheme.colorScheme.primary
                            is SyncUiState.Success -> Color(0xFF4CAF50)
                            is SyncUiState.Error -> Color(0xFFF44336)
                        }

                        Text(
                            text = statusText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }

                    if (pendingCount > 0 || syncState is SyncUiState.Error) {
                        Button(
                            onClick = onSyncNow,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Retry Sync", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FilterRow(
    selectedStatus: IssueStatus?,
    onStatusSelected: (IssueStatus?) -> Unit,
    selectedPriority: IssuePriority?,
    onPrioritySelected: (IssuePriority?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.FilterList,
            contentDescription = "Filters",
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(20.dp)
        )

        // Status filter dropdown/chips
        Box {
            var expandedStatus by remember { mutableStateOf(false) }
            InputChip(
                selected = selectedStatus != null,
                onClick = { expandedStatus = true },
                label = { Text(selectedStatus?.name ?: "All Statuses") },
                trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) }
            )
            DropdownMenu(expanded = expandedStatus, onDismissRequest = { expandedStatus = false }) {
                DropdownMenuItem(text = { Text("All Statuses") }, onClick = { onStatusSelected(null); expandedStatus = false })
                IssueStatus.values().forEach { status ->
                    DropdownMenuItem(text = { Text(status.name) }, onClick = { onStatusSelected(status); expandedStatus = false })
                }
            }
        }

        // Priority filter dropdown/chips
        Box {
            var expandedPriority by remember { mutableStateOf(false) }
            InputChip(
                selected = selectedPriority != null,
                onClick = { expandedPriority = true },
                label = { Text(selectedPriority?.name ?: "All Priorities") },
                trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) }
            )
            DropdownMenu(expanded = expandedPriority, onDismissRequest = { expandedPriority = false }) {
                DropdownMenuItem(text = { Text("All Priorities") }, onClick = { onPrioritySelected(null); expandedPriority = false })
                IssuePriority.values().forEach { priority ->
                    DropdownMenuItem(text = { Text(priority.name) }, onClick = { onPrioritySelected(priority); expandedPriority = false })
                }
            }
        }
    }
}

@Composable
fun IssueItemCard(
    issue: IssueEntity,
    onStatusChange: (IssueStatus) -> Unit,
    onDelete: () -> Unit
) {
    val priorityColor = when (issue.priority) {
        IssuePriority.LOW -> Color(0xFF4CAF50)
        IssuePriority.MEDIUM -> Color(0xFFFF9800)
        IssuePriority.HIGH -> Color(0xFFF44336)
    }

    val statusIcon = when (issue.status) {
        IssueStatus.OPEN -> Icons.Outlined.ErrorOutline
        IssueStatus.IN_PROGRESS -> Icons.Outlined.PlayCircleOutline
        IssueStatus.CLOSED -> Icons.Outlined.CheckCircleOutline
    }

    val statusColor = when (issue.status) {
        IssueStatus.OPEN -> Color(0xFF2196F3)
        IssueStatus.IN_PROGRESS -> Color(0xFF9C27B0)
        IssueStatus.CLOSED -> Color(0xFF4CAF50)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("issue_card_${issue.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header: Issue status, Priority & Sync status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Priority Badge
                Surface(
                    color = priorityColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${issue.priority.name} PRIORITY",
                        color = priorityColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Sync State indicator
                    val syncIcon = when (issue.syncState) {
                        SyncState.SYNCED -> Icons.Default.CloudQueue to Color(0xFF4CAF50)
                        SyncState.PENDING_INSERT -> Icons.Default.CloudUpload to Color(0xFFFF9800)
                        SyncState.PENDING_UPDATE -> Icons.Default.CloudUpload to Color(0xFFFF9800)
                        SyncState.PENDING_DELETE -> Icons.Default.CloudOff to Color(0xFFF44336)
                    }

                    Icon(
                        imageVector = syncIcon.first,
                        contentDescription = "Sync Status",
                        tint = syncIcon.second,
                        modifier = Modifier.size(16.dp)
                    )

                    Text(
                        text = when (issue.syncState) {
                            SyncState.SYNCED -> "Synced"
                            SyncState.PENDING_INSERT -> "Queued Offline (Pending Post)"
                            SyncState.PENDING_UPDATE -> "Queued Offline (Pending Put)"
                            SyncState.PENDING_DELETE -> "Queued Offline (Pending Delete)"
                        },
                        fontSize = 10.sp,
                        color = syncIcon.second,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Body: Title and description
            Text(
                text = issue.title,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = issue.description.ifEmpty { "No description provided." },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Status Badge & Metadata (Timestamp)
            Divider(color = MaterialTheme.colorScheme.surfaceVariant, thickness = 1.dp)

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Interactive status dropdown switcher
                var expandedStatusMenu by remember { mutableStateOf(false) }

                Box {
                    Surface(
                        color = statusColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable { expandedStatusMenu = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = issue.status.name.replace("_", " "),
                                color = statusColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = expandedStatusMenu,
                        onDismissRequest = { expandedStatusMenu = false }
                    ) {
                        IssueStatus.values().forEach { targetStatus ->
                            DropdownMenuItem(
                                text = { Text(targetStatus.name.replace("_", " ")) },
                                leadingIcon = {
                                    val icon = when (targetStatus) {
                                        IssueStatus.OPEN -> Icons.Outlined.ErrorOutline
                                        IssueStatus.IN_PROGRESS -> Icons.Outlined.PlayCircleOutline
                                        IssueStatus.CLOSED -> Icons.Outlined.CheckCircleOutline
                                    }
                                    Icon(icon, null, modifier = Modifier.size(16.dp))
                                },
                                onClick = {
                                    onStatusChange(targetStatus)
                                    expandedStatusMenu = false
                                }
                            )
                        }
                    }
                }

                // Metadata: Creation Date & Delete option
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val relativeTime = DateUtils.getRelativeTimeSpanString(
                        issue.createdAt,
                        System.currentTimeMillis(),
                        DateUtils.MINUTE_IN_MILLIS
                    ).toString()

                    Text(
                        text = relativeTime,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.outline
                    )

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(24.dp)
                            .testTag("delete_issue_${issue.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Issue",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Diagnostics info if sync failed
            if (issue.syncAttempts > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.SyncProblem,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Failed syncs: ${issue.syncAttempts}. Will auto-retry on connection restoral.",
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
