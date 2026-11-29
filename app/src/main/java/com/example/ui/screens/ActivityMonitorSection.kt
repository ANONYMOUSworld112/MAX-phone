package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.formatShortTime
import com.example.ui.ActivityMonitorState
import com.example.ui.CompletedActivityNotice
import com.example.ui.MonitoredActivityItem
import com.example.ui.MonitoredActivityKind
import com.example.ui.theme.MonoFontFamily

@Composable
internal fun LiveActivityMonitorCard(
    monitorState: ActivityMonitorState,
    onToggleMonitoring: (Boolean) -> Unit,
    onSpeakBriefing: () -> Unit,
    onFinishNow: (MonitoredActivityItem) -> Unit,
    onUndo: (String) -> Unit,
    onDismissCompleted: (String) -> Unit,
    onOpenTasks: () -> Unit
) {
    val completedGreen = Color(0xFF10B981)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (monitorState.isEnabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activity_monitor_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActivityMonitorHeaderRow(
                isEnabled = monitorState.isEnabled,
                activeCount = monitorState.activeItems.size,
                accentGreen = completedGreen,
                onSpeakBriefing = onSpeakBriefing,
                onToggleMonitoring = onToggleMonitoring
            )

            if (monitorState.activeItems.isEmpty()) {
                ActivityMonitorEmptyState(
                    accentGreen = completedGreen,
                    onOpenTasks = onOpenTasks
                )
            } else {
                ActivityMonitorActiveSection(
                    activeItems = monitorState.activeItems,
                    onFinishNow = onFinishNow,
                    onOpenTasks = onOpenTasks
                )
            }

            if (monitorState.recentlyCompleted.isNotEmpty()) {
                ActivityMonitorCompletedSection(
                    recentlyCompleted = monitorState.recentlyCompleted,
                    accentGreen = completedGreen,
                    onUndo = onUndo,
                    onDismissCompleted = onDismissCompleted
                )
            }
        }
    }
}

@Composable
private fun ActivityMonitorHeaderRow(
    isEnabled: Boolean,
    activeCount: Int,
    accentGreen: Color,
    onSpeakBriefing: () -> Unit,
    onToggleMonitoring: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(
                        if (isEnabled) accentGreen else MaterialTheme.colorScheme.outline
                    )
            )
            Column {
                Text(
                    text = "Activity Monitor",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isEnabled) {
                        "Watching $activeCount active • reminds continuously until you confirm completion"
                    } else {
                        "Monitoring paused"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(
            onClick = onSpeakBriefing,
            modifier = Modifier.testTag("monitor_speak_briefing_button")
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = "Speak live activity briefing",
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Switch(
            checked = isEnabled,
            onCheckedChange = onToggleMonitoring,
            modifier = Modifier.testTag("monitor_enable_switch")
        )
    }
}

@Composable
private fun ActivityMonitorEmptyState(
    accentGreen: Color,
    onOpenTasks: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    Icons.Rounded.DoneAll,
                    contentDescription = null,
                    tint = accentGreen,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "All clear! No pending tasks, reminders, or timers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onOpenTasks) {
                Text("Add")
            }
        }
    }
}

@Composable
private fun ActivityMonitorActiveSection(
    activeItems: List<MonitoredActivityItem>,
    onFinishNow: (MonitoredActivityItem) -> Unit,
    onOpenTasks: () -> Unit
) {
    var showAllActive by remember { mutableStateOf(false) }
    val displayed = remember(activeItems, showAllActive) {
        if (showAllActive) activeItems else activeItems.take(4)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        displayed.forEach { item ->
            key(item.id) {
                MonitoredActivityRow(
                    item = item,
                    onFinishNow = { onFinishNow(item) }
                )
            }
        }
        if (activeItems.size > 4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { showAllActive = !showAllActive },
                    modifier = Modifier.testTag("monitor_toggle_expand_button")
                ) {
                    Text(
                        if (showAllActive) "Show less" else "Expand all ${activeItems.size} active items"
                    )
                }
                TextButton(onClick = onOpenTasks) {
                    Text("Open Tasks")
                }
            }
        }
    }
}

@Composable
private fun ActivityMonitorCompletedSection(
    recentlyCompleted: List<CompletedActivityNotice>,
    accentGreen: Color,
    onUndo: (String) -> Unit,
    onDismissCompleted: (String) -> Unit
) {
    val displayedCompleted = remember(recentlyCompleted) {
        recentlyCompleted.take(3)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Finished & Flagged Completed",
            style = MaterialTheme.typography.labelMedium,
            color = accentGreen,
            fontWeight = FontWeight.SemiBold
        )
        displayedCompleted.forEach { notice ->
            key(notice.id) {
                CompletedActivityRow(
                    notice = notice,
                    accentGreen = accentGreen,
                    onUndo = notice.undoOperationId?.let { opId -> { onUndo(opId) } },
                    onDismiss = { onDismissCompleted(notice.id) }
                )
            }
        }
    }
}

@Composable
private fun MonitoredActivityRow(
    item: MonitoredActivityItem,
    onFinishNow: () -> Unit
) {
    val icon = when (item.kind) {
        MonitoredActivityKind.TASK -> Icons.Rounded.TaskAlt
        MonitoredActivityKind.REMINDER -> Icons.Rounded.Alarm
        MonitoredActivityKind.FOCUS -> Icons.Rounded.Timer
        MonitoredActivityKind.SHOPPING -> Icons.Rounded.ShoppingCart
    }
    val containerColor = if (item.isUrgent) {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monitored_item_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = item.kind.name,
                tint = if (item.isUrgent) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = if (item.isUrgent) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                },
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = item.countdownLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = if (item.isUrgent) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            IconButton(
                onClick = onFinishNow,
                modifier = Modifier.testTag("monitor_finish_${item.id}")
            ) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Mark ${item.title} completed now",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CompletedActivityRow(
    notice: CompletedActivityNotice,
    accentGreen: Color,
    onUndo: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    Surface(
        color = accentGreen.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accentGreen.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("completed_notice_${notice.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = "Completed",
                tint = accentGreen,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = notice.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = accentGreen,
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
                Text(
                    text = "Finished • removed from active • ${formatShortTime(notice.completedAtUtc)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onUndo != null) {
                TextButton(onClick = onUndo) {
                    Text("Undo", style = MaterialTheme.typography.labelMedium)
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Dismiss completed notice",
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
