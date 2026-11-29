package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.local.ExpenseEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.TaskCategoryEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserPreferences
import com.example.data.local.formatDigestTimeLabel
import com.example.data.local.parsedTags
import com.example.data.repository.formatShortTime
import com.example.data.repository.formatTimeOnly
import com.example.data.repository.isSameLocalDay
import com.example.platform.ReminderScheduler
import com.example.ui.ActivityMonitorState
import com.example.ui.components.CategoryBadgePill
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.TaskTagsStrip
import com.example.ui.components.TimelineTaskRow
import com.example.ui.components.buildCategoryColorMap
import com.example.ui.components.timelineTimestampUtc

@Composable
fun TodayScreen(
    tasks: List<TaskEntity>,
    categories: List<TaskCategoryEntity> = emptyList(),
    selectedCategory: String? = null,
    reminders: List<ReminderEntity>,
    expenses: List<ExpenseEntity> = emptyList(),
    preferences: UserPreferences = UserPreferences(),
    activityMonitor: ActivityMonitorState = ActivityMonitorState(),
    onSelectCategory: (String?) -> Unit = {},
    onToggleTaskDone: (String) -> Unit,
    onMarkReminderDone: (String) -> Unit,
    onSnoozeReminder: (String) -> Unit,
    onSkipReminder: (String) -> Unit,
    onSetDailyDigestEnabled: (Boolean) -> Unit = {},
    onSetDailyDigestTime: (Int, Int) -> Unit = { _, _ -> },
    onSendDailyDigestNow: () -> Unit = {},
    onNavigateToCommand: () -> Unit,
    onNavigateToTasks: () -> Unit,
    onNavigateToHistory: () -> Unit = onNavigateToTasks
) {
    val now = remember(tasks, reminders, expenses) { System.currentTimeMillis() }
    val listState = rememberLazyListState()
    var showDigestTimePicker by remember { mutableStateOf(false) }

    val dailyDigestSummary = remember(tasks, expenses, now) {
        ReminderScheduler.compileDailyDigest(tasks = tasks, expenses = expenses, nowUtc = now)
    }

    val categoryCounts = remember(tasks) {
        tasks.groupingBy { it.category }.eachCount()
    }
    val categoryColorMap = remember(categories) {
        buildCategoryColorMap(categories)
    }
    val scopedTasks = remember(tasks, selectedCategory) {
        if (selectedCategory == null) tasks
        else tasks.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    val openTasks = remember(scopedTasks) {
        scopedTasks.filter { it.status != "DONE" && it.status != "ARCHIVED" }
    }
    val doneTasks = remember(scopedTasks) {
        scopedTasks.filter { it.status == "DONE" }
    }
    val doneTodayTasks = remember(doneTasks, now) {
        doneTasks
            .filter { isSameLocalDay(it.timelineTimestampUtc(), now) }
            .sortedByDescending { it.timelineTimestampUtc() }
    }
    val displayedDoneToday = remember(doneTodayTasks) { doneTodayTasks.take(10) }
    val topThree = remember(openTasks) { openTasks.filter { it.topThree }.take(3) }
    val followUps = remember(openTasks) { openTasks.filter { !it.followUpTarget.isNullOrBlank() } }
    val otherOpen = remember(openTasks, topThree, followUps) {
        openTasks.filterNot { t -> topThree.any { it.id == t.id } || followUps.any { it.id == t.id } }
    }
    val displayedOtherOpen = remember(otherOpen) { otherOpen.take(8) }
    val activeReminders = remember(reminders) {
        reminders.filter { it.state == "SCHEDULED" || it.state == "SNOOZED" || it.state == "MISSED" }
    }
    val displayedReminders = remember(activeReminders) { activeReminders.take(6) }
    val totalCommitments = (scopedTasks.size + reminders.size).coerceAtLeast(0)
    val completedCommitments = remember(doneTasks.size, reminders) {
        doneTasks.size + reminders.count { it.state == "DONE" }
    }
    val completionRatio = if (totalCommitments > 0) {
        completedCommitments.toFloat() / totalCommitments.toFloat()
    } else 0f

    if (showDigestTimePicker) {
        DailyDigestTimePickerDialog(
            initialHour = preferences.dailyDigestHour,
            initialMinute = preferences.dailyDigestMinute,
            onConfirm = { hour, minute ->
                onSetDailyDigestTime(hour, minute)
                showDigestTimePicker = false
            },
            onDismiss = { showDigestTimePicker = false }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Daily Summary Header & Weekly Review
            item(key = "daily_brief_card", contentType = "overview_header") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (selectedCategory != null) {
                                        "Today • $selectedCategory"
                                    } else {
                                        "Today's Overview"
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${doneTodayTasks.size} done today • ${openTasks.size} open • ${activeReminders.size} reminders",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                                )
                            }
                            Icon(
                                Icons.Rounded.Insights,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        LinearProgressIndicator(
                            progress = { completionRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$completedCommitments of $totalCommitments commitments done",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            TextButton(
                                onClick = onNavigateToHistory,
                                modifier = Modifier.testTag("today_overview_history_btn")
                            ) {
                                Text("Date & Time Log")
                            }
                        }
                    }
                }
            }

            // Daily Digest Card (Completed Tasks + Logged Expenses Summary & Preferred Schedule)
            item(key = "today_daily_digest_card", contentType = "daily_digest_card") {
                val digestTimeLabel = remember(preferences.dailyDigestHour, preferences.dailyDigestMinute) {
                    formatDigestTimeLabel(preferences.dailyDigestHour, preferences.dailyDigestMinute)
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("today_daily_digest_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Daily Digest Summary",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (preferences.dailyDigestEnabled) {
                                            "Scheduled daily at $digestTimeLabel"
                                        } else {
                                            "Daily Digest notification paused"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = preferences.dailyDigestEnabled,
                                onCheckedChange = onSetDailyDigestEnabled,
                                modifier = Modifier.testTag("today_digest_toggle")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "${dailyDigestSummary.completedTasksCount} Completed",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${dailyDigestSummary.openTasksCount} open tasks",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = dailyDigestSummary.totalExpenseFormatted,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${dailyDigestSummary.loggedExpensesCount} logged today",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (dailyDigestSummary.completedTaskTitles.isNotEmpty() || dailyDigestSummary.expenseHighlights.isNotEmpty()) {
                            Text(
                                text = buildList {
                                    if (dailyDigestSummary.completedTaskTitles.isNotEmpty()) {
                                        add("Tasks: ${dailyDigestSummary.completedTaskTitles.joinToString(", ")}")
                                    }
                                    if (dailyDigestSummary.expenseHighlights.isNotEmpty()) {
                                        add("Spend: ${dailyDigestSummary.expenseHighlights.joinToString(", ")}")
                                    }
                                }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showDigestTimePicker = true },
                                modifier = Modifier.testTag("today_digest_time_button")
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(digestTimeLabel)
                            }
                            Button(
                                onClick = onSendDailyDigestNow,
                                modifier = Modifier.testTag("today_send_digest_now_button")
                            ) {
                                Text("Send Digest Now")
                            }
                        }
                    }
                }
            }

            // Category Filter Bar for Today
            item(key = "today_category_filter_row", contentType = "category_filter_row") {
                CategoryFilterRow(
                    categories = categories,
                    selectedCategory = selectedCategory,
                    taskCountsByCategory = categoryCounts,
                    totalCount = tasks.size,
                    onSelectCategory = onSelectCategory,
                    tagPrefix = "today_cat"
                )
            }

            // Live Activity Monitor Strip
            item(key = "today_activity_monitor_strip", contentType = "monitor_strip") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("today_monitor_strip")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (activityMonitor.isEnabled) {
                                    "Activity Monitor Active • ${activityMonitor.activeItems.size} tracked"
                                } else {
                                    "Activity Monitor Paused"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = activityMonitor.latestAnnouncement
                                    ?: "${activityMonitor.recentlyCompleted.size} auto-flagged COMPLETED this session",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        TextButton(onClick = onNavigateToCommand) {
                            Text("Monitor")
                        }
                    }
                }
            }

            // Daily Top Three
            item(key = "top_three_header", contentType = "section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Daily Top Three", style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(onClick = onNavigateToTasks, modifier = Modifier.testTag("today_manage_tasks_btn")) {
                        Text("Manage")
                    }
                }
            }

            if (topThree.isEmpty()) {
                item(key = "top_three_empty", contentType = "empty_state") {
                    OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (selectedCategory != null) {
                                        "No Top Three in $selectedCategory"
                                    } else {
                                        "No Top Three pinned yet"
                                    },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "Star up to 3 high-leverage tasks in Tasks to focus your day.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = onNavigateToCommand) {
                                Text("Capture")
                            }
                        }
                    }
                }
            } else {
                items(
                    items = topThree,
                    key = { "top3_${it.id}" },
                    contentType = { "today_task_row" }
                ) { task ->
                    TodayTaskRow(
                        task = task,
                        categoryColor = categoryColorMap[task.category.lowercase()] ?: Color(0xFFD4AF37),
                        onToggleDone = { onToggleTaskDone(task.id) }
                    )
                }
            }

            // Upcoming & Missed Reminders
            item(key = "reminders_header", contentType = "section_header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Upcoming Reminders", style = MaterialTheme.typography.titleMedium)
                }
            }

            if (displayedReminders.isEmpty()) {
                item(key = "reminders_empty", contentType = "empty_state") {
                    OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "All caught up! Say \"Remind me tomorrow at 7 PM...\" in Live to schedule one.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(
                    items = displayedReminders,
                    key = { "rem_${it.id}" },
                    contentType = { "today_reminder_card" }
                ) { rem ->
                    TodayReminderCard(
                        reminder = rem,
                        onDone = { onMarkReminderDone(rem.id) },
                        onSnooze = { onSnoozeReminder(rem.id) },
                        onSkip = { onSkipReminder(rem.id) }
                    )
                }
            }

            // Follow-Up Tracker
            if (followUps.isNotEmpty()) {
                item(key = "followups_header", contentType = "section_header") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Follow-Ups & Promises", style = MaterialTheme.typography.titleMedium)
                    }
                }
                items(
                    items = followUps,
                    key = { "fu_${it.id}" },
                    contentType = { "today_task_row" }
                ) { task ->
                    TodayTaskRow(
                        task = task,
                        categoryColor = categoryColorMap[task.category.lowercase()] ?: Color(0xFFD4AF37),
                        onToggleDone = { onToggleTaskDone(task.id) }
                    )
                }
            }

            // Other Open Tasks (excluding topThree & followUps so zero duplicates appear)
            if (displayedOtherOpen.isNotEmpty()) {
                item(key = "other_open_header", contentType = "section_header") {
                    Text(
                        text = if (selectedCategory != null) {
                            "$selectedCategory Tasks (${otherOpen.size})"
                        } else {
                            "Other Open Tasks (${otherOpen.size})"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(
                    items = displayedOtherOpen,
                    key = { "open_${it.id}" },
                    contentType = { "today_task_row" }
                ) { task ->
                    TodayTaskRow(
                        task = task,
                        categoryColor = categoryColorMap[task.category.lowercase()] ?: Color(0xFFD4AF37),
                        onToggleDone = { onToggleTaskDone(task.id) }
                    )
                }
            }

            // Done So Far Today — Time-Wise Timeline
            item(key = "done_today_header", contentType = "section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = Color(0xFF10B981)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Done So Far Today (${doneTodayTasks.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    TextButton(
                        onClick = onNavigateToHistory,
                        modifier = Modifier.testTag("today_full_history_btn")
                    ) {
                        Text("Full History")
                    }
                }
            }

            if (displayedDoneToday.isEmpty()) {
                item(key = "done_today_empty", contentType = "empty_state") {
                    OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (selectedCategory != null) {
                                "No $selectedCategory tasks completed today yet. Check one off to log it with an exact timestamp."
                            } else {
                                "No tasks completed today yet. Completed tasks appear here time-wise as you finish them."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = displayedDoneToday,
                    key = { _, t -> "done_today_${t.id}" },
                    contentType = { _, _ -> "timeline_task_row" }
                ) { idx, task ->
                    TimelineTaskRow(
                        task = task,
                        categoryColor = categoryColorMap[task.category.lowercase()] ?: Color(0xFFD4AF37),
                        isLastInGroup = idx == displayedDoneToday.lastIndex,
                        onToggleDone = { onToggleTaskDone(task.id) }
                    )
                }
            }

            item(key = "today_bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun TodayTaskRow(
    task: TaskEntity,
    categoryColor: Color,
    onToggleDone: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleDone,
                modifier = Modifier.testTag("today_toggle_task_${task.id}")
            ) {
                Icon(
                    imageVector = if (task.status == "DONE") Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (task.status == "DONE") "Mark open" else "Mark completed",
                    tint = if (task.status == "DONE") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (task.status == "DONE") TextDecoration.LineThrough else TextDecoration.None
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategoryBadgePill(category = task.category, color = categoryColor)
                    val meta = remember(
                        task.priority,
                        task.followUpTarget,
                        task.status,
                        task.completedAtUtc,
                        task.updatedAtUtc,
                        task.dueAtUtc,
                        task.createdAtUtc
                    ) {
                        buildList {
                            add(task.priority)
                            task.followUpTarget?.let { add("Follow-up: $it") }
                            if (task.status == "DONE") {
                                add("Done ${formatTimeOnly(task.completedAtUtc ?: task.updatedAtUtc)}")
                            } else {
                                task.dueAtUtc?.let { add("Due ${formatShortTime(it)}") }
                                    ?: add("Added ${formatTimeOnly(task.createdAtUtc)}")
                            }
                        }.joinToString(" • ")
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val tags = remember(task.tagsCsv) { task.parsedTags() }
                if (tags.isNotEmpty()) {
                    TaskTagsStrip(tags = tags)
                }
            }
        }
    }
}

@Composable
private fun TodayReminderCard(
    reminder: ReminderEntity,
    onDone: () -> Unit,
    onSnooze: () -> Unit,
    onSkip: () -> Unit
) {
    val subtitleText = remember(reminder.triggerAtUtc, reminder.state, reminder.recurrenceFreq) {
        val recText = if (reminder.recurrenceFreq != "NONE") " • Repeats ${reminder.recurrenceFreq.lowercase()}" else ""
        "${formatShortTime(reminder.triggerAtUtc)} • ${reminder.state}$recText"
    }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (reminder.state == "MISSED") {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Alarm,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(reminder.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = onDone,
                    label = { Text("Done") },
                    leadingIcon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("today_rem_done_${reminder.id}")
                )
                AssistChip(
                    onClick = onSnooze,
                    label = { Text("Snooze 15m") },
                    leadingIcon = { Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("today_rem_snooze_${reminder.id}")
                )
                TextButton(onClick = onSkip) {
                    Text("Skip")
                }
            }
        }
    }
}
