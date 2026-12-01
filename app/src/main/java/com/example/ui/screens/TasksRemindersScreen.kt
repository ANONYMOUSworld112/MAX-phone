package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DefaultTaskCategories
import com.example.data.local.ReminderEntity
import com.example.data.local.TaskCategoryEntity
import com.example.data.local.TaskEntity
import com.example.data.local.TaskStepEntity
import com.example.data.local.TaskTagEntity
import com.example.data.local.parsedTags
import com.example.data.repository.MAX_ACTIVE_REMINDERS
import com.example.data.repository.MAX_ACTIVE_TASKS
import com.example.data.repository.formatShortTime
import com.example.data.repository.isSameLocalDay
import com.example.ui.BreakdownDialogState
import com.example.ui.components.AddCategoryDialog
import com.example.ui.components.CategoryBadgePill
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.rememberVoiceHapticController
import com.example.ui.components.DateGroupHeaderRow
import com.example.ui.components.DateWiseTaskGroup
import com.example.ui.components.DoneSoFarSummaryCard
import com.example.ui.components.EditTaskCategoryTagsDialog
import com.example.ui.components.TagFilterRow
import com.example.ui.components.TaskTagsStrip
import com.example.ui.components.TimelineTaskRow
import com.example.ui.components.buildCategoryColorMap
import com.example.ui.components.groupTasksDateAndTimeWise
import com.example.ui.components.rememberSmoothFlingBehavior
import com.example.ui.components.timelineTimestampUtc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
private data class TasksComputedSnapshot(
    val categoryCounts: Map<String, Int>,
    val allAvailableTags: List<String>,
    val categoryAndTagFilteredTasks: List<TaskEntity>,
    val stepsByTask: Map<String, List<TaskStepEntity>>
)

private fun computeTasksSnapshot(
    tasks: List<TaskEntity>,
    taskSteps: List<TaskStepEntity>,
    tags: List<TaskTagEntity>,
    selectedCategory: String?,
    selectedTag: String?,
    searchQuery: String,
    priorityFilter: String
): TasksComputedSnapshot {
    val categoryCounts = tasks.groupingBy { it.category }.eachCount()
    val fromTasks = tasks.flatMap { it.parsedTags() }
    val fromDb = tags.map { it.name }
    val allAvailableTags = (fromTasks + fromDb)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinctBy { it.lowercase() }
        .sortedBy { it.lowercase() }
    val q = searchQuery.trim().lowercase()
    val categoryAndTagFilteredTasks = tasks.filter { task ->
        val catOk = selectedCategory == null || task.category.equals(selectedCategory, ignoreCase = true)
        val tagOk = selectedTag == null || task.parsedTags().any { it.equals(selectedTag, ignoreCase = true) }
        val prioOk = priorityFilter == "ALL" || task.priority.equals(priorityFilter, ignoreCase = true)
        val queryOk = q.isEmpty() ||
            task.title.lowercase().contains(q) ||
            task.description.lowercase().contains(q) ||
            task.category.lowercase().contains(q)
        catOk && tagOk && prioOk && queryOk
    }
    val stepsByTask = taskSteps.groupBy { it.taskId }
    return TasksComputedSnapshot(
        categoryCounts = categoryCounts,
        allAvailableTags = allAvailableTags,
        categoryAndTagFilteredTasks = categoryAndTagFilteredTasks,
        stepsByTask = stepsByTask
    )
}

@Immutable
private data class TasksTimelineComputedSnapshot(
    val completedScopedTasks: List<TaskEntity>,
    val dateGroups: List<DateWiseTaskGroup>
)

private fun computeTasksTimelineSnapshot(
    categoryAndTagFilteredTasks: List<TaskEntity>,
    taskFilter: String,
    dateRangeFilter: String,
    now: Long
): TasksTimelineComputedSnapshot {
    val completedScopedTasks = categoryAndTagFilteredTasks.filter { it.status == "DONE" }
    val baseList = if (taskFilter == "DONE") completedScopedTasks else categoryAndTagFilteredTasks
    val dateScopedList = when (dateRangeFilter) {
        "TODAY" -> baseList.filter { isSameLocalDay(it.timelineTimestampUtc(), now) }
        "WEEK" -> baseList.filter { it.timelineTimestampUtc() >= now - 7L * 24L * 60L * 60L * 1000L }
        "MONTH" -> baseList.filter { it.timelineTimestampUtc() >= now - 30L * 24L * 60L * 60L * 1000L }
        else -> baseList
    }
    val dateGroups = groupTasksDateAndTimeWise(dateScopedList, now)
    return TasksTimelineComputedSnapshot(
        completedScopedTasks = completedScopedTasks,
        dateGroups = dateGroups
    )
}

@Immutable
data class TasksRemindersUiState(
    val tasks: List<TaskEntity>,
    val taskSteps: List<TaskStepEntity>,
    val categories: List<TaskCategoryEntity> = emptyList(),
    val tags: List<TaskTagEntity> = emptyList(),
    val selectedCategory: String? = null,
    val selectedTag: String? = null,
    val taskFilter: String = "OPEN",
    val reminders: List<ReminderEntity>,
    val breakdownDialog: BreakdownDialogState,
    val notificationsEnabled: Boolean,
    val exactAlarmsEnabled: Boolean
)

@Immutable
data class TasksRemindersActions(
    val onSelectCategory: (String?) -> Unit = {},
    val onSelectTag: (String?) -> Unit = {},
    val onSelectTaskFilter: (String) -> Unit = {},
    val onAddCategory: (name: String, colorHex: Long) -> Unit = { _, _ -> },
    val onUpdateTaskCategoryAndTags: (taskId: String, category: String, tags: List<String>) -> Unit = { _, _, _ -> },
    val onAddTask: (title: String, desc: String, priority: String, category: String, topThree: Boolean, followUp: String?, dueAtUtc: Long?, tags: List<String>) -> Unit = { _, _, _, _, _, _, _, _ -> },
    val onToggleTaskDone: (String) -> Unit = {},
    val onToggleTopThree: (String) -> Unit = {},
    val onDeleteTask: (String) -> Unit = {},
    val onToggleTaskStep: (String, Boolean) -> Unit = { _, _ -> },
    val onRequestBreakdown: (TaskEntity) -> Unit = {},
    val onUpdateBreakdownStep: (Int, String) -> Unit = { _, _ -> },
    val onRemoveBreakdownStep: (Int) -> Unit = {},
    val onSaveBreakdown: () -> Unit = {},
    val onDismissBreakdown: () -> Unit = {},
    val onAddReminder: (title: String, triggerAtUtc: Long, recurrenceFreq: String, recurrenceInterval: Int, priority: String) -> Unit = { _, _, _, _, _ -> },
    val onMarkReminderDone: (String) -> Unit = {},
    val onSnoozeReminder: (String) -> Unit = {},
    val onSkipReminder: (String) -> Unit = {},
    val onDeleteReminder: (String) -> Unit = {},
    val onRequestNotificationPermission: () -> Unit = {},
    val onOpenAlarmSettings: () -> Unit = {}
)

@Composable
fun TasksRemindersScreen(
    state: TasksRemindersUiState,
    actions: TasksRemindersActions
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Tasks, 1 = Reminders
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showAddReminderDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var editingMetaTask by remember { mutableStateOf<TaskEntity?>(null) }

    val activeTaskCount = remember(state.tasks) { state.tasks.count { it.status != "DONE" } }
    val activeReminderCount = remember(state.reminders) {
        state.reminders.count { it.state == "SCHEDULED" || it.state == "SNOOZED" || it.state == "MISSED" }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Stitch Priority Feed Greeting & + Create Capsule Header (code_93523e2d.html)
            TasksPriorityFeedTopBar(
                selectedTab = selectedTab,
                activeTaskCount = activeTaskCount,
                activeReminderCount = activeReminderCount,
                onSelectTab = { selectedTab = it },
                onCreateClick = {
                    if (selectedTab == 0) showAddTaskDialog = true else showAddReminderDialog = true
                }
            )

            if (selectedTab == 0) {
                TasksTabSection(
                    tasks = state.tasks,
                    taskSteps = state.taskSteps,
                    categories = state.categories,
                    tags = state.tags,
                    selectedCategory = state.selectedCategory,
                    selectedTag = state.selectedTag,
                    taskFilter = state.taskFilter,
                    onSelectCategory = actions.onSelectCategory,
                    onSelectTag = actions.onSelectTag,
                    onSelectTaskFilter = actions.onSelectTaskFilter,
                    onShowAddCategoryDialog = { showAddCategoryDialog = true },
                    onShowAddTaskDialog = { showAddTaskDialog = true },
                    onQuickAddTask = { quickTitle ->
                        actions.onAddTask(
                            quickTitle,
                            "",
                            "NORMAL",
                            state.selectedCategory ?: "Work",
                            false,
                            null,
                            null,
                            emptyList()
                        )
                    },
                    onEditTaskMeta = { editingMetaTask = it },
                    onToggleTaskDone = actions.onToggleTaskDone,
                    onToggleTopThree = actions.onToggleTopThree,
                    onDeleteTask = actions.onDeleteTask,
                    onToggleTaskStep = actions.onToggleTaskStep,
                    onRequestBreakdown = actions.onRequestBreakdown
                )
            } else {
                RemindersTabSection(
                    reminders = state.reminders,
                    activeReminderCount = activeReminderCount,
                    notificationsEnabled = state.notificationsEnabled,
                    exactAlarmsEnabled = state.exactAlarmsEnabled,
                    onShowAddReminderDialog = { showAddReminderDialog = true },
                    onMarkReminderDone = actions.onMarkReminderDone,
                    onSnoozeReminder = actions.onSnoozeReminder,
                    onSkipReminder = actions.onSkipReminder,
                    onDeleteReminder = actions.onDeleteReminder,
                    onRequestNotificationPermission = actions.onRequestNotificationPermission,
                    onOpenAlarmSettings = actions.onOpenAlarmSettings
                )
            }
        }

        FloatingActionButton(
            onClick = {
                if (selectedTab == 0) showAddTaskDialog = true else showAddReminderDialog = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag(if (selectedTab == 0) "fab_add_task" else "fab_add_reminder")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = if (selectedTab == 0) "Add task" else "Add reminder")
        }
    }

    if (showAddTaskDialog) {
        AddTaskDialog(
            categories = state.categories,
            existingTags = state.tags,
            initialCategory = state.selectedCategory ?: "Personal",
            onDismiss = { showAddTaskDialog = false },
            onSave = { title, desc, prio, cat, top3, followUp, dueAt, taskTags ->
                actions.onAddTask(title, desc, prio, cat, top3, followUp, dueAt, taskTags)
                showAddTaskDialog = false
            }
        )
    }

    if (showAddCategoryDialog) {
        AddCategoryDialog(
            onDismiss = { showAddCategoryDialog = false },
            onSave = { name, colorHex ->
                actions.onAddCategory(name, colorHex)
                showAddCategoryDialog = false
            }
        )
    }

    val editingTask = editingMetaTask
    if (editingTask != null) {
        EditTaskCategoryTagsDialog(
            task = editingTask,
            categories = state.categories,
            existingTags = state.tags,
            onDismiss = { editingMetaTask = null },
            onSave = { newCategory, newTags ->
                actions.onUpdateTaskCategoryAndTags(editingTask.id, newCategory, newTags)
                editingMetaTask = null
            }
        )
    }

    if (showAddReminderDialog) {
        AddReminderDialog(
            onDismiss = { showAddReminderDialog = false },
            onSave = { title, triggerAt, freq, interval, prio ->
                actions.onAddReminder(title, triggerAt, freq, interval, prio)
                showAddReminderDialog = false
            }
        )
    }

    TaskBreakdownDialogHost(
        breakdownDialog = state.breakdownDialog,
        onUpdateBreakdownStep = actions.onUpdateBreakdownStep,
        onRemoveBreakdownStep = actions.onRemoveBreakdownStep,
        onSaveBreakdown = actions.onSaveBreakdown,
        onDismissBreakdown = actions.onDismissBreakdown
    )
}

@Composable
private fun TasksPriorityFeedTopBar(
    selectedTab: Int,
    activeTaskCount: Int,
    activeReminderCount: Int,
    onSelectTab: (Int) -> Unit,
    onCreateClick: () -> Unit
) {
    val greeting = remember {
        val hr = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        when {
            hr < 12 -> "Good Morning, Alex"
            hr < 17 -> "Good Afternoon, Alex"
            else -> "Good Evening, Alex"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = if (selectedTab == 0) "PRIORITY FEED" else "REMINDER STREAM",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Button(
                onClick = onCreateClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("tasks_top_create_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Create", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }

        // Capsule Switcher: [ Tasks ] | [ Reminders ] preserving tab_tasks & tab_reminders test tags
        Surface(
            color = Color(0xFF1D1B1B),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val isTasksSelected = selectedTab == 0
                Surface(
                    onClick = { onSelectTab(0) },
                    color = if (isTasksSelected) Color(0xFF2B2A2A) else Color.Transparent,
                    shape = RoundedCornerShape(999.dp),
                    border = if (isTasksSelected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    } else {
                        null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_tasks")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = "Tasks ($activeTaskCount/$MAX_ACTIVE_TASKS)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isTasksSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isTasksSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val isRemindersSelected = selectedTab == 1
                Surface(
                    onClick = { onSelectTab(1) },
                    color = if (isRemindersSelected) Color(0xFF2B2A2A) else Color.Transparent,
                    shape = RoundedCornerShape(999.dp),
                    border = if (isRemindersSelected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    } else {
                        null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_reminders")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = "Reminders ($activeReminderCount/$MAX_ACTIVE_REMINDERS)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isRemindersSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isRemindersSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.TasksTabSection(
    tasks: List<TaskEntity>,
    taskSteps: List<TaskStepEntity>,
    categories: List<TaskCategoryEntity>,
    tags: List<TaskTagEntity>,
    selectedCategory: String?,
    selectedTag: String?,
    taskFilter: String,
    onSelectCategory: (String?) -> Unit,
    onSelectTag: (String?) -> Unit,
    onSelectTaskFilter: (String) -> Unit,
    onShowAddCategoryDialog: () -> Unit,
    onShowAddTaskDialog: () -> Unit,
    onQuickAddTask: (String) -> Unit,
    onEditTaskMeta: (TaskEntity) -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onToggleTopThree: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onToggleTaskStep: (String, Boolean) -> Unit,
    onRequestBreakdown: (TaskEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var debouncedSearchQuery by remember { mutableStateOf("") }
    var priorityFilter by remember { mutableStateOf("ALL") }
    var showFilterSheet by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedSearchQuery = ""
        } else {
            kotlinx.coroutines.delay(180L)
            debouncedSearchQuery = searchQuery
        }
    }

    val categoryColorMap = remember(categories) {
        buildCategoryColorMap(categories)
    }
    val initialTasksSnapshot = remember {
        computeTasksSnapshot(
            tasks = tasks,
            taskSteps = taskSteps,
            tags = tags,
            selectedCategory = selectedCategory,
            selectedTag = selectedTag,
            searchQuery = debouncedSearchQuery,
            priorityFilter = priorityFilter
        )
    }
    val tasksSnapshot by produceState(
        initialValue = initialTasksSnapshot,
        tasks,
        taskSteps,
        tags,
        selectedCategory,
        selectedTag,
        debouncedSearchQuery,
        priorityFilter
    ) {
        value = withContext(Dispatchers.Default) {
            computeTasksSnapshot(
                tasks = tasks,
                taskSteps = taskSteps,
                tags = tags,
                selectedCategory = selectedCategory,
                selectedTag = selectedTag,
                searchQuery = debouncedSearchQuery,
                priorityFilter = priorityFilter
            )
        }
    }

    val categoryCounts = tasksSnapshot.categoryCounts
    val allAvailableTags = tasksSnapshot.allAvailableTags
    val categoryAndTagFilteredTasks = tasksSnapshot.categoryAndTagFilteredTasks
    val stepsByTask = tasksSnapshot.stepsByTask

    // Search + Filter Sheet trigger bar
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .weight(1f)
                .testTag("tasks_search_input"),
            placeholder = { Text("Search tasks...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(999.dp)
        )

        val activeFilterCount = (if (selectedCategory != null) 1 else 0) +
            (if (selectedTag != null) 1 else 0) +
            (if (priorityFilter != "ALL") 1 else 0)

        OutlinedButton(
            onClick = { showFilterSheet = true },
            shape = RoundedCornerShape(999.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier.testTag("tasks_open_filter_sheet_button")
        ) {
            Icon(Icons.Rounded.FilterList, contentDescription = "Open task filters", modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (activeFilterCount > 0) "Filters ($activeFilterCount)" else "Filters",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }

    TasksViewModeFilterRow(
        categoryAndTagFilteredTasks = categoryAndTagFilteredTasks,
        taskFilter = taskFilter,
        onSelectTaskFilter = onSelectTaskFilter
    )

    CategoryFilterRow(
        categories = categories,
        selectedCategory = selectedCategory,
        taskCountsByCategory = categoryCounts,
        totalCount = tasks.size,
        onSelectCategory = onSelectCategory,
        onAddCategoryClick = onShowAddCategoryDialog,
        tagPrefix = "tasks_cat"
    )

    if (selectedTag != null) {
        TagFilterRow(
            availableTags = allAvailableTags,
            selectedTag = selectedTag,
            onSelectTag = onSelectTag,
            tagPrefix = "tasks_tag"
        )
    }

    if (taskFilter == "DONE" || taskFilter == "TIMELINE") {
        TasksTimelineLazyList(
            categoryAndTagFilteredTasks = categoryAndTagFilteredTasks,
            categories = categories,
            categoryColorMap = categoryColorMap,
            selectedCategory = selectedCategory,
            taskFilter = taskFilter,
            onSelectCategory = onSelectCategory,
            onSelectTag = onSelectTag,
            onToggleTaskDone = onToggleTaskDone,
            onEditTaskMeta = onEditTaskMeta,
            modifier = Modifier.weight(1f)
        )
    } else {
        TasksStandardLazyList(
            categoryAndTagFilteredTasks = categoryAndTagFilteredTasks,
            stepsByTask = stepsByTask,
            categoryColorMap = categoryColorMap,
            selectedCategory = selectedCategory,
            selectedTag = selectedTag,
            taskFilter = taskFilter,
            onSelectCategory = onSelectCategory,
            onSelectTag = onSelectTag,
            onToggleTaskDone = onToggleTaskDone,
            onToggleTopThree = onToggleTopThree,
            onEditTaskMeta = onEditTaskMeta,
            onDeleteTask = onDeleteTask,
            onToggleTaskStep = onToggleTaskStep,
            onRequestBreakdown = onRequestBreakdown,
            onShowAddTaskDialog = onShowAddTaskDialog,
            onQuickAddTask = onQuickAddTask,
            modifier = Modifier.weight(1f)
        )
    }

    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter Tasks",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = {
                            onSelectCategory(null)
                            onSelectTag(null)
                            priorityFilter = "ALL"
                            onSelectTaskFilter("OPEN")
                        },
                        modifier = Modifier.testTag("tasks_reset_filters_button")
                    ) {
                        Text("Reset All")
                    }
                }

                Text("Priority", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val priorities = listOf("ALL" to "All", "HIGH" to "High", "MEDIUM" to "Medium", "LOW" to "Low")
                    items(priorities, key = { it.first }) { (key, label) ->
                        FilterChip(
                            selected = priorityFilter == key,
                            onClick = { priorityFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("tasks_prio_${key.lowercase()}")
                        )
                    }
                }

                Text("Category", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                CategoryFilterRow(
                    categories = categories,
                    selectedCategory = selectedCategory,
                    taskCountsByCategory = categoryCounts,
                    totalCount = tasks.size,
                    onSelectCategory = onSelectCategory,
                    onAddCategoryClick = onShowAddCategoryDialog,
                    tagPrefix = "sheet_tasks_cat"
                )

                if (allAvailableTags.isNotEmpty()) {
                    Text("Tags", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    TagFilterRow(
                        availableTags = allAvailableTags,
                        selectedTag = selectedTag,
                        onSelectTag = onSelectTag,
                        tagPrefix = "sheet_tasks_tag"
                    )
                }

                Button(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 16.dp)
                        .testTag("tasks_apply_filters_button")
                ) {
                    Text("Show ${categoryAndTagFilteredTasks.size} Tasks")
                }
            }
        }
    }
}

@Composable
private fun TasksViewModeFilterRow(
    categoryAndTagFilteredTasks: List<TaskEntity>,
    taskFilter: String,
    onSelectTaskFilter: (String) -> Unit
) {
    val viewModeRowState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    val scopedActiveCount = remember(categoryAndTagFilteredTasks) {
        categoryAndTagFilteredTasks.count { it.status != "DONE" }
    }
    val scopedDoneCount = remember(categoryAndTagFilteredTasks) {
        categoryAndTagFilteredTasks.count { it.status == "DONE" }
    }
    val viewModes = remember(scopedActiveCount, scopedDoneCount, categoryAndTagFilteredTasks.size) {
        listOf(
            Triple("OPEN", "Active ($scopedActiveCount)", null),
            Triple("DONE", "Completed ($scopedDoneCount)", Icons.Rounded.History),
            Triple("TIMELINE", "Date & Time", Icons.Rounded.Schedule),
            Triple("ALL", "All (${categoryAndTagFilteredTasks.size})", null)
        )
    }

    LazyRow(
        state = viewModeRowState,
        flingBehavior = smoothFling,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(
            items = viewModes,
            key = { it.first },
            contentType = { "view_mode_chip" }
        ) { (key, label, icon) ->
            FilterChip(
                selected = taskFilter == key,
                onClick = { onSelectTaskFilter(key) },
                label = { Text(label, maxLines = 1) },
                leadingIcon = icon?.let {
                    { Icon(it, contentDescription = null, modifier = Modifier.size(16.dp)) }
                },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("task_filter_${key.lowercase()}")
            )
        }
    }
}

@Composable
private fun TasksTimelineLazyList(
    categoryAndTagFilteredTasks: List<TaskEntity>,
    categories: List<TaskCategoryEntity>,
    categoryColorMap: Map<String, Color>,
    selectedCategory: String?,
    taskFilter: String,
    onSelectCategory: (String?) -> Unit,
    onSelectTag: (String?) -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onEditTaskMeta: (TaskEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var dateRangeFilter by remember { mutableStateOf("ALL") } // ALL, TODAY, WEEK, MONTH
    val timelineListState = rememberLazyListState()
    val dateRangeRowState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    val now = remember(categoryAndTagFilteredTasks, dateRangeFilter) { System.currentTimeMillis() }

    val initialTimelineSnapshot = remember {
        computeTasksTimelineSnapshot(
            categoryAndTagFilteredTasks = categoryAndTagFilteredTasks,
            taskFilter = taskFilter,
            dateRangeFilter = dateRangeFilter,
            now = now
        )
    }
    val timelineSnapshot by produceState(
        initialValue = initialTimelineSnapshot,
        categoryAndTagFilteredTasks,
        taskFilter,
        dateRangeFilter,
        now
    ) {
        value = withContext(Dispatchers.Default) {
            computeTasksTimelineSnapshot(
                categoryAndTagFilteredTasks = categoryAndTagFilteredTasks,
                taskFilter = taskFilter,
                dateRangeFilter = dateRangeFilter,
                now = now
            )
        }
    }
    val completedScopedTasks = timelineSnapshot.completedScopedTasks
    val dateGroups = timelineSnapshot.dateGroups
    val dateRangeOptions = remember {
        listOf(
            "ALL" to "All Dates",
            "TODAY" to "Today",
            "WEEK" to "Last 7 Days",
            "MONTH" to "Last 30 Days"
        )
    }

    LazyColumn(
        state = timelineListState,
        flingBehavior = smoothFling,
        modifier = modifier.testTag("tasks_timeline_list"),
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (taskFilter == "DONE") {
            item(key = "done_so_far_summary", contentType = "done_summary_card") {
                DoneSoFarSummaryCard(
                    allCompletedTasks = completedScopedTasks,
                    categories = categories,
                    selectedCategory = selectedCategory,
                    onSelectCategory = onSelectCategory
                )
            }
        }

        item(key = "date_range_filter_row", contentType = "date_range_filter") {
            LazyRow(
                state = dateRangeRowState,
                flingBehavior = smoothFling,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = dateRangeOptions,
                    key = { it.first },
                    contentType = { "date_range_chip" }
                ) { (code, label) ->
                    FilterChip(
                        selected = dateRangeFilter == code,
                        onClick = { dateRangeFilter = code },
                        label = { Text(label) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("date_range_${code.lowercase()}")
                    )
                }
            }
        }

        if (dateGroups.isEmpty()) {
            item(key = "timeline_empty_state", contentType = "empty_state") {
                OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (taskFilter == "DONE") {
                            "No completed tasks match this filter yet. Finish a task to see your date-wise and time-wise progress here."
                        } else {
                            "No tasks recorded for this filter and date range yet. Tap + to create a categorized, tagged task."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            dateGroups.forEach { group ->
                item(
                    key = "date_hdr_${group.dateKey}",
                    contentType = "date_group_header"
                ) {
                    val doneCount = remember(group.items) { group.items.count { it.status == "DONE" } }
                    DateGroupHeaderRow(
                        dateHeader = group.dateHeader,
                        completedCount = doneCount,
                        totalCount = group.items.size
                    )
                }
                itemsIndexed(
                    items = group.items,
                    key = { _, item -> "tl_${group.dateKey}_${item.id}" },
                    contentType = { _, _ -> "timeline_task_row" }
                ) { idx, task ->
                    val catColor = categoryColorMap[task.category.lowercase()] ?: Color(0xFFC9C6C2)
                    TimelineTaskRow(
                        task = task,
                        categoryColor = catColor,
                        isLastInGroup = idx == group.items.lastIndex,
                        onToggleDone = { onToggleTaskDone(task.id) },
                        onEditCategoryTags = { onEditTaskMeta(task) },
                        onTagClick = { clickedTag -> onSelectTag(clickedTag) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TasksStandardLazyList(
    categoryAndTagFilteredTasks: List<TaskEntity>,
    stepsByTask: Map<String, List<TaskStepEntity>>,
    categoryColorMap: Map<String, Color>,
    selectedCategory: String?,
    selectedTag: String?,
    taskFilter: String,
    onSelectCategory: (String?) -> Unit,
    onSelectTag: (String?) -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onToggleTopThree: (String) -> Unit,
    onEditTaskMeta: (TaskEntity) -> Unit,
    onDeleteTask: (String) -> Unit,
    onToggleTaskStep: (String, Boolean) -> Unit,
    onRequestBreakdown: (TaskEntity) -> Unit,
    onShowAddTaskDialog: () -> Unit,
    onQuickAddTask: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tasksListState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    var quickInputText by remember { mutableStateOf("") }

    val filtered = remember(categoryAndTagFilteredTasks, taskFilter) {
        if (taskFilter == "OPEN") {
            categoryAndTagFilteredTasks.filter { it.status != "DONE" }
        } else {
            categoryAndTagFilteredTasks
        }
    }
    val pinnedUpNextTask = remember(filtered) {
        filtered.firstOrNull { it.status != "DONE" && it.topThree }
            ?: filtered.firstOrNull { it.status != "DONE" }
    }

    LazyColumn(
        state = tasksListState,
        flingBehavior = smoothFling,
        modifier = modifier.testTag("tasks_list"),
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Pinned Today · Up Next Hero Card (code_93523e2d.html)
        item(key = "pinned_up_next_hero", contentType = "up_next_hero") {
            PinnedUpNextHeroCard(
                upNextTask = pinnedUpNextTask,
                onCompleteUpNext = {
                    if (pinnedUpNextTask != null) {
                        onToggleTaskDone(pinnedUpNextTask.id)
                    } else {
                        onShowAddTaskDialog()
                    }
                }
            )
        }

        // 2. Priority Action Items Section Header (code_93523e2d.html)
        item(key = "priority_action_items_header", contentType = "section_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Priority Action Items",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = Color(0xFF1D1B1B),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "${filtered.count { it.status != "DONE" }} Remaining",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "tasks_empty_state", contentType = "empty_state") {
                Surface(
                    color = Color(0xFF211F1F),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (selectedCategory != null || selectedTag != null) {
                                "No tasks match the active category/tag filter."
                            } else {
                                "No active tasks! Tap + Create or use MAX Intelligence below to capture tasks."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (selectedCategory != null || selectedTag != null) {
                            TextButton(
                                onClick = {
                                    onSelectCategory(null)
                                    onSelectTag(null)
                                }
                            ) {
                                Text("Clear Filters")
                            }
                        }
                    }
                }
            }
        } else {
            items(
                items = filtered,
                key = { it.id },
                contentType = { "task_item_card" }
            ) { task ->
                val catColor = categoryColorMap[task.category.lowercase()] ?: Color(0xFFC9C6C2)
                TaskItemCard(
                    task = task,
                    categoryColor = catColor,
                    steps = stepsByTask[task.id].orEmpty(),
                    onToggleDone = { onToggleTaskDone(task.id) },
                    onToggleTopThree = { onToggleTopThree(task.id) },
                    onEditCategoryTags = { onEditTaskMeta(task) },
                    onTagClick = { clickedTag -> onSelectTag(clickedTag) },
                    onDelete = { onDeleteTask(task.id) },
                    onToggleStep = onToggleTaskStep,
                    onBreakDown = { onRequestBreakdown(task) }
                )
            }
        }

        // 3. MAX Intelligence Quick Task AI Input Box (code_93523e2d.html)
        item(key = "max_intelligence_quick_input", contentType = "ai_quick_input") {
            MaxIntelligenceQuickTaskCard(
                inputText = quickInputText,
                onInputChange = { quickInputText = it },
                onAddTask = {
                    val trimmed = quickInputText.trim()
                    if (trimmed.isNotEmpty()) {
                        onQuickAddTask(trimmed)
                        quickInputText = ""
                    } else {
                        onShowAddTaskDialog()
                    }
                }
            )
        }
    }
}

@Composable
private fun PinnedUpNextHeroCard(
    upNextTask: TaskEntity?,
    onCompleteUpNext: () -> Unit
) {
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tasks_pinned_up_next_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = "TODAY · UP NEXT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            letterSpacing = 1.4.sp
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    color = Color(0xFF2B2A2A),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = upNextTask?.dueAtUtc?.let { "Due ${formatShortTime(it)}" } ?: "Starts in 45m",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = upNextTask?.title ?: "Design review with Engineering",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = upNextTask?.description?.takeIf { it.isNotBlank() }
                        ?: "Finalize Gemini Live waveform physics and Firebase schema validation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (upNextTask != null) {
                        "${upNextTask.category} · ${upNextTask.priority} Priority"
                    } else {
                        "Executive Sync · High Priority"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onCompleteUpNext,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (upNextTask != null) Icons.Rounded.CheckCircle else Icons.Rounded.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (upNextTask != null) "Complete Task" else "Join meeting",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun MaxIntelligenceQuickTaskCard(
    inputText: String,
    onInputChange: (String) -> Unit,
    onAddTask: () -> Unit
) {
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "MAX INTELLIGENCE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Voice or Text",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.outline
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            "Add a task or ask MAX to break down a project...",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp)
                )
                Button(
                    onClick = onAddTask,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add task", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.RemindersTabSection(
    reminders: List<ReminderEntity>,
    activeReminderCount: Int,
    notificationsEnabled: Boolean,
    exactAlarmsEnabled: Boolean,
    onShowAddReminderDialog: () -> Unit,
    onMarkReminderDone: (String) -> Unit,
    onSnoozeReminder: (String) -> Unit,
    onSkipReminder: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAlarmSettings: () -> Unit
) {
    var reminderFilter by remember { mutableStateOf("ACTIVE") } // ACTIVE, OVERDUE, RECURRING, DONE
    val remindersListState = rememberLazyListState()
    val filterRowState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    val now = remember(reminders, reminderFilter) { System.currentTimeMillis() }

    val completedReminderCount = remember(reminders) {
        reminders.count { it.state == "DONE" || it.state == "SKIPPED" }
    }
    val overdueReminderCount = remember(reminders, now) {
        reminders.count {
            (it.state == "SCHEDULED" || it.state == "SNOOZED" || it.state == "MISSED") && it.triggerAtUtc < now
        }
    }
    val recurringReminderCount = remember(reminders) {
        reminders.count { it.recurrenceFreq != "NONE" && it.state != "DONE" }
    }
    val filteredReminders = remember(reminders, reminderFilter, now) {
        reminders.filter { rem ->
            when (reminderFilter) {
                "ACTIVE" -> rem.state == "SCHEDULED" || rem.state == "SNOOZED" || rem.state == "MISSED"
                "OVERDUE" -> (rem.state == "SCHEDULED" || rem.state == "SNOOZED" || rem.state == "MISSED") && rem.triggerAtUtc < now
                "RECURRING" -> rem.recurrenceFreq != "NONE"
                else -> rem.state == "DONE" || rem.state == "SKIPPED"
            }
        }
    }

    val haptics = rememberVoiceHapticController()
    // MAX Voice Context Hero Card (code_107ad368.html)
    Surface(
        onClick = {
            haptics.onVoiceInputPressed()
            onShowAddReminderDialog()
        },
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF2B2A2A),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "MAX VOICE CONTEXT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "\"Remind me to prep board slides at 5 PM\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (!notificationsEnabled || !exactAlarmsEnabled) {
        ReminderHealthCard(
            notificationsEnabled = notificationsEnabled,
            exactAlarmsEnabled = exactAlarmsEnabled,
            onRequestNotificationPermission = onRequestNotificationPermission,
            onOpenAlarmSettings = onOpenAlarmSettings
        )
    }

    LazyRow(
        state = filterRowState,
        flingBehavior = smoothFling,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "rem_filter_active") {
            FilterChip(
                selected = reminderFilter == "ACTIVE",
                onClick = { reminderFilter = "ACTIVE" },
                label = { Text("Upcoming ($activeReminderCount)") },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("reminder_filter_active")
            )
        }
        item(key = "rem_filter_overdue") {
            FilterChip(
                selected = reminderFilter == "OVERDUE",
                onClick = { reminderFilter = "OVERDUE" },
                label = { Text("Overdue ($overdueReminderCount)") },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("reminder_filter_overdue")
            )
        }
        item(key = "rem_filter_recurring") {
            FilterChip(
                selected = reminderFilter == "RECURRING",
                onClick = { reminderFilter = "RECURRING" },
                label = { Text("Recurring ($recurringReminderCount)") },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("reminder_filter_recurring")
            )
        }
        item(key = "rem_filter_done") {
            FilterChip(
                selected = reminderFilter == "DONE",
                onClick = { reminderFilter = "DONE" },
                label = { Text("Completed ($completedReminderCount)") },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("reminder_filter_done")
            )
        }
    }

    LazyColumn(
        state = remindersListState,
        flingBehavior = smoothFling,
        modifier = Modifier
            .weight(1f)
            .testTag("reminders_list"),
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "active_reminders_header", contentType = "section_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (reminderFilter == "DONE") "Completed Reminders" else "Active Reminders",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = Color(0xFF1D1B1B),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "${filteredReminders.size} Active",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (filteredReminders.isEmpty()) {
            item(key = "reminders_empty_state", contentType = "empty_state") {
                Surface(
                    color = Color(0xFF211F1F),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (reminderFilter == "DONE") {
                            "No completed reminders yet. Finished reminders move here automatically with a COMPLETE flag."
                        } else {
                            "No active reminders scheduled. Tap + Create to schedule one with optional recurrence."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(
                items = filteredReminders,
                key = { it.id },
                contentType = { "reminder_management_card" }
            ) { rem ->
                ReminderManagementCard(
                    reminder = rem,
                    nowUtc = now,
                    onDone = { onMarkReminderDone(rem.id) },
                    onSnooze = { onSnoozeReminder(rem.id) },
                    onSkip = { onSkipReminder(rem.id) },
                    onDelete = { onDeleteReminder(rem.id) }
                )
            }
        }
    }
}

@Composable
private fun ReminderHealthCard(
    notificationsEnabled: Boolean,
    exactAlarmsEnabled: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenAlarmSettings: () -> Unit
) {
    val statusText = remember(notificationsEnabled, exactAlarmsEnabled) {
        buildString {
            append(if (notificationsEnabled) "Notifications: Enabled" else "Notifications: Disabled")
            append(" • ")
            append(if (exactAlarmsEnabled) "Exact alarms: Active" else "Exact alarms: Inexact fallback")
        }
    }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (notificationsEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Reminder Health", style = MaterialTheme.typography.titleSmall)
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!notificationsEnabled || !exactAlarmsEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!notificationsEnabled) {
                        TextButton(onClick = onRequestNotificationPermission) {
                            Text("Enable Notifications")
                        }
                    }
                    if (!exactAlarmsEnabled) {
                        TextButton(onClick = onOpenAlarmSettings) {
                            Text("Allow Exact Alarms")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskBreakdownDialogHost(
    breakdownDialog: BreakdownDialogState,
    onUpdateBreakdownStep: (Int, String) -> Unit,
    onRemoveBreakdownStep: (Int) -> Unit,
    onSaveBreakdown: () -> Unit,
    onDismissBreakdown: () -> Unit
) {
    when (breakdownDialog) {
        BreakdownDialogState.Hidden -> Unit
        is BreakdownDialogState.Loading -> {
            AlertDialog(
                onDismissRequest = onDismissBreakdown,
                title = { Text("Breaking down task...") },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                        Text("Asking Gemini for actionable steps for \"${breakdownDialog.task.title}\"")
                    }
                },
                confirmButton = {}
            )
        }
        is BreakdownDialogState.Error -> {
            AlertDialog(
                onDismissRequest = onDismissBreakdown,
                title = { Text("Breakdown Unavailable") },
                text = { Text(breakdownDialog.message) },
                confirmButton = {
                    TextButton(onClick = onDismissBreakdown) { Text("OK") }
                }
            )
        }
        is BreakdownDialogState.Preview -> {
            AlertDialog(
                onDismissRequest = onDismissBreakdown,
                title = { Text("Approve Subtasks") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = breakdownDialog.rationale,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        breakdownDialog.editableSteps.forEachIndexed { idx, stepText ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = stepText,
                                    onValueChange = { onUpdateBreakdownStep(idx, it) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onRemoveBreakdownStep(idx) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove step")
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = onSaveBreakdown,
                        modifier = Modifier.testTag("breakdown_save_button")
                    ) {
                        Text("Save Subtasks")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissBreakdown) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun TaskItemCard(
    task: TaskEntity,
    categoryColor: Color,
    steps: List<TaskStepEntity>,
    onToggleDone: () -> Unit,
    onToggleTopThree: () -> Unit,
    onEditCategoryTags: () -> Unit,
    onTagClick: (String) -> Unit,
    onDelete: () -> Unit,
    onToggleStep: (String, Boolean) -> Unit,
    onBreakDown: () -> Unit
) {
    val timeLabel = remember(task.status, task.completedAtUtc, task.updatedAtUtc, task.dueAtUtc, task.createdAtUtc) {
        if (task.status == "DONE") {
            "Done ${formatShortTime(task.completedAtUtc ?: task.updatedAtUtc)}"
        } else {
            task.dueAtUtc?.let { formatShortTime(it) } ?: formatShortTime(task.createdAtUtc)
        }
    }
    val parsedTags = remember(task.tagsCsv) { task.parsedTags() }
    val doneStepCount = remember(steps) { steps.count { it.done } }
    val stepProgress = remember(steps, doneStepCount, task.status) {
        when {
            task.status == "DONE" -> 1f
            steps.isNotEmpty() -> (doneStepCount.toFloat() / steps.size.toFloat()).coerceIn(0.05f, 1f)
            else -> 0.35f
        }
    }
    val isUrgent = task.priority.equals("URGENT", ignoreCase = true) || task.priority.equals("HIGH", ignoreCase = true)

    Surface(
        color = Color(0xFF211F1F),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            if (isUrgent && task.status != "DONE") {
                MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                IconButton(
                    onClick = onToggleDone,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("task_done_${task.id}")
                ) {
                    Icon(
                        imageVector = if (task.status == "DONE") Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = "Toggle task completion",
                        tint = if (task.status == "DONE") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textDecoration = if (task.status == "DONE") TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f)
                        )
                        if (task.status == "DONE") {
                            Surface(
                                color = Color(0xFF2B2A2A),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "COMPLETED",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = "${task.priority} priority",
                                tint = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (task.description.isNotBlank()) {
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Metadata Pills & Subtask Progress Bar matching code_93523e2d.html
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = timeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            CategoryBadgePill(category = task.category, color = categoryColor)
                            if (steps.isNotEmpty()) {
                                Text(
                                    text = "$doneStepCount/${steps.size} subtasks",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { stepProgress },
                            modifier = Modifier
                                .width(56.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            trackColor = Color(0xFF363434)
                        )
                    }
                }
            }

            if (parsedTags.isNotEmpty()) {
                TaskTagsStrip(
                    tags = parsedTags,
                    onTagClick = onTagClick,
                    modifier = Modifier.padding(start = 36.dp)
                )
            }

            if (steps.isNotEmpty()) {
                Column(modifier = Modifier.padding(start = 32.dp)) {
                    steps.forEach { step ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = step.done,
                                onCheckedChange = { onToggleStep(step.id, it) }
                            )
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.bodySmall,
                                textDecoration = if (step.done) TextDecoration.LineThrough else TextDecoration.None
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 34.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (task.status != "DONE") {
                    AssistChip(
                        onClick = onBreakDown,
                        label = { Text("AI Break Down", style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("task_breakdown_${task.id}")
                    )
                } else {
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEditCategoryTags,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("task_edit_meta_${task.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Label,
                            contentDescription = "Edit category and tags",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleTopThree,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("task_star_${task.id}")
                    ) {
                        Icon(
                            imageVector = if (task.topThree) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "Pin to Daily Top Three",
                            tint = if (task.topThree) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("task_delete_${task.id}")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete task",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderManagementCard(
    reminder: ReminderEntity,
    nowUtc: Long,
    onDone: () -> Unit,
    onSnooze: () -> Unit,
    onSkip: () -> Unit,
    onDelete: () -> Unit
) {
    val isDone = reminder.state == "DONE"
    val isOverdue = !isDone && reminder.triggerAtUtc < nowUtc
    val isUrgent = reminder.priority.equals("URGENT", ignoreCase = true)

    val badgeLabel = when {
        isDone -> "COMPLETE"
        isOverdue -> "OVERDUE"
        isUrgent -> "URGENT"
        else -> "ROUTINE"
    }
    val recurrenceLabel = remember(reminder.recurrenceFreq) {
        when (reminder.recurrenceFreq) {
            "DAILY" -> "Repeats Daily"
            "WEEKLY" -> "Repeats Weekly"
            else -> "One-time Reminder"
        }
    }

    // Rich Obsidian Reminder Card matching code_107ad368.html
    Surface(
        color = Color(0xFF211F1F),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            when {
                isOverdue -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                isUrgent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = { if (!isDone) onDone() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = "Mark reminder done",
                            tint = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column {
                        Text(
                            text = reminder.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = formatShortTime(reminder.triggerAtUtc),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = if (isOverdue) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                        } else {
                            Color(0xFF2B2A2A)
                        },
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                letterSpacing = 0.8.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("rem_delete_${reminder.id}")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete reminder",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = recurrenceLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!isDone) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            onClick = onSnooze,
                            color = Color(0xFF2B2A2A),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Snooze,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Snooze",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            onClick = onDone,
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddTaskDialog(
    categories: List<TaskCategoryEntity>,
    existingTags: List<TaskTagEntity>,
    initialCategory: String = "Personal",
    onDismiss: () -> Unit,
    onSave: (title: String, desc: String, priority: String, category: String, topThree: Boolean, followUp: String?, dueAtUtc: Long?, tags: List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("NORMAL") }
    var category by remember { mutableStateOf(initialCategory) }
    var tagsInput by remember { mutableStateOf("") }
    var followUp by remember { mutableStateOf("") }
    var topThree by remember { mutableStateOf(false) }
    var dueOffsetMinutes by remember { mutableStateOf<Int?>(null) }

    val availableCategories = remember(categories) {
        if (categories.isEmpty()) DefaultTaskCategories.presets else categories
    }
    val categoryRowState = rememberLazyListState()
    val tagsRowState = rememberLazyListState()
    val timerRowState = rememberLazyListState()
    val priorityRowState = rememberLazyListState()

    val timerOptions = remember {
        listOf(
            null to "No timer",
            1 to "1m",
            5 to "5m",
            15 to "15m",
            60 to "1h",
            180 to "3h"
        )
    }
    val priorityOptions = remember { listOf("LOW", "NORMAL", "HIGH", "URGENT") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_task_title")
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Details (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(
                    state = categoryRowState,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = availableCategories,
                        key = { it.id },
                        contentType = { "dialog_category_chip" }
                    ) { cat ->
                        val selected = category.equals(cat.name, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { category = cat.name },
                            label = { Text(cat.name) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(cat.colorHex))
                                )
                            },
                            modifier = Modifier.testTag("dialog_task_cat_${cat.name.lowercase()}")
                        )
                    }
                }
                OutlinedTextField(
                    value = tagsInput,
                    onValueChange = { tagsInput = it },
                    label = { Text("Tags (comma separated)") },
                    placeholder = { Text("urgent, deep-work, call") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_task_tags")
                )
                if (existingTags.isNotEmpty()) {
                    val currentList = remember(tagsInput) {
                        tagsInput.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }
                    }
                    val visibleTags = remember(existingTags) { existingTags.take(10) }
                    LazyRow(
                        state = tagsRowState,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = visibleTags,
                            key = { it.id },
                            contentType = { "dialog_tag_chip" }
                        ) { tagEntity ->
                            val active = currentList.any { it.equals(tagEntity.name, ignoreCase = true) }
                            FilterChip(
                                selected = active,
                                onClick = {
                                    val next = if (active) {
                                        currentList.filterNot { it.equals(tagEntity.name, ignoreCase = true) }
                                    } else {
                                        currentList + tagEntity.name
                                    }
                                    tagsInput = next.joinToString(", ")
                                },
                                label = { Text("#${tagEntity.name}") }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = followUp,
                    onValueChange = { followUp = it },
                    label = { Text("Follow-up person (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Auto-Remind & Finish Timer", style = MaterialTheme.typography.labelMedium)
                LazyRow(
                    state = timerRowState,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = timerOptions,
                        key = { it.first ?: -1 },
                        contentType = { "dialog_timer_chip" }
                    ) { (mins, label) ->
                        FilterChip(
                            selected = dueOffsetMinutes == mins,
                            onClick = { dueOffsetMinutes = mins },
                            label = { Text(label) }
                        )
                    }
                }
                LazyRow(
                    state = priorityRowState,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = priorityOptions,
                        key = { it },
                        contentType = { "dialog_priority_chip" }
                    ) { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = topThree, onCheckedChange = { topThree = it })
                    Text("Pin to Daily Top Three", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dueAt = dueOffsetMinutes?.let { System.currentTimeMillis() + it * 60_000L }
                    val parsedTags = tagsInput.split(",")
                        .map { it.trim().removePrefix("#") }
                        .filter { it.isNotBlank() }
                    onSave(title, desc, priority, category, topThree, followUp.takeIf { it.isNotBlank() }, dueAt, parsedTags)
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("dialog_task_save")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddReminderDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, triggerAtUtc: Long, recurrenceFreq: String, recurrenceInterval: Int, priority: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var offsetMinutes by remember { mutableIntStateOf(15) }
    var recurrenceFreq by remember { mutableStateOf("NONE") }
    var priority by remember { mutableStateOf("NORMAL") }

    val whenRowState = rememberLazyListState()
    val whenOptions = remember {
        listOf(
            1 to "1m",
            5 to "5m",
            15 to "15m",
            60 to "1h",
            180 to "3h",
            1440 to "Tomorrow"
        )
    }
    val repeatOptions = remember {
        listOf("NONE" to "Once", "DAILY" to "Daily", "WEEKLY" to "Weekly")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What should MAX remind you?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_reminder_title")
                )
                Text("When", style = MaterialTheme.typography.labelMedium)
                LazyRow(
                    state = whenRowState,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = whenOptions,
                        key = { it.first },
                        contentType = { "rem_when_chip" }
                    ) { (mins, label) ->
                        FilterChip(
                            selected = offsetMinutes == mins,
                            onClick = { offsetMinutes = mins },
                            label = { Text(label) }
                        )
                    }
                }
                Text("Repeat", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeatOptions.forEach { (code, label) ->
                        FilterChip(
                            selected = recurrenceFreq == code,
                            onClick = { recurrenceFreq = code },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trigger = System.currentTimeMillis() + offsetMinutes * 60_000L
                    onSave(title, trigger, recurrenceFreq, if (recurrenceFreq == "NONE") 0 else 1, priority)
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("dialog_reminder_save")
            ) { Text("Schedule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
