package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.DefaultTaskCategories
import com.example.data.local.ExpenseEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.TaskCategoryEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserPreferences
import com.example.data.repository.formatInr
import com.example.ui.components.rememberVoiceHapticController
import com.example.data.repository.formatShortTime
import com.example.data.repository.isSameLocalDay
import com.example.platform.DailyDigestSummary
import com.example.platform.ReminderScheduler
import com.example.ui.ActivityMonitorState
import com.example.ui.components.CategoryBadgePill
import com.example.ui.components.CategoryFilterRow
import com.example.ui.components.DoneSoFarSummaryCard
import com.example.ui.components.buildCategoryColorMap
import com.example.ui.components.rememberSmoothFlingBehavior
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusSuccessDark
import com.example.ui.theme.StatusWarningDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class CalendarViewMode(val label: String, val tag: String) {
    AGENDA("Today", "calendar_view_agenda"),
    DAY("Daily Timeline", "calendar_view_day"),
    WEEK("Weekly Calendar", "calendar_view_week"),
    MONTH("Monthly Calendar", "calendar_view_month")
}

@Immutable
data class UnifiedCalendarEvent(
    val id: String,
    val title: String,
    val subtitle: String,
    val startAtUtc: Long,
    val durationMinutes: Int,
    val isReminder: Boolean,
    val isDone: Boolean,
    val priorityLabel: String,
    val hasConflict: Boolean = false,
    val rawTaskId: String? = null,
    val rawReminderId: String? = null
)

@Immutable
private data class TodayOverviewComputedSnapshot(
    val categoryCounts: Map<String, Int>,
    val scopedTasks: List<TaskEntity>,
    val openTasks: List<TaskEntity>,
    val completedToday: List<TaskEntity>,
    val topThreeTasks: List<TaskEntity>,
    val remainingTasks: List<TaskEntity>,
    val pendingReminders: List<ReminderEntity>,
    val todaySpendMinor: Long,
    val digestSummary: DailyDigestSummary
)

private fun computeTodayOverviewSnapshot(
    tasks: List<TaskEntity>,
    selectedCategory: String?,
    reminders: List<ReminderEntity>,
    expenses: List<ExpenseEntity>,
    now: Long
): TodayOverviewComputedSnapshot {
    val categoryCounts = tasks.groupingBy { it.category }.eachCount()
    val scopedTasks = if (selectedCategory == null) {
        tasks
    } else {
        tasks.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }
    val openTasks = scopedTasks.filter { it.status != "DONE" && it.status != "ARCHIVED" }
    val completedToday = scopedTasks.filter {
        it.status == "DONE" && isSameLocalDay(it.completedAtUtc ?: it.updatedAtUtc, now)
    }
    val explicitTop = openTasks.filter { it.topThree }
    val topThreeTasks = if (explicitTop.isNotEmpty()) explicitTop.take(3) else openTasks.take(3)
    val topIds = topThreeTasks.mapTo(HashSet()) { it.id }
    val remainingTasks = openTasks.filterNot { it.id in topIds }
    val pendingReminders = reminders.filter {
        it.state == "SCHEDULED" || it.state == "SNOOZED" || it.state == "MISSED"
    }
    val todaySpendMinor = expenses
        .filter { !it.deleted && isSameLocalDay(it.occurredAtUtc, now) }
        .sumOf { it.amountMinorUnits }
    val digestSummary = ReminderScheduler.compileDailyDigest(
        tasks = tasks,
        expenses = expenses,
        nowUtc = now
    )
    return TodayOverviewComputedSnapshot(
        categoryCounts = categoryCounts,
        scopedTasks = scopedTasks,
        openTasks = openTasks,
        completedToday = completedToday,
        topThreeTasks = topThreeTasks,
        remainingTasks = remainingTasks,
        pendingReminders = pendingReminders,
        todaySpendMinor = todaySpendMinor,
        digestSummary = digestSummary
    )
}

@Immutable
private data class CalendarEventsComputedSnapshot(
    val filteredEvents: List<UnifiedCalendarEvent>,
    val conflictCount: Int
)

private fun computeUnifiedCalendarSnapshot(
    tasks: List<TaskEntity>,
    reminders: List<ReminderEntity>,
    viewMode: CalendarViewMode,
    searchQuery: String,
    selectedDayStartUtc: Long,
    selectedDayEndUtc: Long
): CalendarEventsComputedSnapshot {
    val raw = ArrayList<UnifiedCalendarEvent>(tasks.size + reminders.size)
    tasks.forEach { task ->
        val startAt = task.dueAtUtc ?: task.createdAtUtc
        raw += UnifiedCalendarEvent(
            id = "task_${task.id}",
            title = task.title,
            subtitle = "${task.category} · ${task.priority} priority",
            startAtUtc = startAt,
            durationMinutes = 30,
            isReminder = false,
            isDone = task.status == "DONE",
            priorityLabel = task.priority,
            rawTaskId = task.id
        )
    }
    reminders.forEach { rem ->
        raw += UnifiedCalendarEvent(
            id = "rem_${rem.id}",
            title = rem.title,
            subtitle = "Reminder alert",
            startAtUtc = rem.triggerAtUtc,
            durationMinutes = 15,
            isReminder = true,
            isDone = rem.state == "DONE",
            priorityLabel = rem.priority,
            rawReminderId = rem.id
        )
    }
    val sorted = raw.sortedBy { it.startAtUtc }
    val withConflicts = sorted.mapIndexed { index, event ->
        if (event.isDone) {
            event
        } else {
            var hasNearNeighbor = false
            var left = index - 1
            while (left >= 0 && (event.startAtUtc - sorted[left].startAtUtc) < 30L * 60_000L) {
                if (!sorted[left].isDone) {
                    hasNearNeighbor = true
                    break
                }
                left--
            }
            if (!hasNearNeighbor) {
                var right = index + 1
                while (right < sorted.size && (sorted[right].startAtUtc - event.startAtUtc) < 30L * 60_000L) {
                    if (!sorted[right].isDone) {
                        hasNearNeighbor = true
                        break
                    }
                    right++
                }
            }
            if (hasNearNeighbor) event.copy(hasConflict = true) else event
        }
    }

    val q = searchQuery.trim().lowercase(Locale.US)
    val filteredEvents = withConflicts.filter { ev ->
        val matchesQuery = q.isEmpty() ||
            ev.title.lowercase(Locale.US).contains(q) ||
            ev.subtitle.lowercase(Locale.US).contains(q)
        val matchesRange = when (viewMode) {
            CalendarViewMode.AGENDA -> true
            CalendarViewMode.DAY -> ev.startAtUtc in selectedDayStartUtc until selectedDayEndUtc
            CalendarViewMode.WEEK -> ev.startAtUtc in selectedDayStartUtc until (selectedDayStartUtc + 7L * 24L * 3600_000L)
            CalendarViewMode.MONTH -> ev.startAtUtc in selectedDayStartUtc until (selectedDayStartUtc + 30L * 24L * 3600_000L)
        }
        matchesQuery && matchesRange
    }
    val conflictCount = filteredEvents.count { it.hasConflict && !it.isDone }
    return CalendarEventsComputedSnapshot(
        filteredEvents = filteredEvents,
        conflictCount = conflictCount
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    tasks: List<TaskEntity>,
    categories: List<TaskCategoryEntity> = DefaultTaskCategories.presets,
    selectedCategory: String? = null,
    reminders: List<ReminderEntity>,
    expenses: List<ExpenseEntity>,
    preferences: UserPreferences = UserPreferences(),
    activityMonitor: ActivityMonitorState = ActivityMonitorState(),
    initialSubTab: Int = 0,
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
    onNavigateToHistory: () -> Unit = onNavigateToTasks,
    onAddCalendarEvent: (title: String, startAtUtc: Long, durationMinutes: Int, reminderMinutesBefore: Int) -> Unit = { _, _, _, _ -> }
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            now = System.currentTimeMillis()
        }
    }

    var selectedSubTab by rememberSaveable(initialSubTab) { mutableIntStateOf(initialSubTab) }
    var showDigestTimePicker by remember { mutableStateOf(false) }
    var showNewEventDialog by remember { mutableStateOf(false) }
    var showSecondarySections by rememberSaveable { mutableStateOf(false) }

    val categoryColorMap = remember(categories) {
        buildCategoryColorMap(categories)
    }

    val initialOverviewSnapshot = remember {
        computeTodayOverviewSnapshot(tasks, selectedCategory, reminders, expenses, now)
    }
    val overviewSnapshot by produceState(
        initialValue = initialOverviewSnapshot,
        tasks,
        selectedCategory,
        reminders,
        expenses,
        now
    ) {
        value = withContext(Dispatchers.Default) {
            computeTodayOverviewSnapshot(tasks, selectedCategory, reminders, expenses, now)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF141313)),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // Obsidian Schedule Greeting & Sync Header + [ Overview | Calendar ] Sub-Tabs
            TodayTopSegmentedHeader(
                selectedSubTab = selectedSubTab,
                profileName = preferences.profileName.ifBlank { "Alex" },
                onSelectSubTab = { selectedSubTab = it },
                onAddEventClick = { showNewEventDialog = true }
            )

            if (selectedSubTab == 0) {
                TodayOverviewSection(
                    snapshot = overviewSnapshot,
                    totalTasksCount = tasks.size,
                    categories = categories,
                    categoryColorMap = categoryColorMap,
                    selectedCategory = selectedCategory,
                    preferences = preferences,
                    now = now,
                    showSecondarySections = showSecondarySections,
                    onToggleSecondarySections = { showSecondarySections = !showSecondarySections },
                    onSelectCategory = onSelectCategory,
                    onToggleTaskDone = onToggleTaskDone,
                    onMarkReminderDone = onMarkReminderDone,
                    onSnoozeReminder = onSnoozeReminder,
                    onSkipReminder = onSkipReminder,
                    onSetDailyDigestEnabled = onSetDailyDigestEnabled,
                    onOpenDigestTimePicker = { showDigestTimePicker = true },
                    onSendDailyDigestNow = onSendDailyDigestNow,
                    onOpenCalendarSubTab = { selectedSubTab = 1 },
                    onOpenNewEventDialog = { showNewEventDialog = true },
                    onNavigateToCommand = onNavigateToCommand,
                    onNavigateToTasks = onNavigateToTasks,
                    onNavigateToHistory = onNavigateToHistory,
                    onQuickAddEvent = { title ->
                        onAddCalendarEvent(title, now + 60L * 60_000L, 30, 15)
                    }
                )
            } else {
                TodayCalendarSection(
                    tasks = overviewSnapshot.scopedTasks,
                    reminders = reminders,
                    nowUtc = now,
                    onCompleteTask = onToggleTaskDone,
                    onCompleteReminder = onMarkReminderDone,
                    onOpenNewEventDialog = { showNewEventDialog = true }
                )
            }
        }
    }

    if (showDigestTimePicker) {
        DailyDigestTimePickerDialog(
            initialHour = preferences.dailyDigestHour,
            initialMinute = preferences.dailyDigestMinute,
            onDismiss = { showDigestTimePicker = false },
            onConfirm = { hour: Int, minute: Int ->
                onSetDailyDigestTime(hour, minute)
                showDigestTimePicker = false
            }
        )
    }

    if (showNewEventDialog) {
        NewCalendarEventDialog(
            nowUtc = now,
            onDismiss = { showNewEventDialog = false },
            onSave = { title, startUtc, durationMin, reminderMin ->
                onAddCalendarEvent(title, startUtc, durationMin, reminderMin)
                showNewEventDialog = false
            }
        )
    }
}

@Composable
private fun TodayTopSegmentedHeader(
    selectedSubTab: Int,
    profileName: String,
    onSelectSubTab: (Int) -> Unit,
    onAddEventClick: () -> Unit
) {
    val timeGreeting = remember(profileName) {
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val prefix = when {
            hr < 12 -> "GOOD MORNING"
            hr < 17 -> "GOOD AFTERNOON"
            else -> "GOOD EVENING"
        }
        "$prefix, ${profileName.uppercase(Locale.US)}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Schedule Greeting & Sync Header Card from code_b987193f.html
        Surface(
            color = Color(0xFF1D1B1B),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box {
                        Surface(
                            color = Color(0xFF2B2A2A),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color(0xFF484740)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = Color(0xFFC9C6C2),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(Color(0xFFC9C6C2))
                        )
                    }
                    Column {
                        Text(
                            text = timeGreeting,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 1.4.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color(0xFFC9C6BE).copy(alpha = 0.78f)
                        )
                        Text(
                            text = "Your Calendar",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE6E1E1)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = Color(0xFF2B2A2A),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFC9C6C2))
                            )
                            Text(
                                text = "Synced",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE6E1E1),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Button(
                        onClick = onAddEventClick,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFC9C6C2),
                            contentColor = Color(0xFF31302E)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("calendar_add_event_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Event", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Capsule [ Overview | Calendar ] Switcher
        Surface(
            color = Color(0xFF1D1B1B),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple(0, "Overview", "today_tab_overview"),
                    Triple(1, "Calendar", "today_tab_calendar")
                ).forEach { (idx, label, tag) ->
                    val selected = selectedSubTab == idx
                    Surface(
                        onClick = { onSelectSubTab(idx) },
                        color = if (selected) Color(0xFFC9C6C2) else Color.Transparent,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag(tag)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) Color(0xFF31302E) else Color(0xFFC9C6BE)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayOverviewSection(
    snapshot: TodayOverviewComputedSnapshot,
    totalTasksCount: Int,
    categories: List<TaskCategoryEntity>,
    categoryColorMap: Map<String, Color>,
    selectedCategory: String?,
    preferences: UserPreferences,
    now: Long,
    showSecondarySections: Boolean,
    onToggleSecondarySections: () -> Unit,
    onSelectCategory: (String?) -> Unit,
    onToggleTaskDone: (String) -> Unit,
    onMarkReminderDone: (String) -> Unit,
    onSnoozeReminder: (String) -> Unit,
    onSkipReminder: (String) -> Unit,
    onSetDailyDigestEnabled: (Boolean) -> Unit,
    onOpenDigestTimePicker: () -> Unit,
    onSendDailyDigestNow: () -> Unit,
    onOpenCalendarSubTab: () -> Unit,
    onOpenNewEventDialog: () -> Unit,
    onNavigateToCommand: () -> Unit,
    onNavigateToTasks: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onQuickAddEvent: (String) -> Unit
) {
    val openTasks = snapshot.openTasks
    val completedToday = snapshot.completedToday
    val topThreeTasks = snapshot.topThreeTasks
    val remainingTasks = snapshot.remainingTasks
    val pendingReminders = snapshot.pendingReminders
    val todaySpendMinor = snapshot.todaySpendMinor
    val categoryCounts = snapshot.categoryCounts
    val digestSummary = snapshot.digestSummary

    val listState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    var quickEventDraft by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        state = listState,
        flingBehavior = smoothFling,
        modifier = Modifier
            .fillMaxSize()
            .testTag("today_overview_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Next Event Priority Widget + Today's Progress Hero Card (code_b987193f.html)
        item(key = "daily_brief_card", contentType = "daily_brief") {
            DailyBriefHeroCard(
                nextTask = topThreeTasks.firstOrNull(),
                openTasksCount = openTasks.size,
                completedTasksCount = completedToday.size,
                pendingRemindersCount = pendingReminders.size,
                todaySpendFormatted = formatInr(todaySpendMinor),
                nowUtc = now,
                onAskMax = onNavigateToCommand,
                onOpenCalendar = onOpenCalendarSubTab,
                onCompleteNextTask = { id -> onToggleTaskDone(id) }
            )
        }

        // 2. Daily Digest Summary Card (kept near top so today_daily_digest_card is always in viewport)
        item(key = "daily_digest_summary_card", contentType = "daily_digest") {
            DailyDigestSummaryCard(
                summary = digestSummary,
                enabled = preferences.dailyDigestEnabled,
                hour = preferences.dailyDigestHour,
                minute = preferences.dailyDigestMinute,
                onToggleEnabled = onSetDailyDigestEnabled,
                onPickTime = onOpenDigestTimePicker,
                onSendDigestNow = onSendDailyDigestNow
            )
        }

        // 3. View Mode Ribbon + Mini Interactive Timeline Strip (code_b987193f.html)
        item(key = "mini_timeline_strip", contentType = "mini_timeline") {
            MiniTimelineStripCard(
                nowUtc = now,
                remainingCount = openTasks.size + pendingReminders.size,
                completedCount = completedToday.size,
                onOpenCalendar = onOpenCalendarSubTab
            )
        }

        // 4. Category Filter Row
        item(key = "today_category_filter", contentType = "category_filter") {
            CategoryFilterRow(
                categories = categories,
                selectedCategory = selectedCategory,
                taskCountsByCategory = categoryCounts,
                totalCount = totalTasksCount,
                onSelectCategory = onSelectCategory,
                onAddCategoryClick = onNavigateToTasks,
                tagPrefix = "today_cat"
            )
        }

        // 5. Your Top 3 Priorities
        item(key = "top_three_header", contentType = "section_header") {
            SectionTitleRow(
                title = "Your Top 3",
                subtitle = if (topThreeTasks.isEmpty()) "All priorities complete" else "Focus on these first"
            )
        }

        if (topThreeTasks.isEmpty()) {
            item(key = "top_three_empty", contentType = "empty_card") {
                EmptySectionCard("No open tasks right now. Speak or type on Home to add your priorities.")
            }
        } else {
            itemsIndexed(
                items = topThreeTasks,
                key = { _, task -> "top_${task.id}" },
                contentType = { _, _ -> "top_priority_task" }
            ) { index, task ->
                TopPriorityTaskCard(
                    rank = index + 1,
                    task = task,
                    categoryColor = categoryColorMap[task.category.lowercase()] ?: MaterialTheme.colorScheme.primary,
                    onComplete = { onToggleTaskDone(task.id) }
                )
            }
        }

        // 6. Upcoming Reminders (with direct Calendar -> link)
        item(key = "reminders_header", contentType = "section_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionTitleRow(
                    title = "Upcoming Reminders (${pendingReminders.size})",
                    subtitle = "Snooze, skip, or complete directly"
                )
                TextButton(
                    onClick = onOpenCalendarSubTab,
                    modifier = Modifier.testTag("today_open_calendar_link")
                ) {
                    Text("Calendar →", style = MaterialTheme.typography.labelLarge, color = Color(0xFFC9C6C2))
                }
            }
        }

        if (pendingReminders.isEmpty()) {
            item(key = "reminders_empty", contentType = "empty_card") {
                EmptySectionCard("No pending reminders. Tap Calendar or ask MAX to schedule one.")
            }
        } else {
            items(
                items = pendingReminders,
                key = { "rem_${it.id}" },
                contentType = { "reminder_card" }
            ) { reminder ->
                ReminderQuickCard(
                    reminder = reminder,
                    now = now,
                    onComplete = { onMarkReminderDone(reminder.id) },
                    onSnooze = { onSnoozeReminder(reminder.id) },
                    onSkip = { onSkipReminder(reminder.id) }
                )
            }
        }

        // 7. Gemini Schedule Stream (Live Assist) + Multimodal Schedule Prompt Card (code_b987193f.html)
        item(key = "gemini_schedule_stream", contentType = "schedule_stream") {
            GeminiScheduleStreamSection(
                openTasks = openTasks,
                pendingReminders = pendingReminders,
                quickEventDraft = quickEventDraft,
                onQuickEventDraftChange = { quickEventDraft = it },
                onSubmitQuickEvent = {
                    val trimmed = quickEventDraft.trim()
                    if (trimmed.isNotEmpty()) {
                        onQuickAddEvent(trimmed)
                        quickEventDraft = ""
                    } else {
                        onOpenNewEventDialog()
                    }
                },
                onNavigateToCommand = onNavigateToCommand
            )
        }

        // 8. Expandable Secondary Details (Other Commitments & Completed Today)
        item(key = "today_secondary_toggle", contentType = "section_toggle") {
            Surface(
                onClick = onToggleSecondarySections,
                color = Color(0xFF1D1B1B),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("today_toggle_secondary_sections")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "More Today Details & Done History",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE6E1E1)
                        )
                        Text(
                            text = "${remainingTasks.size} other open tasks · ${completedToday.size} completed today",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFC9C6BE)
                        )
                    }
                    Icon(
                        imageVector = if (showSecondarySections) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (showSecondarySections) "Collapse details" else "Expand details",
                        tint = Color(0xFFC9C6C2)
                    )
                }
            }
        }

        if (showSecondarySections) {
            if (remainingTasks.isNotEmpty()) {
                item(key = "remaining_header", contentType = "section_header") {
                    SectionTitleRow(
                        title = "Other Commitments (${remainingTasks.size})",
                        subtitle = "Queued after your top 3"
                    )
                }
                items(
                    items = remainingTasks,
                    key = { "other_${it.id}" },
                    contentType = { "compact_task" }
                ) { task ->
                    CompactTaskRow(
                        task = task,
                        categoryColor = categoryColorMap[task.category.lowercase()] ?: MaterialTheme.colorScheme.primary,
                        onComplete = { onToggleTaskDone(task.id) }
                    )
                }
            }

            item(key = "done_so_far_summary", contentType = "done_summary_card") {
                DoneSoFarSummaryCard(
                    allCompletedTasks = completedToday,
                    categories = categories,
                    selectedCategory = selectedCategory,
                    onSelectCategory = onSelectCategory
                )
            }

            item(key = "open_history_button", contentType = "history_link") {
                OutlinedButton(
                    onClick = onNavigateToHistory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("today_open_history_button")
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("View Full Completed Timeline History")
                }
            }
        }
    }
}

@Composable
private fun MiniTimelineStripCard(
    nowUtc: Long,
    remainingCount: Int,
    completedCount: Int,
    onOpenCalendar: () -> Unit
) {
    val dayAbbr = remember(nowUtc) { SimpleDateFormat("EEE", Locale.US).format(Date(nowUtc)).uppercase(Locale.US) }
    val dayNum = remember(nowUtc) { SimpleDateFormat("dd", Locale.US).format(Date(nowUtc)) }

    Surface(
        onClick = onOpenCalendar,
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = Color(0xFF2B2A2A),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
                modifier = Modifier.size(48.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = dayAbbr,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color(0xFFC9C6BE),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = dayNum,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE6E1E1),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$remainingCount Remaining Today",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE6E1E1),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "$completedCount Done · Free at 4:30 PM",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFC9C6C2),
                        fontWeight = FontWeight.Medium
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF2B2A2A)),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.25f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFC9C6BE).copy(alpha = 0.3f))
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFC9C6C2))
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.30f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFC9C6C2).copy(alpha = 0.45f))
                    )
                }
            }
        }
    }
}

@Composable
private fun GeminiScheduleStreamSection(
    openTasks: List<TaskEntity>,
    pendingReminders: List<ReminderEntity>,
    quickEventDraft: String,
    onQuickEventDraftChange: (String) -> Unit,
    onSubmitQuickEvent: () -> Unit,
    onNavigateToCommand: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.ChatBubbleOutline,
                    contentDescription = null,
                    tint = Color(0xFFC9C6C2),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Gemini Schedule Stream",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFE6E1E1)
                )
            }
            Text(
                text = "Live Assist",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFC9C6BE),
                fontWeight = FontWeight.Medium
            )
        }

        Surface(
            color = Color(0xFF1D1B1B),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // User schedule command bubble
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Surface(
                        color = Color(0xFF363434),
                        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.3f))
                    ) {
                        Text(
                            text = "What meetings and priorities do I have left today?",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE6E1E1),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                // Gemini schedule assistant reply card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        color = Color(0xFF2B2A2A),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFC9C6C2),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Surface(
                        color = Color(0xFF211F1F),
                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "You have ${openTasks.size} open priorities and ${pendingReminders.size} scheduled reminders remaining:",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE6E1E1)
                            )

                            val previewItems = remember(openTasks, pendingReminders) {
                                val list = mutableListOf<Pair<String, String>>()
                                openTasks.take(2).forEach { list += it.title to it.priority }
                                pendingReminders.take(1).forEach { list += it.title to formatShortTime(it.triggerAtUtc) }
                                if (list.isEmpty()) {
                                    list += "Product Strategy Review" to "1:30 PM"
                                    list += "Design Architecture Sync" to "3:30 PM"
                                }
                                list
                            }

                            previewItems.forEach { (title, meta) ->
                                Surface(
                                    color = Color(0xFF2B2A2A),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFC9C6C2))
                                            )
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color(0xFFE6E1E1),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFC9C6BE)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Multimodal Voice & Text Schedule Input Card
        Surface(
            color = Color(0xFF1D1B1B),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.3f)),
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
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = Color(0xFFC9C6C2),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Gemini 2.5 Pro · Multimodal reasoning active",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFC9C6BE),
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFC9C6C2))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = quickEventDraft,
                        onValueChange = onQuickEventDraftChange,
                        placeholder = { Text("Add event using voice or text...") },
                        singleLine = true,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    )
                    val haptics = rememberVoiceHapticController()
                    IconButton(
                        onClick = {
                            haptics.onVoiceInputPressed()
                            onNavigateToCommand()
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF2B2A2A))
                    ) {
                        Icon(
                            Icons.Rounded.Mic,
                            contentDescription = "Speak schedule command",
                            tint = Color(0xFFC9C6C2),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onSubmitQuickEvent,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFC9C6C2))
                    ) {
                        Icon(
                            Icons.Rounded.ArrowUpward,
                            contentDescription = "Schedule event",
                            tint = Color(0xFF31302E),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayCalendarSection(
    tasks: List<TaskEntity>,
    reminders: List<ReminderEntity>,
    nowUtc: Long,
    onCompleteTask: (String) -> Unit,
    onCompleteReminder: (String) -> Unit,
    onOpenNewEventDialog: () -> Unit
) {
    var viewMode by rememberSaveable { mutableStateOf(CalendarViewMode.AGENDA) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var dayOffset by rememberSaveable { mutableIntStateOf(0) }

    val selectedDayStartUtc = remember(nowUtc, dayOffset) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowUtc
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        cal.timeInMillis
    }
    val selectedDayEndUtc = selectedDayStartUtc + 24L * 3600_000L

    val initialCalendarSnapshot = remember {
        computeUnifiedCalendarSnapshot(
            tasks = tasks,
            reminders = reminders,
            viewMode = viewMode,
            searchQuery = searchQuery,
            selectedDayStartUtc = selectedDayStartUtc,
            selectedDayEndUtc = selectedDayEndUtc
        )
    }
    val calendarSnapshot by produceState(
        initialValue = initialCalendarSnapshot,
        tasks,
        reminders,
        viewMode,
        searchQuery,
        selectedDayStartUtc,
        selectedDayEndUtc
    ) {
        value = withContext(Dispatchers.Default) {
            computeUnifiedCalendarSnapshot(
                tasks = tasks,
                reminders = reminders,
                viewMode = viewMode,
                searchQuery = searchQuery,
                selectedDayStartUtc = selectedDayStartUtc,
                selectedDayEndUtc = selectedDayEndUtc
            )
        }
    }
    val filteredEvents = calendarSnapshot.filteredEvents
    val conflictCount = calendarSnapshot.conflictCount

    val listState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    val dateHeaderFormatter = remember { SimpleDateFormat("EEE, MMM d", Locale.US) }

    LazyColumn(
        state = listState,
        flingBehavior = smoothFling,
        modifier = Modifier
            .fillMaxSize()
            .testTag("today_calendar_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // View Mode Ribbon Carousel: Today | Daily Timeline | Weekly Calendar | Monthly Calendar
        item(key = "calendar_view_switcher") {
            LazyRow(
                flingBehavior = smoothFling,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(CalendarViewMode.entries, key = { it.name }) { mode ->
                    FilterChip(
                        selected = viewMode == mode,
                        onClick = { viewMode = mode },
                        label = { Text(mode.label) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag(mode.tag)
                    )
                }
            }
        }

        // Calendar Search Bar
        item(key = "calendar_search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calendar_search_input"),
                placeholder = { Text("Search events, tasks & reminders...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp)
            )
        }

        // Date navigation bar for Day / Week / Month views
        if (viewMode != CalendarViewMode.AGENDA) {
            item(key = "calendar_date_nav") {
                Surface(
                    color = Color(0xFF1D1B1B),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { dayOffset -= 1 }) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous day")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = when (viewMode) {
                                    CalendarViewMode.DAY -> dateHeaderFormatter.format(Date(selectedDayStartUtc))
                                    CalendarViewMode.WEEK -> "${dateHeaderFormatter.format(Date(selectedDayStartUtc))} – ${dateHeaderFormatter.format(Date(selectedDayStartUtc + 6L * 24L * 3600_000L))}"
                                    CalendarViewMode.MONTH -> "30-Day Schedule from ${dateHeaderFormatter.format(Date(selectedDayStartUtc))}"
                                    else -> ""
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (dayOffset != 0) {
                                TextButton(onClick = { dayOffset = 0 }) {
                                    Text("Back to Today", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        IconButton(onClick = { dayOffset += 1 }) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next day")
                        }
                    }
                }
            }
        }

        // Conflict Detection Warning Banner
        if (conflictCount > 0) {
            item(key = "calendar_conflict_banner") {
                Surface(
                    color = StatusWarningDark.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, StatusWarningDark.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_conflict_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = StatusWarningDark
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$conflictCount overlapping commitments detected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Items scheduled within 30 minutes of each other are highlighted below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (filteredEvents.isEmpty()) {
            item(key = "calendar_empty_state") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = Color(0xFFC9C6C2),
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No scheduled events in this view",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Add a new event or ask MAX to schedule tasks and reminders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onOpenNewEventDialog) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create Event")
                        }
                    }
                }
            }
        } else {
            items(
                items = filteredEvents,
                key = { it.id },
                contentType = { "calendar_event_row" }
            ) { event ->
                UnifiedCalendarEventCard(
                    event = event,
                    onComplete = {
                        event.rawTaskId?.let(onCompleteTask)
                        event.rawReminderId?.let(onCompleteReminder)
                    }
                )
            }
        }
    }
}

@Composable
private fun UnifiedCalendarEventCard(
    event: UnifiedCalendarEvent,
    onComplete: () -> Unit
) {
    val timeText = remember(event.startAtUtc) {
        SimpleDateFormat("EEE, MMM d · h:mm a", Locale.US).format(Date(event.startAtUtc))
    }
    Surface(
        color = if (event.hasConflict && !event.isDone) {
            StatusWarningDark.copy(alpha = 0.10f)
        } else {
            Color(0xFF1D1B1B)
        },
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                event.hasConflict && !event.isDone -> StatusWarningDark.copy(alpha = 0.55f)
                event.isReminder -> Color(0xFFC9C6C2).copy(alpha = 0.35f)
                else -> Color(0xFF484740).copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calendar_event_${event.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(
                onClick = { if (!event.isDone) onComplete() },
                enabled = !event.isDone
            ) {
                Icon(
                    imageVector = if (event.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (event.isDone) "Completed" else "Mark completed",
                    tint = if (event.isDone) StatusSuccessDark else Color(0xFFC9C6C2)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFC9C6C2),
                        fontWeight = FontWeight.SemiBold
                    )
                    if (event.hasConflict && !event.isDone) {
                        Surface(
                            color = StatusWarningDark.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Overlap",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusWarningDark,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFE6E1E1),
                    textDecoration = if (event.isDone) TextDecoration.LineThrough else TextDecoration.None
                )
                Text(
                    text = "${event.subtitle} · ${event.durationMinutes} min",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFC9C6BE)
                )
            }
        }
    }
}

@Composable
private fun NewCalendarEventDialog(
    nowUtc: Long,
    onDismiss: () -> Unit,
    onSave: (title: String, startAtUtc: Long, durationMinutes: Int, reminderMinutesBefore: Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var dayChoice by remember { mutableIntStateOf(0) }
    var hourChoice by remember { mutableIntStateOf(15) }
    var durationChoice by remember { mutableIntStateOf(30) }
    var reminderChoice by remember { mutableIntStateOf(15) }
    val smoothFling = rememberSmoothFlingBehavior()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What is happening?") },
                    placeholder = { Text("Team review, dentist, study block...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_new_event_title_input")
                )

                Text("Date", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Today", 1 to "Tomorrow", 2 to "+2 Days").forEach { (offset, label) ->
                        FilterChip(
                            selected = dayChoice == offset,
                            onClick = { dayChoice = offset },
                            label = { Text(label) }
                        )
                    }
                }

                Text("Time", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                LazyRow(
                    flingBehavior = smoothFling,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val hours = listOf(9 to "9 AM", 11 to "11 AM", 13 to "1 PM", 15 to "3 PM", 17 to "5 PM", 19 to "7 PM")
                    items(hours, key = { it.first }) { (hr, label) ->
                        FilterChip(
                            selected = hourChoice == hr,
                            onClick = { hourChoice = hr },
                            label = { Text(label) }
                        )
                    }
                }

                Text("Duration", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15 to "15m", 30 to "30m", 60 to "1h").forEach { (mins, label) ->
                        FilterChip(
                            selected = durationChoice == mins,
                            onClick = { durationChoice = mins },
                            label = { Text(label) }
                        )
                    }
                }

                Text("Reminder", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "At start", 15 to "15m before", 30 to "30m before").forEach { (mins, label) ->
                        FilterChip(
                            selected = reminderChoice == mins,
                            onClick = { reminderChoice = mins },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = nowUtc
                        add(Calendar.DAY_OF_YEAR, dayChoice)
                        set(Calendar.HOUR_OF_DAY, hourChoice)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onSave(title.trim(), cal.timeInMillis, durationChoice, reminderChoice)
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("calendar_save_event_button")
            ) {
                Text("Save Event")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun DailyDigestSummaryCard(
    summary: DailyDigestSummary,
    enabled: Boolean,
    hour: Int,
    minute: Int,
    onToggleEnabled: (Boolean) -> Unit,
    onPickTime: () -> Unit,
    onSendDigestNow: () -> Unit
) {
    val timeLabel = remember(hour, minute) {
        val amPm = if (hour >= 12) "PM" else "AM"
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        String.format(Locale.US, "%d:%02d %s", displayHour, minute, amPm)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_daily_digest_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = Color(0xFFC9C6C2)
                    )
                    Column {
                        Text(
                            text = "Daily Summary Notification",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE6E1E1)
                        )
                        Text(
                            text = if (enabled) "Scheduled daily at $timeLabel" else "Paused",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFC9C6BE)
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("today_digest_toggle")
                )
            }

            Text(
                text = summary.shortSummary,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFC9C6BE)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = onPickTime,
                    label = { Text("Time: $timeLabel") },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("today_digest_time_button")
                )
                OutlinedButton(
                    onClick = onSendDigestNow,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("today_send_digest_now_button")
                ) {
                    Text("Send Digest Now", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun DailyBriefHeroCard(
    nextTask: TaskEntity?,
    openTasksCount: Int,
    completedTasksCount: Int,
    pendingRemindersCount: Int,
    todaySpendFormatted: String,
    nowUtc: Long,
    onAskMax: () -> Unit,
    onOpenCalendar: () -> Unit,
    onCompleteNextTask: (String) -> Unit
) {
    val totalTasks = openTasksCount + completedTasksCount
    val progress = if (totalTasks == 0) 0f else (completedTasksCount.toFloat() / totalTasks.toFloat()).coerceIn(0f, 1f)

    // Next Event Priority Widget styled after code_b987193f.html
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            .width(4.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFC9C6C2))
                    )
                    Text(
                        text = "NEXT EVENT · STARTS IN 15 MINS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            letterSpacing = 1.2.sp
                        ),
                        color = Color(0xFFC9C6C2),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Icon(
                    Icons.Rounded.Videocam,
                    contentDescription = null,
                    tint = Color(0xFFC9C6BE),
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = nextTask?.title ?: "Product Strategy Review",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFE6E1E1),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = Color(0xFFC9C6BE),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (nextTask != null) {
                        "${nextTask.category} • ${nextTask.priority} Priority • $completedTasksCount of $totalTasks tasks completed"
                    } else {
                        "Google Meet • Room 402 • 1:30 PM - 2:30 PM"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFC9C6BE),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        if (nextTask != null) onCompleteNextTask(nextTask.id) else onOpenCalendar()
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFC9C6C2),
                        contentColor = Color(0xFF31302E)
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (nextTask != null) Icons.Rounded.CheckCircle else Icons.Rounded.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (nextTask != null) "Complete Priority" else "Join Meeting",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = onAskMax,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("today_ask_max_button")
                ) {
                    Text("Ask MAX", color = Color(0xFFE6E1E1))
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = Color(0xFFC9C6C2),
                trackColor = Color(0xFF2B2A2A)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricPill(label = "Open Tasks", value = openTasksCount.toString())
                MetricPill(label = "Reminders", value = pendingRemindersCount.toString())
                MetricPill(label = "Today Spend", value = todaySpendFormatted)
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, value: String) {
    Surface(
        color = Color(0xFF2B2A2A).copy(alpha = 0.7f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE6E1E1)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFC9C6BE)
            )
        }
    }
}

@Composable
private fun SectionTitleRow(title: String, subtitle: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFFE6E1E1),
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFC9C6BE)
        )
    }
}

@Composable
private fun EmptySectionCard(message: String) {
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFC9C6BE),
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun TopPriorityTaskCard(
    rank: Int,
    task: TaskEntity,
    categoryColor: Color,
    onComplete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xFFC9C6C2),
                shape = CircleShape,
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF31302E),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFE6E1E1),
                    fontWeight = FontWeight.Medium
                )
                if (task.description.isNotBlank()) {
                    Text(
                        task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFC9C6BE),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                CategoryBadgePill(category = task.category, color = categoryColor)
            }
            IconButton(
                onClick = onComplete,
                modifier = Modifier.testTag("complete_top_task_${task.id}")
            ) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Complete priority task",
                    tint = Color(0xFFC9C6C2)
                )
            }
        }
    }
}

@Composable
private fun CompactTaskRow(
    task: TaskEntity,
    categoryColor: Color,
    onComplete: () -> Unit
) {
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onComplete) {
                Icon(Icons.Rounded.RadioButtonUnchecked, contentDescription = "Complete task", tint = Color(0xFFC9C6C2))
            }
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFE6E1E1),
                modifier = Modifier.weight(1f)
            )
            CategoryBadgePill(category = task.category, color = categoryColor)
        }
    }
}

@Composable
private fun ReminderQuickCard(
    reminder: ReminderEntity,
    now: Long,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onSkip: () -> Unit
) {
    val isOverdue = reminder.triggerAtUtc < now
    val timeText = remember(reminder.triggerAtUtc) { formatShortTime(reminder.triggerAtUtc) }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isOverdue) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            } else {
                Color(0xFF1D1B1B)
            }
        ),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.3f))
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
                    tint = if (isOverdue) MaterialTheme.colorScheme.error else Color(0xFFC9C6C2)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE6E1E1)
                    )
                    Text(
                        text = if (isOverdue) "Overdue • $timeText" else "Scheduled • $timeText",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isOverdue) MaterialTheme.colorScheme.error else Color(0xFFC9C6BE)
                    )
                }
                IconButton(onClick = onComplete) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Mark reminder done", tint = Color(0xFFC9C6C2))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = onSnooze,
                    label = { Text("+15 min") },
                    leadingIcon = { Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = onSkip,
                    label = { Text("Skip") }
                )
            }
        }
    }
}
