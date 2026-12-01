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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.history.IntentSummary
import com.example.data.local.ConversationTurnEntity
import com.example.data.local.IdeaEntity
import com.example.data.local.NoteEntity
import com.example.data.local.UserMemoryEntity
import com.example.data.local.VocabularyEntity
import com.example.data.repository.formatShortTime
import com.example.ui.DuplicateIdeaPrompt
import com.example.ui.LearningUiState
import com.example.ui.components.rememberSmoothFlingBehavior
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val ideaStatuses = listOf("NEW", "TRIAGING", "APPROVED", "PLANNED", "DONE", "REJECTED")
private val memoryCategories = listOf("PREFERENCE", "HABIT", "GOAL", "STYLE", "CONTEXT")

@Immutable
private data class VaultFilteredSnapshot(
    val filteredMemories: List<UserMemoryEntity>,
    val filteredIdeas: List<IdeaEntity>,
    val filteredNotes: List<NoteEntity>,
    val filteredVocab: List<VocabularyEntity>,
    val filteredTurns: List<ConversationTurnEntity>,
    val filteredIntents: List<IntentSummary>
)

private fun computeVaultFilteredSnapshot(
    memories: List<UserMemoryEntity>,
    ideas: List<IdeaEntity>,
    notes: List<NoteEntity>,
    vocabulary: List<VocabularyEntity>,
    conversationTurns: List<ConversationTurnEntity>,
    intentSummaries: List<IntentSummary>,
    memoryQuery: String,
    ideaQuery: String,
    noteQuery: String,
    vocabQuery: String
): VaultFilteredSnapshot {
    val filteredMemories = if (memoryQuery.isEmpty()) memories else memories.filter {
        it.fact.contains(memoryQuery, ignoreCase = true) ||
            it.category.contains(memoryQuery, ignoreCase = true) ||
            it.evidenceSummary.contains(memoryQuery, ignoreCase = true)
    }
    val filteredIdeas = if (ideaQuery.isEmpty()) ideas else ideas.filter {
        it.title.contains(ideaQuery, ignoreCase = true) ||
            it.description.contains(ideaQuery, ignoreCase = true) ||
            it.module.contains(ideaQuery, ignoreCase = true)
    }
    val filteredNotes = if (noteQuery.isEmpty()) notes else notes.filter {
        it.title.contains(noteQuery, ignoreCase = true) ||
            it.body.contains(noteQuery, ignoreCase = true) ||
            it.tagsCsv.contains(noteQuery, ignoreCase = true)
    }
    val filteredVocab = if (vocabQuery.isEmpty()) vocabulary else vocabulary.filter {
        it.alias.contains(vocabQuery, ignoreCase = true) ||
            it.canonicalValue.contains(vocabQuery, ignoreCase = true)
    }
    val filteredTurns = if (memoryQuery.isEmpty()) conversationTurns else conversationTurns.filter {
        it.text.contains(memoryQuery, ignoreCase = true) || it.speaker.contains(memoryQuery, ignoreCase = true)
    }
    val filteredIntents = if (memoryQuery.isEmpty()) intentSummaries else intentSummaries.filter {
        it.summary.contains(memoryQuery, ignoreCase = true) ||
            it.intentLabel.contains(memoryQuery, ignoreCase = true) ||
            it.userUtterance.contains(memoryQuery, ignoreCase = true) ||
            it.toolName.contains(memoryQuery, ignoreCase = true)
    }
    return VaultFilteredSnapshot(
        filteredMemories = filteredMemories,
        filteredIdeas = filteredIdeas,
        filteredNotes = filteredNotes,
        filteredVocab = filteredVocab,
        filteredTurns = filteredTurns,
        filteredIntents = filteredIntents
    )
}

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
    onDeleteVocabulary: (String) -> Unit,
    onEditMemory: (id: String, category: String, fact: String) -> Unit = { _, _, _ -> }
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<UserMemoryEntity?>(null) }
    var searchAllSections by remember { mutableStateOf(false) }
    var debouncedQuery by remember { mutableStateOf(searchQuery.trim()) }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            kotlinx.coroutines.delay(200L)
            debouncedQuery = searchQuery.trim()
        }
    }

    val q = debouncedQuery
    val memoryQuery = if (searchAllSections || selectedTab == 0) q else ""
    val ideaQuery = if (searchAllSections || selectedTab == 1) q else ""
    val noteQuery = if (searchAllSections || selectedTab == 2) q else ""
    val vocabQuery = if (searchAllSections || selectedTab == 3) q else ""

    val initialVaultSnapshot = remember {
        computeVaultFilteredSnapshot(
            memories = memories,
            ideas = ideas,
            notes = notes,
            vocabulary = vocabulary,
            conversationTurns = conversationTurns,
            intentSummaries = intentSummaries,
            memoryQuery = memoryQuery,
            ideaQuery = ideaQuery,
            noteQuery = noteQuery,
            vocabQuery = vocabQuery
        )
    }
    val vaultSnapshot by produceState(
        initialValue = initialVaultSnapshot,
        memories,
        ideas,
        notes,
        vocabulary,
        conversationTurns,
        intentSummaries,
        memoryQuery,
        ideaQuery,
        noteQuery,
        vocabQuery
    ) {
        value = withContext(Dispatchers.Default) {
            computeVaultFilteredSnapshot(
                memories = memories,
                ideas = ideas,
                notes = notes,
                vocabulary = vocabulary,
                conversationTurns = conversationTurns,
                intentSummaries = intentSummaries,
                memoryQuery = memoryQuery,
                ideaQuery = ideaQuery,
                noteQuery = noteQuery,
                vocabQuery = vocabQuery
            )
        }
    }

    val filteredMemories = vaultSnapshot.filteredMemories
    val filteredIdeas = vaultSnapshot.filteredIdeas
    val filteredNotes = vaultSnapshot.filteredNotes
    val filteredVocab = vaultSnapshot.filteredVocab
    val filteredTurns = vaultSnapshot.filteredTurns
    val filteredIntents = vaultSnapshot.filteredIntents

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF141313))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Obsidian Vault Greeting & E2E Encryption Header (code_fd4681a9.html)
            ObsidianVaultHeaderBar(isCloudSynced = isCloudSynced)

            VaultSearchBar(
                searchQuery = searchQuery,
                searchAllSections = searchAllSections,
                onSearchQueryChange = onSearchQueryChange,
                onToggleSearchScope = { searchAllSections = it }
            )

            VaultTabsRow(
                selectedTab = selectedTab,
                memoryCount = filteredMemories.size,
                ideaCount = filteredIdeas.size,
                noteCount = filteredNotes.size,
                vocabCount = filteredVocab.size,
                onSelectTab = onSelectTab
            )

            when (selectedTab) {
                0 -> {
                    AdaptiveMemorySubTab(
                        memories = filteredMemories,
                        turns = filteredTurns,
                        intentSummaries = filteredIntents,
                        isCloudSynced = isCloudSynced,
                        learningState = learningState,
                        onReflectNow = onReflectNow,
                        onEditMemory = { editingMemory = it },
                        onTogglePin = onToggleMemoryPinned,
                        onDeleteMemory = onDeleteMemory,
                        onClearHistory = onClearHistory,
                        onClearIntentHistory = onClearIntentHistory,
                        modifier = Modifier.weight(1f)
                    )
                }

                1 -> {
                    VaultIdeasSubTab(
                        filteredIdeas = filteredIdeas,
                        onUpdateIdeaStatus = onUpdateIdeaStatus,
                        onDeleteIdea = onDeleteIdea
                    )
                }

                2 -> {
                    VaultNotesSubTab(
                        filteredNotes = filteredNotes,
                        onDeleteNote = onDeleteNote,
                        modifier = Modifier.weight(1f)
                    )
                }

                else -> {
                    VaultVocabSubTab(
                        filteredVocab = filteredVocab,
                        onDeleteVocabulary = onDeleteVocabulary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = Color(0xFFC9C6C2),
            contentColor = Color(0xFF31302E),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("vault_fab_add")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add item to vault")
        }
    }

    if (showAddDialog) {
        VaultAddDialogHost(
            selectedTab = selectedTab,
            onDismiss = { showAddDialog = false },
            onAddMemory = onAddMemory,
            onAddIdea = onAddIdea,
            onAddNote = onAddNote,
            onAddVocabulary = onAddVocabulary
        )
    }

    if (duplicatePrompt != null) {
        VaultDuplicateIdeaDialog(
            duplicatePrompt = duplicatePrompt,
            onConfirmDuplicateDecision = onConfirmDuplicateDecision,
            onDismissDuplicatePrompt = onDismissDuplicatePrompt
        )
    }

    val memToEdit = editingMemory
    if (memToEdit != null) {
        EditMemoryDialog(
            memory = memToEdit,
            onDismiss = { editingMemory = null },
            onSave = { newCategory, newFact ->
                onEditMemory(memToEdit.id, newCategory, newFact)
                editingMemory = null
            }
        )
    }
}

@Composable
private fun ObsidianVaultHeaderBar(isCloudSynced: Boolean) {
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.28f)),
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box {
                    Surface(
                        color = Color(0xFF2B2A2A),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color(0xFF484740)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.Person,
                                contentDescription = null,
                                tint = Color(0xFFC9C6C2),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .align(Alignment.BottomEnd)
                            .clip(CircleShape)
                            .background(Color(0xFFC9C6C2))
                    )
                }
                Column {
                    Text(
                        text = "OBSIDIAN VAULT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color(0xFFC9C6BE).copy(alpha = 0.78f)
                    )
                    Text(
                        text = "Memory & Knowledge Vault",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFE6E1E1)
                    )
                }
            }

            Surface(
                color = Color(0xFF2B2A2A),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = Color(0xFFC9C6C2),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isCloudSynced) "E2E Encrypted • Synced" else "E2E Encrypted",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = Color(0xFFC9C6C2),
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultSearchBar(
    searchQuery: String,
    searchAllSections: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onToggleSearchScope: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vault_search_input"),
            placeholder = { Text("Search memories, ideas, notes & vocabulary...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(999.dp)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Scope:",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFC9C6BE)
            )
            FilterChip(
                selected = !searchAllSections,
                onClick = { onToggleSearchScope(false) },
                label = { Text("Current Section") },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("vault_scope_section")
            )
            FilterChip(
                selected = searchAllSections,
                onClick = { onToggleSearchScope(true) },
                label = { Text("Everything") },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("vault_scope_global")
            )
        }
    }
}

@Composable
private fun VaultTabsRow(
    selectedTab: Int,
    memoryCount: Int,
    ideaCount: Int,
    noteCount: Int,
    vocabCount: Int,
    onSelectTab: (Int) -> Unit
) {
    val tabsRowState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    LazyRow(
        state = tabsRowState,
        flingBehavior = smoothFling,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "vault_tab_memory", contentType = "vault_tab_chip") {
            FilterChip(
                selected = selectedTab == 0,
                onClick = { onSelectTab(0) },
                label = { Text("AI Memory ($memoryCount)") },
                leadingIcon = { Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(18.dp)) },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("vault_tab_memory")
            )
        }
        item(key = "vault_tab_ideas", contentType = "vault_tab_chip") {
            FilterChip(
                selected = selectedTab == 1,
                onClick = { onSelectTab(1) },
                label = { Text("Ideas ($ideaCount)") },
                leadingIcon = { Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp)) },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("vault_tab_ideas")
            )
        }
        item(key = "vault_tab_notes", contentType = "vault_tab_chip") {
            FilterChip(
                selected = selectedTab == 2,
                onClick = { onSelectTab(2) },
                label = { Text("Notes ($noteCount)") },
                leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp)) },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("vault_tab_notes")
            )
        }
        item(key = "vault_tab_vocab", contentType = "vault_tab_chip") {
            FilterChip(
                selected = selectedTab == 3,
                onClick = { onSelectTab(3) },
                label = { Text("Vocab ($vocabCount)") },
                leadingIcon = { Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(18.dp)) },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.testTag("vault_tab_vocab")
            )
        }
    }
}

@Composable
private fun ColumnScope.VaultIdeasSubTab(
    filteredIdeas: List<IdeaEntity>,
    onUpdateIdeaStatus: (String, String) -> Unit,
    onDeleteIdea: (String) -> Unit
) {
    val ideasListState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f))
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
                tint = Color(0xFFC9C6C2),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Human-approval gate active: Ideas are never auto-shipped or silently deleted.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFC9C6BE)
            )
        }
    }

    LazyColumn(
        state = ideasListState,
        flingBehavior = smoothFling,
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (filteredIdeas.isEmpty()) {
            item(key = "ideas_empty_state", contentType = "empty_state") {
                Surface(
                    color = Color(0xFF1D1B1B),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No ideas logged yet. Capture feature sparks, product improvements, or study projects here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFC9C6BE),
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

@Composable
private fun VaultNotesSubTab(
    filteredNotes: List<NoteEntity>,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val notesListState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    LazyColumn(
        state = notesListState,
        flingBehavior = smoothFling,
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (filteredNotes.isEmpty()) {
            item(key = "notes_empty_state", contentType = "empty_state") {
                Surface(
                    color = Color(0xFF1D1B1B),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Your local memory vault is empty. Tap + to save a tagged note.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFC9C6BE),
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
                VaultNoteCard(
                    note = note,
                    onDelete = { onDeleteNote(note.id) }
                )
            }
        }
    }
}

@Composable
private fun VaultNoteCard(
    note: NoteEntity,
    onDelete: () -> Unit
) {
    val footerText = remember(note.tagsCsv, note.updatedAtUtc) {
        buildString {
            if (note.tagsCsv.isNotBlank()) append("Tags: ${note.tagsCsv} • ")
            append(formatShortTime(note.updatedAtUtc))
        }
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.28f))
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
                    color = Color(0xFFE6E1E1),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note", tint = Color(0xFFC9C6BE))
                }
            }
            if (note.body.isNotBlank()) {
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFC9C6BE)
                )
            }
            Text(
                text = footerText,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFC9C6C2)
            )
        }
    }
}

@Composable
private fun VaultVocabSubTab(
    filteredVocab: List<VocabularyEntity>,
    onDeleteVocabulary: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val vocabListState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    LazyColumn(
        state = vocabListState,
        flingBehavior = smoothFling,
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (filteredVocab.isEmpty()) {
            item(key = "vocab_empty_state", contentType = "empty_state") {
                Surface(
                    color = Color(0xFF1D1B1B),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Teach MAX personal shorthand (e.g., \"DBMS\" → \"Database Management Systems\" or \"Amma\" → \"Mom\") to boost command accuracy.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFC9C6BE),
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
                VaultVocabRow(
                    entry = entry,
                    onDelete = { onDeleteVocabulary(entry.id) }
                )
            }
        }
    }
}

@Composable
private fun VaultVocabRow(
    entry: VocabularyEntity,
    onDelete: () -> Unit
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${entry.alias} → ${entry.canonicalValue}", style = MaterialTheme.typography.titleSmall, color = Color(0xFFE6E1E1))
                Text(entry.category, style = MaterialTheme.typography.labelSmall, color = Color(0xFFC9C6BE))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete vocabulary entry", tint = Color(0xFFC9C6BE))
            }
        }
    }
}

@Composable
private fun VaultAddDialogHost(
    selectedTab: Int,
    onDismiss: () -> Unit,
    onAddMemory: (category: String, fact: String) -> Unit,
    onAddIdea: (title: String, desc: String, module: String, category: String, priority: String) -> Unit,
    onAddNote: (title: String, body: String, tagsCsv: String) -> Unit,
    onAddVocabulary: (alias: String, canonical: String, category: String) -> Unit
) {
    when (selectedTab) {
        0 -> AddMemoryDialog(
            onDismiss = onDismiss,
            onSave = { category, fact ->
                onAddMemory(category, fact)
                onDismiss()
            }
        )
        1 -> AddIdeaDialog(
            onDismiss = onDismiss,
            onSave = { title, desc, module, cat, prio ->
                onAddIdea(title, desc, module, cat, prio)
                onDismiss()
            }
        )
        2 -> AddNoteDialog(
            onDismiss = onDismiss,
            onSave = { title, body, tags ->
                onAddNote(title, body, tags)
                onDismiss()
            }
        )
        else -> AddVocabDialog(
            onDismiss = onDismiss,
            onSave = { alias, canonical, cat ->
                onAddVocabulary(alias, canonical, cat)
                onDismiss()
            }
        )
    }
}

@Composable
private fun VaultDuplicateIdeaDialog(
    duplicatePrompt: DuplicateIdeaPrompt,
    onConfirmDuplicateDecision: (linkToExisting: Boolean) -> Unit,
    onDismissDuplicatePrompt: () -> Unit
) {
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

@Composable
private fun AdaptiveMemorySubTab(
    memories: List<UserMemoryEntity>,
    turns: List<ConversationTurnEntity>,
    intentSummaries: List<IntentSummary>,
    isCloudSynced: Boolean,
    learningState: LearningUiState,
    onReflectNow: () -> Unit,
    onEditMemory: (UserMemoryEntity) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onClearIntentHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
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
        flingBehavior = smoothFling,
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Active Memory & Conversation Log Hero Card (code_fd4681a9.html)
        item(key = "adaptive_brain_banner", contentType = "brain_banner") {
            AdaptiveBrainBannerCard(
                memoryCount = memories.size,
                intentCount = intentSummaries.size,
                turnCount = turns.size,
                learningState = learningState,
                onReflectNow = onReflectNow
            )
        }

        // 2. Conversational Memory Inspection Log Section Header
        item(key = "learned_insights_header", contentType = "section_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CONVERSATIONAL MEMORY LOG",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFFC9C6BE)
                )
                Text(
                    text = "What MAX Has Learned About You",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFC9C6C2)
                )
            }
        }

        if (memories.isEmpty()) {
            item(key = "empty_memories", contentType = "empty_state") {
                Surface(
                    color = Color(0xFF1D1B1B),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No learned insights yet. Have a Gemini Live chat or send a few commands, then tap \"Reflect & Improve Now\"—or tap + to teach MAX a preference directly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFC9C6BE),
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
                MemoryInsightCard(
                    mem = mem,
                    onEditMemory = { onEditMemory(mem) },
                    onTogglePin = { onTogglePin(mem.id) },
                    onDeleteMemory = { onDeleteMemory(mem.id) }
                )
            }
        }

        // 3. Autonomous Retention Policy Card (code_fd4681a9.html)
        item(key = "autonomous_retention_policy", contentType = "retention_policy") {
            AutonomousRetentionPolicyBanner(onPurgeHistory = onClearHistory)
        }

        // 4. Recent Intent Context
        item(key = "intent_history_header", contentType = "section_header") {
            IntentHistoryHeaderRow(
                intentCount = intentSummaries.size,
                isCloudSynced = isCloudSynced,
                onClearIntentHistory = onClearIntentHistory
            )
        }

        if (displayedIntents.isEmpty()) {
            item(key = "empty_intent_history", contentType = "empty_state") {
                Surface(
                    color = Color(0xFF1D1B1B),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Recent command, voice, and search intent summaries will appear here so MAX accurately understands follow-ups like \"make that 8 PM\" or \"save that as a note\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFC9C6BE),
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
                IntentSummaryRow(intent = intent)
            }
        }

        // 5. Saved Conversation History
        item(key = "conversation_history_header", contentType = "section_header") {
            ConversationHistoryHeaderRow(
                turnCount = turns.size,
                onClearHistory = onClearHistory
            )
        }

        if (displayedTurns.isEmpty()) {
            item(key = "empty_history", contentType = "empty_state") {
                Surface(
                    color = Color(0xFF1D1B1B),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Your Live voice, text command, and web search turns appear here so MAX can understand your context over time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFC9C6BE),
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
                ConversationTurnRow(turn = turn)
            }
        }
    }
}

@Composable
private fun AdaptiveBrainBannerCard(
    memoryCount: Int,
    intentCount: Int,
    turnCount: Int,
    learningState: LearningUiState,
    onReflectNow: () -> Unit
) {
    val estimatedTokens = remember(memoryCount, intentCount, turnCount) {
        (memoryCount * 42) + (intentCount * 28) + (turnCount * 36)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    Surface(
                        color = Color(0xFF2B2A2A),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.4f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.Psychology,
                                contentDescription = null,
                                tint = Color(0xFFC9C6C2),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Active Memory & Conversation Log",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE6E1E1)
                        )
                        Text(
                            text = "What MAX remembers about you • Gemini API synced",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFC9C6BE)
                        )
                    }
                }

                Surface(
                    color = Color(0xFF2B2A2A),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "Real-time",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color(0xFFC9C6C2),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Cognitive Footprint stats row from code_fd4681a9.html
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "COGNITIVE FOOTPRINT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.2.sp
                        ),
                        color = Color(0xFFC9C6BE).copy(alpha = 0.7f)
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "$memoryCount",
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE6E1E1)
                        )
                        Text(
                            text = "memories • $intentCount intents • $turnCount turns (~$estimatedTokens tokens)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFC9C6BE)
                        )
                    }
                }
            }

            Text(
                text = learningState.lastSummary
                    ?: "Review, pin, edit, or forget anything MAX has learned from your conversations anytime.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFC9C6BE)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onReflectNow,
                    enabled = !learningState.isLearning && (turnCount > 0 || intentCount > 0),
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFC9C6C2),
                        contentColor = Color(0xFF31302E)
                    ),
                    modifier = Modifier.testTag("memory_reflect_now_button")
                ) {
                    if (learningState.isLearning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF31302E)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Learning...", fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reflect & Improve Now", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AutonomousRetentionPolicyBanner(onPurgeHistory: () -> Unit) {
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = Color(0xFF0F0E0E),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color(0xFFC9C6BE),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Autonomous Retention Policy",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFE6E1E1),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Zero-knowledge local encryption active. Memories can be purged selectively or globally at any moment.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFC9C6BE).copy(alpha = 0.78f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoryInsightCard(
    mem: UserMemoryEntity,
    onEditMemory: () -> Unit,
    onTogglePin: () -> Unit,
    onDeleteMemory: () -> Unit
) {
    val statsLabel = remember(mem.reinforcementCount, mem.confidence) {
        "VERIFIED • Seen ${mem.reinforcementCount}x • ${(mem.confidence * 100).roundToInt()}%"
    }
    val evidenceLabel = remember(mem.evidenceSummary, mem.updatedAtUtc) {
        if (mem.evidenceSummary.isNotBlank()) {
            "${mem.evidenceSummary} • ${formatShortTime(mem.updatedAtUtc)}"
        } else {
            ""
        }
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (mem.pinned) Color(0xFFC9C6C2).copy(alpha = 0.55f) else Color(0xFF484740).copy(alpha = 0.3f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = Color(0xFF2B2A2A),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f))
                ) {
                    Text(
                        text = mem.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE6E1E1),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = statsLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color(0xFFC9C6C2),
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onEditMemory,
                    modifier = Modifier.testTag("edit_memory_${mem.id}")
                ) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Edit memory insight",
                        tint = Color(0xFFC9C6BE)
                    )
                }
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.testTag("pin_memory_${mem.id}")
                ) {
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = if (mem.pinned) "Unpin memory" else "Pin memory",
                        tint = if (mem.pinned) Color(0xFFC9C6C2) else Color(0xFFC9C6BE).copy(alpha = 0.65f)
                    )
                }
                IconButton(
                    onClick = onDeleteMemory,
                    modifier = Modifier.testTag("forget_memory_${mem.id}")
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Forget insight",
                        tint = Color(0xFFC9C6BE)
                    )
                }
            }

            Surface(
                color = Color(0xFF0F0E0E),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = mem.fact,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFE6E1E1)
                    )
                    if (evidenceLabel.isNotEmpty()) {
                        Text(
                            text = evidenceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFC9C6BE)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditMemoryDialog(
    memory: UserMemoryEntity,
    onDismiss: () -> Unit,
    onSave: (category: String, fact: String) -> Unit
) {
    var category by remember(memory.id) { mutableStateOf(memory.category) }
    var fact by remember(memory.id) { mutableStateOf(memory.fact) }
    val catRowState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit AI Memory Insight") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(
                    state = catRowState,
                    flingBehavior = smoothFling,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = memoryCategories,
                        key = { it }
                    ) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = fact,
                    onValueChange = { fact = it },
                    label = { Text("Memory Fact / Preference") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_memory_fact_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(category, fact.trim()) },
                enabled = fact.isNotBlank(),
                modifier = Modifier.testTag("edit_memory_save_button")
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun IntentHistoryHeaderRow(
    intentCount: Int,
    isCloudSynced: Boolean,
    onClearIntentHistory: () -> Unit
) {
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
                tint = Color(0xFFC9C6C2)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = "Recent Intent Context ($intentCount)",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFFE6E1E1)
                )
                Text(
                    text = if (isCloudSynced) {
                        "Persisted in DataStore + Firestore for Gemini follow-ups"
                    } else {
                        "Persisted in local DataStore for Gemini follow-ups"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFC9C6BE)
                )
            }
        }
        if (intentCount > 0) {
            TextButton(
                onClick = onClearIntentHistory,
                modifier = Modifier.testTag("memory_clear_intent_history_button")
            ) {
                Text("Clear", color = Color(0xFFC9C6C2))
            }
        }
    }
}

@Composable
private fun IntentSummaryRow(intent: IntentSummary) {
    val statusSourceText = remember(intent.status, intent.source) {
        "${intent.status.lowercase().replaceFirstChar { it.uppercase() }} • ${intent.source.uppercase()}"
    }
    val timeLabel = remember(intent.timestampUtc) { formatShortTime(intent.timestampUtc) }
    val utteranceSnippet = remember(intent.userUtterance) {
        if (intent.userUtterance.isNotBlank()) "\"${intent.userUtterance.take(120)}\"" else ""
    }
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.28f)),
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
                        color = Color(0xFF2B2A2A),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = intent.intentLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFC9C6C2),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = statusSourceText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFC9C6BE)
                    )
                }
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFC9C6BE)
                )
            }
            Text(
                text = intent.summary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = Color(0xFFE6E1E1)
            )
            if (utteranceSnippet.isNotEmpty()) {
                Text(
                    text = utteranceSnippet,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFC9C6BE)
                )
            }
        }
    }
}

@Composable
private fun ConversationHistoryHeaderRow(
    turnCount: Int,
    onClearHistory: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.History,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = Color(0xFFC9C6C2)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Saved Conversation History ($turnCount)",
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFFE6E1E1)
            )
        }
        if (turnCount > 0) {
            TextButton(
                onClick = onClearHistory,
                modifier = Modifier.testTag("clear_conversation_history_button")
            ) {
                Text("Clear", color = Color(0xFFC9C6C2))
            }
        }
    }
}

@Composable
private fun ConversationTurnRow(turn: ConversationTurnEntity) {
    val speakerLabel = remember(turn.speaker, turn.source) {
        "${if (turn.speaker == "USER") "You" else "MAX"} • ${turn.source.uppercase()}"
    }
    val timeLabel = remember(turn.createdAtUtc) { formatShortTime(turn.createdAtUtc) }

    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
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
                    text = speakerLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFC9C6C2),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFC9C6BE)
                )
            }
            Text(
                text = turn.text,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFE6E1E1)
            )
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
    val smoothFling = rememberSmoothFlingBehavior()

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
                    flingBehavior = smoothFling,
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
    val smoothFling = rememberSmoothFlingBehavior()
    val metaText = remember(idea.module, idea.category, idea.priority, idea.linkedDuplicateId) {
        val dupNote = if (idea.linkedDuplicateId != null) " • Linked duplicate" else ""
        "${idea.module} • ${idea.category} • ${idea.priority}$dupNote"
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = Color(0xFFC9C6C2))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(idea.title, style = MaterialTheme.typography.titleSmall, color = Color(0xFFE6E1E1))
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFC9C6BE)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete idea", tint = Color(0xFFC9C6BE))
                }
            }
            if (idea.description.isNotBlank()) {
                Text(idea.description, style = MaterialTheme.typography.bodySmall, color = Color(0xFFC9C6BE))
            }
            LazyRow(
                state = statusRowState,
                flingBehavior = smoothFling,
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
