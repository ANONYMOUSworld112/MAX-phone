package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.AutoMode
import com.example.data.history.IntentSummary
import com.example.data.local.ConversationTurnEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.NoteEntity
import com.example.data.local.UserMemoryEntity
import com.example.data.local.VocabularyEntity
import com.example.data.repository.formatShortTime
import com.example.ui.DuplicateIdeaPrompt
import com.example.ui.LearningUiState
import kotlin.math.roundToInt

private val ideaStatuses = listOf("NEW", "TRIAGING", "APPROVED", "PLANNED", "DONE", "REJECTED")
private val memoryCategories = listOf("PREFERENCE", "HABIT", "GOAL", "STYLE", "CONTEXT")

@Composable
fun VaultScreen(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    memories: List<UserMemoryEntity>,
    conversationTurns: List<ConversationTurnEntity>,
    intentSummaries: List<IntentSummary> = emptyList(),
    isCloudSynced: Boolean = false,
    learningState: LearningUiState,
    ideas: List<IdeaEntity>,
    notes: List<NoteEntity>,
    vocabulary: List<VocabularyEntity>,
    searchQuery: String,
    duplicatePrompt: DuplicateIdeaPrompt?,
    onSearchQueryChange: (String) -> Unit,
    onReflectNow: () -> Unit,
    onAddMemory: (category: String, fact: String) -> Unit,
    onToggleMemoryPinned: (String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onClearIntentHistory: () -> Unit = {},
    onAddIdea: (title: String, desc: String, module: String, category: String, priority: String) -> Unit,
    onUpdateIdeaStatus: (String, String) -> Unit,
    onDeleteIdea: (String) -> Unit,
    onConfirmDuplicateDecision: (linkToExisting: Boolean) -> Unit,
    onDismissDuplicatePrompt: () -> Unit,
    onAddNote: (title: String, body: String, tagsCsv: String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAddVocabulary: (alias: String, canonical: String, category: String) -> Unit,
    onDeleteVocabulary: (String) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val tabsRowState = rememberLazyListState()
    val ideasListState = rememberLazyListState()
    val notesListState = rememberLazyListState()
    val vocabListState = rememberLazyListState()

    val q = remember(searchQuery) { searchQuery.trim().lowercase() }
    val filteredMemories = remember(memories, q) {
        if (q.isBlank()) memories else memories.filter {
            it.fact.lowercase().contains(q) || it.category.lowercase().contains(q) || it.evidenceSummary.lowercase().contains(q)
        }
    }
    val filteredTurns = remember(conversationTurns, q) {
        if (q.isBlank()) conversationTurns else conversationTurns.filter {
            it.text.lowercase().contains(q) || it.speaker.lowercase().contains(q)
        }
    }
    val filteredIntents = remember(intentSummaries, q) {
        if (q.isBlank()) intentSummaries else intentSummaries.filter {
            it.summary.lowercase().contains(q) ||
                it.intentLabel.lowercase().contains(q) ||
                it.userUtterance.lowercase().contains(q) ||
                it.toolName.lowercase().contains(q)
        }
    }
    val filteredIdeas = remember(ideas, q) {
        if (q.isBlank()) ideas else ideas.filter {
            it.title.lowercase().contains(q) || it.description.lowercase().contains(q) || it.module.lowercase().contains(q)
        }
    }
    val filteredNotes = remember(notes, q) {
        if (q.isBlank()) notes else notes.filter {
            it.title.lowercase().contains(q) || it.body.lowercase().contains(q) || it.tagsCsv.lowercase().contains(q)
        }
    }
    val filteredVocab = remember(vocabulary, q) {
        if (q.isBlank()) vocabulary else vocabulary.filter {
            it.alias.lowercase().contains(q) || it.canonicalValue.lowercase().contains(q)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_search_input"),
                placeholder = { Text("Search AI memories, history, ideas, notes, or vocab...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )

            LazyRow(
                state = tabsRowState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "vault_tab_memory", contentType = "vault_tab_chip") {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { onSelectTab(0) },
                        label = { Text("AI Memory (${filteredMemories.size})") },
                        leadingIcon = { Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("vault_tab_memory")
                    )
                }
                item(key = "vault_tab_ideas", contentType = "vault_tab_chip") {
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { onSelectTab(1) },
                        label = { Text("Ideas (${filteredIdeas.size})") },
                        leadingIcon = { Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("vault_tab_ideas")
                    )
                }
                item(key = "vault_tab_notes", contentType = "vault_tab_chip") {
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { onSelectTab(2) },
                        label = { Text("Notes (${filteredNotes.size})") },
                        leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("vault_tab_notes")
                    )
                }
                item(key = "vault_tab_vocab", contentType = "vault_tab_chip") {
                    FilterChip(
                        selected = selectedTab == 3,
                        onClick = { onSelectTab(3) },
                        label = { Text("Vocab (${filteredVocab.size})") },
                        leadingIcon = { Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("vault_tab_vocab")
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    AdaptiveMemorySubTab(
                        memories = filteredMemories,
                        turns = filteredTurns,
                        intentSummaries = filteredIntents,
                        isCloudSynced = isCloudSynced,
                        learningState = learningState,
                        onReflectNow = onReflectNow,
                        onTogglePin = onToggleMemoryPinned,
                        onDeleteMemory = onDeleteMemory,
                        onClearHistory = onClearHistory,
                        onClearIntentHistory = onClearIntentHistory,
                        modifier = Modifier.weight(1f)
                    )
                }

                1 -> {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Human-approval gate active: Ideas are never auto-shipped or silently deleted.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    LazyColumn(
                        state = ideasListState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filteredIdeas.isEmpty()) {
                            item(key = "ideas_empty_state", contentType = "empty_state") {
                                OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "No ideas logged yet. Capture feature sparks, product improvements, or study projects here.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            }
                        } else {
                            items(
                                items = filteredIdeas,
                                key = { it.id },
                                contentType = { "idea_card" }
                            ) { idea ->
                                IdeaCard(
                                    idea = idea,
                                    onStatusChange = { onUpdateIdeaStatus(idea.id, it) },
                                    onDelete = { onDeleteIdea(idea.id) }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        state = notesListState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filteredNotes.isEmpty()) {
                            item(key = "notes_empty_state", contentType = "empty_state") {
                                OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "Your local memory vault is empty. Tap + to save a tagged note.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            }
                        } else {
                            items(
                                items = filteredNotes,
                                key = { it.id },
                                contentType = { "note_card" }
                            ) { note ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = note.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note")
                                            }
                                        }
                                        if (note.body.isNotBlank()) {
                                            Text(
                                                text = note.body,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = buildString {
                                                if (note.tagsCsv.isNotBlank()) append("Tags: ${note.tagsCsv} • ")
                                                append(formatShortTime(note.updatedAtUtc))
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = vocabListState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filteredVocab.isEmpty()) {
                            item(key = "vocab_empty_state", contentType = "empty_state") {
                                OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "Teach MAX personal shorthand (e.g., \"DBMS\" → \"Database Management Systems\" or \"Amma\" → \"Mom\") to boost command accuracy.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            }
                        } else {
                            items(
                                items = filteredVocab,
                                key = { it.id },
                                contentType = { "vocab_row" }
                            ) { entry ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${entry.alias} → ${entry.canonicalValue}", style = MaterialTheme.typography.titleSmall)
                                            Text(entry.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { onDeleteVocabulary(entry.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete vocabulary entry")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("vault_fab_add")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add item to vault")
        }
    }

    if (showAddDialog) {
        when (selectedTab) {
            0 -> AddMemoryDialog(
                onDismiss = { showAddDialog = false },
                onSave = { category, fact ->
                    onAddMemory(category, fact)
                    showAddDialog = false
                }
            )
            1 -> AddIdeaDialog(
                onDismiss = { showAddDialog = false },
                onSave = { title, desc, module, cat, prio ->
                    onAddIdea(title, desc, module, cat, prio)
                    showAddDialog = false
                }
            )
            2 -> AddNoteDialog(
                onDismiss = { showAddDialog = false },
                onSave = { title, body, tags ->
                    onAddNote(title, body, tags)
                    showAddDialog = false
                }
            )
            else -> AddVocabDialog(
                onDismiss = { showAddDialog = false },
                onSave = { alias, canonical, cat ->
                    onAddVocabulary(alias, canonical, cat)
                    showAddDialog = false
                }
            )
        }
    }

    if (duplicatePrompt != null) {
        AlertDialog(
            onDismissRequest = onDismissDuplicatePrompt,
            title = { Text("Similar Idea Detected") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your new idea \"${duplicatePrompt.proposedTitle}\" looks similar to an existing idea:")
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(duplicatePrompt.existingIdea.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Status: ${duplicatePrompt.existingIdea.status}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text("MAX never silently discards ideas. How would you like to save it?", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = { onConfirmDuplicateDecision(true) }) {
                    Text("Save & Link")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onConfirmDuplicateDecision(false) }) {
                        Text("Save Separately")
                    }
                    TextButton(onClick = onDismissDuplicatePrompt) { Text("Cancel") }
                }
            }
        )
    }
}

@Composable
private fun AdaptiveMemorySubTab(
    memories: List<UserMemoryEntity>,
    turns: List<ConversationTurnEntity>,
    intentSummaries: List<IntentSummary>,
    isCloudSynced: Boolean,
    learningState: LearningUiState,
    onReflectNow: () -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onClearIntentHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    var visibleIntentLimit by remember { mutableIntStateOf(15) }
    var visibleTurnLimit by remember { mutableIntStateOf(25) }

    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 3
        }
    }

    LaunchedEffect(shouldLoadMore, intentSummaries.size, turns.size) {
        if (shouldLoadMore) {
            if (visibleIntentLimit < intentSummaries.size) {
                visibleIntentLimit = (visibleIntentLimit + 15).coerceAtMost(intentSummaries.size)
            }
            if (visibleTurnLimit < turns.size) {
                visibleTurnLimit = (visibleTurnLimit + 25).coerceAtMost(turns.size)
            }
        }
    }

    val displayedIntents = remember(intentSummaries, visibleIntentLimit) {
        intentSummaries.take(visibleIntentLimit)
    }
    val displayedTurns = remember(turns, visibleTurnLimit) {
        turns.take(visibleTurnLimit)
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "adaptive_brain_banner", contentType = "brain_banner") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Self-Improving Personal Memory",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${memories.size} insights • ${intentSummaries.size} intent contexts • ${turns.size} turns",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }

                    Text(
                        text = learningState.lastSummary
                            ?: "MAX automatically learns your preferences, routines, goals, and recent intent summaries—feeding them into Gemini Live, follow-up commands, and web search. Pin or clear anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onReflectNow,
                            enabled = !learningState.isLearning && (turns.isNotEmpty() || intentSummaries.isNotEmpty()),
                            modifier = Modifier.testTag("memory_reflect_now_button")
                        ) {
                            if (learningState.isLearning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Learning...")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reflect & Improve Now")
                            }
                        }
                    }
                }
            }
        }

        item(key = "learned_insights_header", contentType = "section_header") {
            Text(
                text = "What MAX Has Learned About You",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (memories.isEmpty()) {
            item(key = "empty_memories", contentType = "empty_state") {
                OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No learned insights yet. Have a Gemini Live chat or send a few commands, then tap \"Reflect & Improve Now\"—or tap + to teach MAX a preference directly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(
                items = memories,
                key = { it.id },
                contentType = { "memory_insight_card" }
            ) { mem ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(16.dp),
                    border = if (mem.pinned) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) else null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = mem.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Seen ${mem.reinforcementCount}x • ${(mem.confidence * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onTogglePin(mem.id) },
                                modifier = Modifier.testTag("pin_memory_${mem.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.PushPin,
                                    contentDescription = if (mem.pinned) "Unpin memory" else "Pin memory",
                                    tint = if (mem.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeleteMemory(mem.id) },
                                modifier = Modifier.testTag("forget_memory_${mem.id}")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Forget insight")
                            }
                        }

                        Text(
                            text = mem.fact,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        if (mem.evidenceSummary.isNotBlank()) {
                            Text(
                                text = "${mem.evidenceSummary} • ${formatShortTime(mem.updatedAtUtc)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item(key = "intent_history_header", contentType = "section_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Rounded.AutoMode,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Recent Intent Context (${intentSummaries.size})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (isCloudSynced) {
                                "Persisted in DataStore + Firestore for Gemini follow-ups"
                            } else {
                                "Persisted in local DataStore for Gemini follow-ups"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (intentSummaries.isNotEmpty()) {
                    TextButton(
                        onClick = onClearIntentHistory,
                        modifier = Modifier.testTag("memory_clear_intent_history_button")
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        if (displayedIntents.isEmpty()) {
            item(key = "empty_intent_history", contentType = "empty_state") {
                OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Recent command, voice, and search intent summaries will appear here so MAX accurately understands follow-ups like \"make that 8 PM\" or \"save that as a note\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = displayedIntents,
                key = { "intent_${it.id}" },
                contentType = { "intent_summary_row" }
            ) { intent ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = intent.intentLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "${intent.status.lowercase().replaceFirstChar { it.uppercase() }} • ${intent.source.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatShortTime(intent.timestampUtc),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = intent.summary,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (intent.userUtterance.isNotBlank()) {
                            Text(
                                text = "\"${intent.userUtterance.take(120)}\"",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item(key = "conversation_history_header", contentType = "section_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Saved Conversation History (${turns.size})",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                if (turns.isNotEmpty()) {
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier.testTag("clear_conversation_history_button")
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        if (displayedTurns.isEmpty()) {
            item(key = "empty_history", contentType = "empty_state") {
                OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Your Live voice, text command, and web search turns appear here so MAX can understand your context over time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                items = displayedTurns,
                key = { it.id },
                contentType = { "conversation_turn_row" }
            ) { turn ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${if (turn.speaker == "USER") "You" else "MAX"} • ${turn.source.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (turn.speaker == "USER") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = formatShortTime(turn.createdAtUtc),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = turn.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddMemoryDialog(
    onDismiss: () -> Unit,
    onSave: (category: String, fact: String) -> Unit
) {
    var category by remember { mutableStateOf("PREFERENCE") }
    var fact by remember { mutableStateOf("") }
    val categoryRowState = rememberLazyListState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Teach MAX About You") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fact,
                    onValueChange = { fact = it },
                    label = { Text("What should MAX remember?") },
                    placeholder = { Text("e.g., Keep replies concise and use Hinglish in the evening") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(
                    state = categoryRowState,
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = memoryCategories,
                        key = { "mem_cat_$it" },
                        contentType = { "memory_category_chip" }
                    ) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(category, fact) }, enabled = fact.trim().length >= 3) {
                Text("Remember")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun IdeaCard(
    idea: IdeaEntity,
    onStatusChange: (String) -> Unit,
    onDelete: () -> Unit
) {
    val statusRowState = rememberLazyListState()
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
                Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(idea.title, style = MaterialTheme.typography.titleSmall)
                    val dupNote = if (idea.linkedDuplicateId != null) " • Linked duplicate" else ""
                    Text(
                        text = "${idea.module} • ${idea.category} • ${idea.priority}$dupNote",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete idea")
                }
            }
            if (idea.description.isNotBlank()) {
                Text(idea.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyRow(
                state = statusRowState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = ideaStatuses,
                    key = { "idea_status_${idea.id}_$it" },
                    contentType = { "idea_status_chip" }
                ) { st ->
                    FilterChip(
                        selected = idea.status == st,
                        onClick = { onStatusChange(st) },
                        label = { Text(st) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddIdeaDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, desc: String, module: String, cat: String, prio: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var module by remember { mutableStateOf("MAX Core") }
    var prio by remember { mutableStateOf("NORMAL") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log New Idea") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Idea title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = module, onValueChange = { module = it }, label = { Text("Module / Area") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LOW", "NORMAL", "HIGH").forEach { p ->
                        FilterChip(selected = prio == p, onClick = { prio = p }, label = { Text(p) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, desc, module, "Feature", prio) }, enabled = title.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddNoteDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, body: String, tagsCsv: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Content") }, maxLines = 4, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, body, tags) }, enabled = title.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddVocabDialog(
    onDismiss: () -> Unit,
    onSave: (alias: String, canonical: String, category: String) -> Unit
) {
    var alias by remember { mutableStateOf("") }
    var canonical by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Acronym") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Personal Vocabulary") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = alias, onValueChange = { alias = it }, label = { Text("Alias (e.g., DBMS)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = canonical, onValueChange = { canonical = it }, label = { Text("Meaning (e.g., Database Systems)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Person", "Project", "Acronym", "Place").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(alias, canonical, category) }, enabled = alias.isNotBlank() && canonical.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
