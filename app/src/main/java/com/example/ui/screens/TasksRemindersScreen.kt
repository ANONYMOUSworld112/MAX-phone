package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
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
import com.example.ui.components.DateGroupHeaderRow
import com.example.ui.components.DoneSoFarSummaryCard
import com.example.ui.components.EditTaskCategoryTagsDialog
import com.example.ui.components.TagFilterRow
import com.example.ui.components.TaskTagsStrip
import com.example.ui.components.TimelineTaskRow
import com.example.ui.components.groupTasksDateAndTimeWise
import com.example.ui.components.resolveCategoryColor
import com.example.ui.components.timelineTimestampUtc

@Composable
fun TasksRemindersScreen(
    tasks: List<TaskEntity>,
    taskSteps: List<TaskStepEntity>,
    categories: List<TaskCategoryEntity> = emptyList(),
    tags: List<TaskTagEntity> = emptyList(),
    selectedCategory: String? = null,
    selectedTag: String? = null,
    taskFilter: String = "OPEN",
    reminders: List<ReminderEntity>,
    breakdownDialog: BreakdownDialogState,
    notificationsEnabled: Boolean,
    exactAlarmsEnabled: Boolean,
    onSelectCategory: (String?) -> Unit = {},
    onSelectTag: (String?) -> Unit = {},
    onSelectTaskFilter: (String) -> Unit = {},
    onAddCategory: (name: String, colorHex: Long) -> Unit = { _, _ -> },
    onUpdateTaskCategoryAndTags: (taskId: String, category: String, tags: List<String>) -> Unit = { _, _, _ -> },
    onAddTask: (title: String, desc: String, priority: String, category: String, topThree: Boolean, followUp: String?, dueAtUtc: Long?, tags: List<String>) -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onToggleTopThree: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onToggleTaskStep: (String, Boolean) -> Unit,
    onRequestBreakdown: (TaskEntity) -> Unit,
    onUpdateBreakdownStep: (Int, String) -> Unit,
    onRemoveBreakdownStep: (Int) -> Unit,
    onSaveBreakdown: () -> Unit,
    onDismissBreakdown: () -> Unit,
    onAddReminder: (title: String, triggerAtUtc: Long, recurrenceFreq: String, recurrenceInterval: Int, priority: String) -> Unit,
    onMarkReminderDone: (String) -> Unit,
    onSnoozeReminder: (String) -> Unit,
    onSkipReminder: (String) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAlarmSettings: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Tasks, 1 = Reminders
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showAddReminderDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var editingMetaTask by remember { mutableStateOf<TaskEntity?>(null) }
    var dateRangeFilter by remember { mutableStateOf("ALL") } // ALL, TODAY, WEEK, MONTH
    var reminderFilter by remember { mutableStateOf("ACTIVE") } // ACTIVE, DONE

    val viewModeRowState = rememberLazyListState()
    val dateRangeRowState = rememberLazyListState()
    val timelineListState = rememberLazyListState()
    val tasksListState = rememberLazyListState()
    val remindersListState = rememberLazyListState()

    val activeTaskCount = remember(tasks) { tasks.count { it.status != "DONE" } }
    val activeReminderCount = remember(reminders) {
        reminders.count { it.state == "SCHEDULED" || it.state == "SNOOZED" || it.state == "MISSED" }
    }
    val completedReminderCount = remember(reminders) {
        reminders.count { it.state == "DONE" || it.state == "SKIPPED" }
    }

    val categoryCounts = remember(tasks) {
        tasks.groupingBy { it.category }.eachCount()
    }

    val allAvailableTags = remember(tasks, tags) {
        val fromTasks = tasks.flatMap { it.parsedTags() }
        val fromDb = tags.map { it.name }
        (fromTasks + fromDb)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }

    val categoryAndTagFilteredTasks = remember(tasks, selectedCategory, selectedTag) {
        tasks.filter { task ->
            val catOk = selectedCategory == null || task.category.equals(selectedCategory, ignoreCase = true)
            val tagOk = selectedTag == null || task.parsedTags().any { it.equals(selectedTag, ignoreCase = true) }
            catOk && tagOk
        }
    }

    val now = remember(tasks, dateRangeFilter) { System.currentTimeMillis() }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("tab_tasks")
                ) {
                    Text("Tasks ($activeTaskCount/$MAX_ACTIVE_TASKS)")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("tab_reminders")
                ) {
                    Text("Reminders ($activeReminderCount/$MAX_ACTIVE_REMINDERS)")
                }
            }

            if (selectedTab == 0) {
                val scopedActiveCount = remember(categoryAndTagFilteredTasks) {
                    categoryAndTagFilteredTasks.count { it.status != "DONE" }
                }
                val scopedDoneCount = remember(categoryAndTagFilteredTasks) {
                    categoryAndTagFilteredTasks.count { it.status == "DONE" }
                }
                val viewModes = remember(scopedActiveCount, scopedDoneCount, categoryAndTagFilteredTasks.size) {
                    listOf(
                        Triple("OPEN", "Active ($scopedActiveCount)", null),
                        Triple("DONE", "Done History ($scopedDoneCount)", Icons.Rounded.History),
                        Triple("TIMELINE", "Date & Time", Icons.Rounded.Schedule),
                        Triple("ALL", "All (${categoryAndTagFilteredTasks.size})", null)
                    )
                }

                // View Mode Chips: Active | Done History | Timeline | All
                LazyRow(
                    state = viewModeRowState,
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
                            modifier = Modifier.testTag("task_filter_${key.lowercase()}")
                        )
                    }
                }

                // Category Filter Bar + Add Custom Category
                CategoryFilterRow(
                    categories = categories,
                    selectedCategory = selectedCategory,
                    taskCountsByCategory = categoryCounts,
                    totalCount = tasks.size,
                    onSelectCategory = onSelectCategory,
                    onAddCategoryClick = { showAddCategoryDialog = true },
                    tagPrefix = "tasks_cat"
                )

                // Tag Filter Bar (shown when tags exist)
                TagFilterRow(
                    availableTags = allAvailableTags,
                    selectedTag = selectedTag,
                    onSelectTag = onSelectTag,
                    tagPrefix = "tasks_tag"
                )

                val stepsByTask = remember(taskSteps) { taskSteps.groupBy { it.taskId } }

                if (taskFilter == "DONE" || taskFilter == "TIMELINE") {
                    // Date-Wise & Time-Wise View ("what had done so far" + full schedule timeline)
                    val completedScopedTasks = remember(categoryAndTagFilteredTasks) {
                        categoryAndTagFilteredTasks.filter { it.status == "DONE" }
                    }
                    val dateGroups = remember(categoryAndTagFilteredTasks, completedScopedTasks, taskFilter, dateRangeFilter, now) {
                        val baseList = if (taskFilter == "DONE") completedScopedTasks else categoryAndTagFilteredTasks
                        val dateScopedList = when (dateRangeFilter) {
                            "TODAY" -> baseList.filter { isSameLocalDay(it.timelineTimestampUtc(), now) }
                            "WEEK" -> baseList.filter { it.timelineTimestampUtc() >= now - 7L * 24L * 60L * 60L * 1000L }
                            "MONTH" -> baseList.filter { it.timelineTimestampUtc() >= now - 30L * 24L * 60L * 60L * 1000L }
                            else -> baseList
                        }
                        groupTasksDateAndTimeWise(dateScopedList, now)
                    }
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
                        modifier = Modifier.weight(1f),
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

                        // Date Range Quick Filter
                        item(key = "date_range_filter_row", contentType = "date_range_filter") {
                            LazyRow(
                                state = dateRangeRowState,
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
                                    DateGroupHeaderRow(
                                        dateHeader = group.dateHeader,
                                        completedCount = group.items.count { it.status == "DONE" },
                                        totalCount = group.items.size
                                    )
                                }
                                itemsIndexed(
                                    items = group.items,
                                    key = { _, item -> "tl_${group.dateKey}_${item.id}" },
                                    contentType = { _, _ -> "timeline_task_row" }
                                ) { idx, task ->
                                    TimelineTaskRow(
                                        task = task,
                                        categoryColor = resolveCategoryColor(task.category, categories),
                                        isLastInGroup = idx == group.items.lastIndex,
                                        onToggleDone = { onToggleTaskDone(task.id) },
                                        onEditCategoryTags = { editingMetaTask = task },
                                        onTagClick = { clickedTag -> onSelectTag(clickedTag) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val filtered = remember(categoryAndTagFilteredTasks, taskFilter) {
                        categoryAndTagFilteredTasks.filter {
                            when (taskFilter) {
                                "OPEN" -> it.status != "DONE"
                                else -> true
                            }
                        }
                    }

                    LazyColumn(
                        state = tasksListState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filtered.isEmpty()) {
                            item(key = "tasks_empty_state", contentType = "empty_state") {
                                OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (selectedCategory != null || selectedTag != null) {
                                                "No tasks match the active category/tag filter."
                                            } else {
                                                "No active tasks! Tap + to create one with a category & tags, or capture by voice on Live."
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
                                TaskItemCard(
                                    task = task,
                                    categoryColor = resolveCategoryColor(task.category, categories),
                                    steps = stepsByTask[task.id].orEmpty(),
                                    onToggleDone = { onToggleTaskDone(task.id) },
                                    onToggleTopThree = { onToggleTopThree(task.id) },
                                    onEditCategoryTags = { editingMetaTask = task },
                                    onTagClick = { clickedTag -> onSelectTag(clickedTag) },
                                    onDelete = { onDeleteTask(task.id) },
                                    onToggleStep = onToggleTaskStep,
                                    onBreakDown = { onRequestBreakdown(task) }
                                )
                            }
                        }
                    }
                }
            } else {
                // Reminder Health Banner
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (notificationsEnabled && exactAlarmsEnabled) {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        }
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            text = buildString {
                                append(if (notificationsEnabled) "Notifications: Enabled" else "Notifications: Disabled")
                                append(" • ")
                                append(if (exactAlarmsEnabled) "Exact alarms: Active" else "Exact alarms: Inexact fallback")
                                append(". Note: OEM battery savers can delay background alerts.")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "ACTIVE" to "Active ($activeReminderCount)",
                        "DONE" to "Completed ($completedReminderCount)"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = reminderFilter == key,
                            onClick = { reminderFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("reminder_filter_${key.lowercase()}")
                        )
                    }
                }

                val filteredReminders = remember(reminders, reminderFilter) {
                    reminders.filter { rem ->
                        if (reminderFilter == "ACTIVE") {
                            rem.state == "SCHEDULED" || rem.state == "SNOOZED" || rem.state == "MISSED"
                        } else {
                            rem.state == "DONE" || rem.state == "SKIPPED"
                        }
                    }
                }

                LazyColumn(
                    state = remindersListState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredReminders.isEmpty()) {
                        item(key = "reminders_empty_state", contentType = "empty_state") {
                            OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = if (reminderFilter == "DONE") {
                                        "No completed reminders yet. Finished reminders move here automatically with a COMPLETED flag."
                                    } else {
                                        "No active reminders scheduled. Tap + to schedule one with optional recurrence."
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
                                onDone = { onMarkReminderDone(rem.id) },
                                onSnooze = { onSnoozeReminder(rem.id) },
                                onSkip = { onSkipReminder(rem.id) },
                                onDelete = { onDeleteReminder(rem.id) }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                if (selectedTab == 0) showAddTaskDialog = true else showAddReminderDialog = true
            },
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
            categories = categories,
            existingTags = tags,
            initialCategory = selectedCategory ?: "Personal",
            onDismiss = { showAddTaskDialog = false },
            onSave = { title, desc, prio, cat, top3, followUp, dueAt, taskTags ->
                onAddTask(title, desc, prio, cat, top3, followUp, dueAt, taskTags)
                showAddTaskDialog = false
            }
        )
    }

    if (showAddCategoryDialog) {
        AddCategoryDialog(
            onDismiss = { showAddCategoryDialog = false },
            onSave = { name, colorHex ->
                onAddCategory(name, colorHex)
                showAddCategoryDialog = false
            }
        )
    }

    val editingTask = editingMetaTask
    if (editingTask != null) {
        EditTaskCategoryTagsDialog(
            task = editingTask,
            categories = categories,
            existingTags = tags,
            onDismiss = { editingMetaTask = null },
            onSave = { newCategory, newTags ->
                onUpdateTaskCategoryAndTags(editingTask.id, newCategory, newTags)
                editingMetaTask = null
            }
        )
    }

    if (showAddReminderDialog) {
        AddReminderDialog(
            onDismiss = { showAddReminderDialog = false },
            onSave = { title, triggerAt, freq, interval, prio ->
                onAddReminder(title, triggerAt, freq, interval, prio)
                showAddReminderDialog = false
            }
        )
    }

    // AI Task Breakdown Dialog
    when (breakdownDialog) {
        BreakdownDialogState.Hidden -> Unit
        is BreakdownDialogState.Loading -> {
            AlertDialog(
                onDismissRequest = onDismissBreakdown,
                title = { Text("Breaking down task...") },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleDone, modifier = Modifier.testTag("task_done_${task.id}")) {
                    Icon(
                        imageVector = if (task.status == "DONE") Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = "Toggle task completion",
                        tint = if (task.status == "DONE") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = if (task.status == "DONE") TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (task.status == "DONE") {
                            Surface(
                                color = Color(0xFF10B981),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "COMPLETED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CategoryBadgePill(category = task.category, color = categoryColor)
                        val meta = buildList {
                            add(task.priority)
                            if (task.status == "DONE") {
                                add("Done ${formatShortTime(task.completedAtUtc ?: task.updatedAtUtc)}")
                            } else {
                                task.dueAtUtc?.let { add("Due ${formatShortTime(it)}") }
                                    ?: add(formatShortTime(task.createdAtUtc))
                            }
                            task.followUpTarget?.let { add("Follow-up: $it") }
                        }.joinToString(" • ")
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onEditCategoryTags,
                    modifier = Modifier.testTag("task_edit_meta_${task.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Label,
                        contentDescription = "Edit category and tags",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onToggleTopThree, modifier = Modifier.testTag("task_star_${task.id}")) {
                    Icon(
                        imageVector = if (task.topThree) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Pin to Daily Top Three",
                        tint = if (task.topThree) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("task_delete_${task.id}")) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task")
                }
            }

            val parsedTags = task.parsedTags()
            if (parsedTags.isNotEmpty()) {
                TaskTagsStrip(
                    tags = parsedTags,
                    onTagClick = onTagClick,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }

            if (task.description.isNotBlank()) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }

            if (steps.isNotEmpty()) {
                Column(modifier = Modifier.padding(start = 12.dp)) {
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

            if (task.status != "DONE") {
                Row(modifier = Modifier.padding(start = 8.dp)) {
                    AssistChip(
                        onClick = onBreakDown,
                        label = { Text("AI Break Down") },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("task_breakdown_${task.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun ReminderManagementCard(
    reminder: ReminderEntity,
    onDone: () -> Unit,
    onSnooze: () -> Unit,
    onSkip: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = reminder.title,
                            style = MaterialTheme.typography.titleSmall,
                            textDecoration = if (reminder.state == "DONE") TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (reminder.state == "DONE") {
                            Surface(
                                color = Color(0xFF10B981),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "COMPLETED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    val rec = if (reminder.recurrenceFreq != "NONE") " • ${reminder.recurrenceFreq}" else ""
                    Text(
                        text = "${formatShortTime(reminder.triggerAtUtc)} • ${reminder.state}$rec",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("rem_delete_${reminder.id}")) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete reminder")
                }
            }
            if (reminder.state == "SCHEDULED" || reminder.state == "SNOOZED" || reminder.state == "MISSED") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = onDone, label = { Text("Done") })
                    AssistChip(
                        onClick = onSnooze,
                        label = { Text("Snooze 15m") },
                        leadingIcon = { Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    TextButton(onClick = onSkip) { Text("Skip") }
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

    val availableCategories = if (categories.isEmpty()) DefaultTaskCategories.presets else categories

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
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableCategories.forEach { cat ->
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
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val currentList = tagsInput.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }
                        existingTags.take(10).forEach { tagEntity ->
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
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        null to "No timer",
                        1 to "1m",
                        5 to "5m",
                        15 to "15m",
                        60 to "1h",
                        180 to "3h"
                    ).forEach { (mins, label) ->
                        FilterChip(
                            selected = dueOffsetMinutes == mins,
                            onClick = { dueOffsetMinutes = mins },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("LOW", "NORMAL", "HIGH", "URGENT").forEach { p ->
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
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        1 to "1m",
                        5 to "5m",
                        15 to "15m",
                        60 to "1h",
                        180 to "3h",
                        1440 to "Tomorrow"
                    ).forEach { (mins, label) ->
                        FilterChip(
                            selected = offsetMinutes == mins,
                            onClick = { offsetMinutes = mins },
                            label = { Text(label) }
                        )
                    }
                }
                Text("Repeat", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("NONE" to "Once", "DAILY" to "Daily", "WEEKLY" to "Weekly").forEach { (code, label) ->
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
