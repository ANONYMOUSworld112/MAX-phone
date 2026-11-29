package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DefaultTaskCategories
import com.example.data.local.TaskCategoryEntity
import com.example.data.local.TaskEntity
import com.example.data.local.TaskTagEntity
import com.example.data.local.parsedTags
import com.example.data.repository.formatDateHeader
import com.example.data.repository.formatDateKey
import com.example.data.repository.formatTimeOnly
import com.example.data.repository.isSameLocalDay

fun buildCategoryColorMap(categories: List<TaskCategoryEntity>): Map<String, Color> {
    val map = HashMap<String, Color>(DefaultTaskCategories.presets.size + categories.size)
    for (preset in DefaultTaskCategories.presets) {
        map[preset.name.lowercase()] = Color(preset.colorHex)
    }
    for (cat in categories) {
        map[cat.name.lowercase()] = Color(cat.colorHex)
    }
    return map
}

fun resolveCategoryColor(categoryName: String, categories: List<TaskCategoryEntity>): Color {
    val matched = categories.firstOrNull { it.name.equals(categoryName, ignoreCase = true) }
        ?: DefaultTaskCategories.presets.firstOrNull { it.name.equals(categoryName, ignoreCase = true) }
    return if (matched != null) Color(matched.colorHex) else Color(0xFFD4AF37)
}

@Immutable
data class DateWiseTaskGroup(
    val dateKey: String,
    val dateHeader: String,
    val referenceUtc: Long,
    val items: List<TaskEntity>
)

fun TaskEntity.timelineTimestampUtc(): Long =
    if (status == "DONE") {
        completedAtUtc ?: updatedAtUtc
    } else {
        dueAtUtc ?: createdAtUtc
    }

fun groupTasksDateAndTimeWise(
    tasks: List<TaskEntity>,
    nowMillis: Long = System.currentTimeMillis()
): List<DateWiseTaskGroup> {
    if (tasks.isEmpty()) return emptyList()
    return tasks
        .sortedByDescending { it.timelineTimestampUtc() }
        .groupBy { formatDateKey(it.timelineTimestampUtc()) }
        .entries
        .sortedByDescending { it.key }
        .map { (dateKey, dayTasks) ->
            val sortedDay = dayTasks.sortedByDescending { it.timelineTimestampUtc() }
            val refTime = sortedDay.first().timelineTimestampUtc()
            DateWiseTaskGroup(
                dateKey = dateKey,
                dateHeader = formatDateHeader(refTime, nowMillis),
                referenceUtc = refTime,
                items = sortedDay
            )
        }
}

@Composable
fun CategoryFilterRow(
    categories: List<TaskCategoryEntity>,
    selectedCategory: String?,
    taskCountsByCategory: Map<String, Int>,
    totalCount: Int,
    onSelectCategory: (String?) -> Unit,
    onAddCategoryClick: (() -> Unit)? = null,
    tagPrefix: String = "category_filter"
) {
    val displayCategories = remember(categories, taskCountsByCategory) {
        val base = if (categories.isEmpty()) DefaultTaskCategories.presets else categories
        val knownNames = base.map { it.name.lowercase() }.toSet()
        val extraFromTasks = taskCountsByCategory.keys
            .filter { it.lowercase() !in knownNames }
            .mapIndexed { idx, name ->
                TaskCategoryEntity(
                    id = "dynamic_$name",
                    name = name,
                    colorHex = DefaultTaskCategories.customColorOptions[idx % DefaultTaskCategories.customColorOptions.size],
                    sortOrder = base.size + idx
                )
            }
        base + extraFromTasks
    }
    val lazyRowState = rememberLazyListState()

    LazyRow(
        state = lazyRowState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "${tagPrefix}_all_item", contentType = "category_all_chip") {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("All ($totalCount)") },
                leadingIcon = if (selectedCategory == null) {
                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null,
                modifier = Modifier.testTag("${tagPrefix}_all")
            )
        }

        items(
            items = displayCategories,
            key = { "${tagPrefix}_cat_${it.id}_${it.name}" },
            contentType = { "category_filter_chip" }
        ) { cat ->
            val count = taskCountsByCategory.entries
                .firstOrNull { it.key.equals(cat.name, ignoreCase = true) }
                ?.value ?: 0
            val isSelected = selectedCategory.equals(cat.name, ignoreCase = true)
            val accent = Color(cat.colorHex)

            FilterChip(
                selected = isSelected,
                onClick = { onSelectCategory(if (isSelected) null else cat.name) },
                label = {
                    Text(
                        text = if (count > 0) "${cat.name} ($count)" else cat.name,
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accent.copy(alpha = 0.18f),
                    selectedLabelColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.testTag("${tagPrefix}_${cat.name.lowercase()}")
            )
        }

        if (onAddCategoryClick != null) {
            item(key = "${tagPrefix}_add_new_item", contentType = "category_add_chip") {
                AssistChip(
                    onClick = onAddCategoryClick,
                    label = { Text("New") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add category",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("${tagPrefix}_add_new")
                )
            }
        }
    }
}

@Composable
fun TagFilterRow(
    availableTags: List<String>,
    selectedTag: String?,
    onSelectTag: (String?) -> Unit,
    tagPrefix: String = "tag_filter"
) {
    if (availableTags.isEmpty()) return
    val lazyRowState = rememberLazyListState()
    LazyRow(
        state = lazyRowState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "${tagPrefix}_tag_icon", contentType = "tag_icon") {
            Icon(
                imageVector = Icons.Rounded.Tag,
                contentDescription = "Filter by tag",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
        items(
            items = availableTags,
            key = { "${tagPrefix}_${it.lowercase()}" },
            contentType = { "tag_filter_chip" }
        ) { tag ->
            val selected = selectedTag.equals(tag, ignoreCase = true)
            FilterChip(
                selected = selected,
                onClick = { onSelectTag(if (selected) null else tag) },
                label = { Text("#$tag", style = MaterialTheme.typography.labelMedium) },
                trailingIcon = if (selected) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear tag filter",
                            modifier = Modifier.size(14.dp)
                        )
                    }
                } else null,
                modifier = Modifier.testTag("${tagPrefix}_${tag.lowercase()}")
            )
        }
    }
}

@Composable
fun CategoryBadgePill(
    category: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = category,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskTagsStrip(
    tags: List<String>,
    onTagClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (tags.isEmpty()) return
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tags.forEach { tag ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(999.dp),
                modifier = if (onTagClick != null) {
                    Modifier.clickable { onTagClick(tag) }
                } else Modifier
            ) {
                Text(
                    text = "#$tag",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun DoneSoFarSummaryCard(
    allCompletedTasks: List<TaskEntity>,
    categories: List<TaskCategoryEntity>,
    selectedCategory: String?,
    onSelectCategory: (String?) -> Unit
) {
    val now = System.currentTimeMillis()
    val sevenDaysAgo = now - 7L * 24L * 60L * 60L * 1000L

    val doneToday = remember(allCompletedTasks) {
        allCompletedTasks.count { isSameLocalDay(it.timelineTimestampUtc(), now) }
    }
    val doneLast7Days = remember(allCompletedTasks) {
        allCompletedTasks.count { it.timelineTimestampUtc() >= sevenDaysAgo }
    }
    val byCategory = remember(allCompletedTasks) {
        allCompletedTasks.groupingBy { it.category }.eachCount()
            .entries.sortedByDescending { it.value }
    }

    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("done_so_far_summary_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            container.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = primary
                        )
                        Column {
                            Text(
                                text = "What You've Done So Far",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (selectedCategory != null) {
                                    "Filtered by $selectedCategory • Date & time-wise log"
                                } else {
                                    "Date-wise & time-wise task completion history"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProgressMetricTile(
                        label = "Done Today",
                        value = "$doneToday",
                        accent = Color(0xFF10B981),
                        modifier = Modifier.weight(1f)
                    )
                    ProgressMetricTile(
                        label = "Last 7 Days",
                        value = "$doneLast7Days",
                        accent = primary,
                        modifier = Modifier.weight(1f)
                    )
                    ProgressMetricTile(
                        label = "All Done",
                        value = "${allCompletedTasks.size}",
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (byCategory.isNotEmpty()) {
                    val categoryRowState = rememberLazyListState()
                    LazyRow(
                        state = categoryRowState,
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = byCategory,
                            key = { "done_cat_${it.key}" },
                            contentType = { "done_category_chip" }
                        ) { (catName, count) ->
                            val color = resolveCategoryColor(catName, categories)
                            val isSelected = selectedCategory.equals(catName, ignoreCase = true)
                            Surface(
                                color = if (isSelected) color.copy(alpha = 0.25f) else color.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onSelectCategory(if (isSelected) null else catName) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                    Text(
                                        text = "$catName • $count",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DateGroupHeaderRow(
    dateHeader: String,
    completedCount: Int,
    totalCount: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarToday,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = dateHeader,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = if (completedCount == totalCount) {
                    "$completedCount done"
                } else {
                    "$completedCount/$totalCount done"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
fun TimelineTaskRow(
    task: TaskEntity,
    categoryColor: Color,
    isLastInGroup: Boolean,
    onToggleDone: () -> Unit,
    onEditCategoryTags: (() -> Unit)? = null,
    onTagClick: ((String) -> Unit)? = null
) {
    val isDone = task.status == "DONE"
    val timestampUtc = remember(task.status, task.completedAtUtc, task.updatedAtUtc, task.dueAtUtc, task.createdAtUtc) {
        task.timelineTimestampUtc()
    }
    val timeText = remember(timestampUtc) { formatTimeOnly(timestampUtc) }
    val timeCaption = when {
        isDone -> "Done"
        task.dueAtUtc != null -> "Due"
        else -> "Added"
    }
    val railColor = MaterialTheme.colorScheme.outlineVariant
    val nodeColor = if (isDone) Color(0xFF10B981) else categoryColor

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val centerX = 68.dp.toPx() + 13.dp.toPx()
                val nodeY = 18.dp.toPx()
                if (!isLastInGroup) {
                    drawLine(
                        color = railColor,
                        start = Offset(centerX, nodeY + 6.dp.toPx()),
                        end = Offset(centerX, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                }
                drawCircle(
                    color = nodeColor.copy(alpha = 0.2f),
                    radius = 9.dp.toPx(),
                    center = Offset(centerX, nodeY)
                )
                drawCircle(
                    color = nodeColor,
                    radius = 5.dp.toPx(),
                    center = Offset(centerX, nodeY)
                )
            }
            .testTag("timeline_task_${task.id}"),
        verticalAlignment = Alignment.Top
    ) {
        // Left: Exact Time Column
        Column(
            modifier = Modifier
                .width(68.dp)
                .padding(top = 10.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                color = if (isDone) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary
            )
            Text(
                text = timeCaption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Middle: Single-pass spacer for timeline rail drawn via drawBehind
        Spacer(modifier = Modifier.width(26.dp))

        // Right: Task Content Card
        Surface(
            color = if (isDone) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            },
            shape = RoundedCornerShape(16.dp),
            tonalElevation = if (isDone) 1.dp else 2.dp,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleDone,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("timeline_toggle_${task.id}")
                    ) {
                        Icon(
                            imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (isDone) "Reopen task" else "Mark task done",
                            tint = if (isDone) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (onEditCategoryTags != null) {
                        IconButton(
                            onClick = onEditCategoryTags,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Label,
                                contentDescription = "Edit category and tags",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategoryBadgePill(category = task.category, color = categoryColor)
                    if (isDone) {
                        Surface(
                            color = Color(0xFF10B981).copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "DONE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF059669),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Text(
                            text = task.priority,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val tags = remember(task.tagsCsv) { task.parsedTags() }
                if (tags.isNotEmpty()) {
                    TaskTagsStrip(tags = tags, onTagClick = onTagClick)
                }
            }
        }
    }
}

@Composable
fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, colorHex: Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedColor by remember { mutableLongStateOf(DefaultTaskCategories.customColorOptions.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Task Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category name (e.g. Fitness, Client)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_category_name")
                )
                Text("Accent Color", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DefaultTaskCategories.customColorOptions.forEach { hex ->
                        val isSelected = selectedColor == hex
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else Modifier
                                )
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected color",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), selectedColor) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("dialog_category_save")
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EditTaskCategoryTagsDialog(
    task: TaskEntity,
    categories: List<TaskCategoryEntity>,
    existingTags: List<TaskTagEntity>,
    onDismiss: () -> Unit,
    onSave: (category: String, tags: List<String>) -> Unit
) {
    var selectedCategory by remember(task.id) { mutableStateOf(task.category) }
    var tagsInput by remember(task.id) { mutableStateOf(task.tagsCsv) }
    val allCategories = if (categories.isEmpty()) DefaultTaskCategories.presets else categories

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Category & Tags") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allCategories.forEach { cat ->
                        val isSelected = selectedCategory.equals(cat.name, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = cat.name },
                            label = { Text(cat.name) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(cat.colorHex))
                                )
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = tagsInput,
                    onValueChange = { tagsInput = it },
                    label = { Text("Tags (comma separated)") },
                    placeholder = { Text("urgent, deep-work, review") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_edit_task_tags")
                )
                if (existingTags.isNotEmpty()) {
                    Text("Quick-add existing tags", style = MaterialTheme.typography.labelSmall)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val currentList = tagsInput.split(",").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }
                        existingTags.take(12).forEach { tagEntity ->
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = tagsInput.split(",")
                        .map { it.trim().removePrefix("#") }
                        .filter { it.isNotBlank() }
                    onSave(selectedCategory, parsed)
                },
                modifier = Modifier.testTag("dialog_edit_meta_save")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
