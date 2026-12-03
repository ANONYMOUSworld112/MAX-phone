package com.example.ui.screens

import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ExpenseEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.ShoppingItemEntity
import com.example.data.repository.formatInr
import com.example.data.repository.formatShortTime
import com.example.platform.ContactCandidate
import com.example.ui.FocusTimerState
import com.example.ui.ImageStudioUiState
import com.example.ui.PomodoroPhase
import com.example.ui.WebSearchUiState
import com.example.ui.components.rememberSmoothFlingBehavior
import com.example.ui.theme.MonoFontFamily
import java.util.Calendar
import java.util.Locale

private val webSearchStarters = listOf(
    "Latest AI & Android news today",
    "Gold price in India today",
    "Upcoming Indian cricket matches",
    "Best study techniques backed by research"
)

private val imageCreateStarters = listOf(
    "A futuristic Obsidian Black and Soft Gold smartphone on a dark slate table, cinematic lighting",
    "Futuristic cyberpunk skyscraper in obsidian black and liquid gold ambient lighting, wet glass reflections",
    "Minimalist dark-luxe workspace desk with warm metallic stone accents, studio lighting",
    "Zen Kyoto garden at twilight with warm lantern reflections on dark stone water"
)

private val imageEditStarters = listOf(
    "Make this image cinematic with moody teal-and-gold color grade and anamorphic flare",
    "Change background to modern dark-luxe architectural office",
    "Apply Golden Hour Wet Mist warm dusk light filter",
    "Enhance studio lighting, specular metallic highlights, and crisp 4K Ultra detail"
)

@Composable
fun ToolsScreen(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    webSearchState: WebSearchUiState,
    imageStudioState: ImageStudioUiState,
    shoppingItems: List<ShoppingItemEntity>,
    expenses: List<ExpenseEntity>,
    focusState: FocusTimerState,
    focusSessions: List<FocusSessionEntity>,
    hasContactsPermission: Boolean,
    onAskGoogleSearch: (String) -> Unit,
    onClearWebSearch: () -> Unit,
    onSetImageMode: (String) -> Unit,
    onUpdateImagePrompt: (String) -> Unit,
    onUpdateImageCanvasPreset: (String) -> Unit = {},
    onPickImageForEdit: () -> Unit,
    onClearSourceImage: () -> Unit,
    onUseGeneratedAsEditSource: () -> Unit,
    onRunImageStudio: () -> Unit,
    onSaveGeneratedImage: () -> Unit = {},
    onAddShopping: (name: String, qty: String, category: String) -> Unit,
    onToggleShoppingBought: (String) -> Unit,
    onDeleteShopping: (String) -> Unit,
    onAddExpense: (amountInr: Double, category: String, merchant: String, note: String) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onSelectFocusDuration: (Int, String) -> Unit,
    onSelectPomodoroPhase: (PomodoroPhase) -> Unit = {},
    onUpdateFocusLabel: (String) -> Unit = {},
    onStartFocus: () -> Unit,
    onPauseFocus: () -> Unit,
    onResetFocus: () -> Unit,
    onCompleteFocusEarly: () -> Unit = {},
    onRequestContactsPermission: () -> Unit,
    onSearchContacts: (String) -> List<ContactCandidate>,
    onDialCandidate: (ContactCandidate) -> Unit,
    activeAiEngineLabel: String = "FIREBASE AI",
    onOpenSettings: () -> Unit = {}
) {
    var showAddShopping by remember { mutableStateOf(false) }
    var showAddExpense by remember { mutableStateOf(false) }
    val tabsRowState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF141313)),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val activeGroupIndex = when (selectedTab) {
                0, 1 -> 0 // Discover: Web Search, Image Studio
                2, 3, 4 -> 1 // Everyday: Shopping, Expenses, Focus Timer
                else -> 2 // Communication: Contacts & Dialer
            }

            // 3 Logical Tool Groups: Discover | Everyday | Communication (Obsidian pill group)
            Surface(
                color = Color(0xFF1D1B1B),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    listOf(
                        Triple(0, "Discover", "tools_group_discover"),
                        Triple(1, "Everyday", "tools_group_everyday"),
                        Triple(2, "Communication", "tools_group_communication")
                    ).forEach { (groupIdx, groupTitle, groupTag) ->
                        val isGroupSelected = activeGroupIndex == groupIdx
                        Surface(
                            onClick = {
                                when (groupIdx) {
                                    0 -> if (selectedTab !in 0..1) onSelectTab(0)
                                    1 -> if (selectedTab !in 2..4) onSelectTab(2)
                                    2 -> onSelectTab(5)
                                }
                            },
                            color = if (isGroupSelected) Color(0xFF2B2A2A) else Color.Transparent,
                            shape = RoundedCornerShape(14.dp),
                            border = if (isGroupSelected) BorderStroke(1.dp, Color(0xFFC9C6C2).copy(alpha = 0.4f)) else null,
                            modifier = Modifier
                                .weight(1f)
                                .testTag(groupTag)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = groupTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isGroupSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isGroupSelected) Color(0xFFE6E1E1) else Color(0xFFC9C6BE)
                                )
                                Text(
                                    text = when (groupIdx) {
                                        0 -> "Web · Studio"
                                        1 -> "Shop · Spend · Focus"
                                        else -> "Contacts · Dialer"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFC9C6BE).copy(alpha = 0.78f)
                                )
                            }
                        }
                    }
                }
            }

            LazyRow(
                state = tabsRowState,
                flingBehavior = smoothFling,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "tab_web", contentType = "tool_tab_chip") {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { onSelectTab(0) },
                        label = { Text("Web Search") },
                        leadingIcon = { Icon(Icons.Rounded.TravelExplore, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("tools_tab_web")
                    )
                }
                item(key = "tab_studio", contentType = "tool_tab_chip") {
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { onSelectTab(1) },
                        label = { Text("Image Studio") },
                        leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("tools_tab_studio")
                    )
                }
                item(key = "tab_shop", contentType = "tool_tab_chip") {
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { onSelectTab(2) },
                        label = { Text("Shopping") },
                        leadingIcon = { Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("tools_tab_shop")
                    )
                }
                item(key = "tab_expenses", contentType = "tool_tab_chip") {
                    FilterChip(
                        selected = selectedTab == 3,
                        onClick = { onSelectTab(3) },
                        label = { Text("Expenses") },
                        leadingIcon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("tools_tab_expenses")
                    )
                }
                item(key = "tab_focus", contentType = "tool_tab_chip") {
                    FilterChip(
                        selected = selectedTab == 4,
                        onClick = { onSelectTab(4) },
                        label = { Text("Focus Timer") },
                        leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("tools_tab_focus")
                    )
                }
                item(key = "tab_dialer", contentType = "tool_tab_chip") {
                    FilterChip(
                        selected = selectedTab == 5,
                        onClick = { onSelectTab(5) },
                        label = { Text("Contacts & Dialer") },
                        leadingIcon = { Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("tools_tab_dialer")
                    )
                }
            }

            when (selectedTab) {
                0 -> GoogleSearchSubTab(
                    state = webSearchState,
                    activeAiEngineLabel = activeAiEngineLabel,
                    onOpenSettings = onOpenSettings,
                    onSearch = onAskGoogleSearch,
                    onClear = onClearWebSearch
                )
                1 -> ImageStudioSubTab(
                    state = imageStudioState,
                    activeAiEngineLabel = activeAiEngineLabel,
                    onOpenSettings = onOpenSettings,
                    onSetMode = onSetImageMode,
                    onUpdatePrompt = onUpdateImagePrompt,
                    onUpdateCanvasPreset = onUpdateImageCanvasPreset,
                    onPickImage = onPickImageForEdit,
                    onClearSourceImage = onClearSourceImage,
                    onUseGeneratedAsEditSource = onUseGeneratedAsEditSource,
                    onRun = onRunImageStudio,
                    onSaveGeneratedImage = onSaveGeneratedImage
                )
                2 -> ShoppingSubTab(
                    items = shoppingItems,
                    onOpenAdd = { showAddShopping = true },
                    onToggleBought = onToggleShoppingBought,
                    onDelete = onDeleteShopping
                )
                3 -> ExpensesSubTab(
                    expenses = expenses,
                    onOpenAdd = { showAddExpense = true },
                    onDelete = onDeleteExpense
                )
                4 -> FocusSubTab(
                    focusState = focusState,
                    sessions = focusSessions,
                    onSelectPhase = onSelectPomodoroPhase,
                    onUpdateLabel = onUpdateFocusLabel,
                    onSelectDuration = onSelectFocusDuration,
                    onStart = onStartFocus,
                    onPause = onPauseFocus,
                    onReset = onResetFocus,
                    onCompleteEarly = onCompleteFocusEarly
                )
                else -> DialerSubTab(
                    hasPermission = hasContactsPermission,
                    onRequestPermission = onRequestContactsPermission,
                    onSearchContacts = onSearchContacts,
                    onDialCandidate = onDialCandidate
                )
            }
        }
    }

    if (showAddShopping) {
        AddShoppingDialog(
            onDismiss = { showAddShopping = false },
            onSave = { name, qty, cat ->
                onAddShopping(name, qty, cat)
                showAddShopping = false
            }
        )
    }

    if (showAddExpense) {
        AddExpenseDialog(
            onDismiss = { showAddExpense = false },
            onSave = { amt, cat, merchant, note ->
                onAddExpense(amt, cat, merchant, note)
                showAddExpense = false
            }
        )
    }
}

@Composable
private fun GoogleSearchSubTab(
    state: WebSearchUiState,
    activeAiEngineLabel: String,
    onOpenSettings: () -> Unit,
    onSearch: (String) -> Unit,
    onClear: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val startersRowState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()

    LazyColumn(
        state = listState,
        flingBehavior = smoothFling,
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "web_search_header", contentType = "search_header_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.3f))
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
                            Icon(Icons.Rounded.TravelExplore, contentDescription = null, tint = Color(0xFFC9C6C2))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Google Search Grounding",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFE6E1E1)
                                )
                                Text(
                                    "Real-time verified answers with web citations",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFC9C6BE)
                                )
                            }
                        }
                        Surface(
                            onClick = onOpenSettings,
                            color = Color(0xFF2B2A2A),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.4f)),
                            modifier = Modifier.testTag("tools_search_engine_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Key,
                                    contentDescription = "Configure AI engine or API key",
                                    tint = Color(0xFFC9C6C2),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = activeAiEngineLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE6E1E1),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("web_search_input"),
                        label = { Text("Ask Google Search") },
                        placeholder = { Text("Live news, prices, weather, facts...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotBlank()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear query")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch(query) })
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSearch(query) },
                            enabled = query.isNotBlank() && state !is WebSearchUiState.Searching,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFC9C6C2),
                                contentColor = Color(0xFF31302E)
                            ),
                            modifier = Modifier.testTag("web_search_submit_button")
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Search with Google", fontWeight = FontWeight.SemiBold)
                        }
                        if (state is WebSearchUiState.Result || state is WebSearchUiState.Error) {
                            OutlinedButton(onClick = onClear, shape = RoundedCornerShape(999.dp)) { Text("Clear") }
                        }
                    }

                    LazyRow(
                        state = startersRowState,
                        flingBehavior = smoothFling,
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = webSearchStarters,
                            key = { idx, _ -> "web_starter_$idx" },
                            contentType = { _, _ -> "web_starter_chip" }
                        ) { idx, starter ->
                            AssistChip(
                                onClick = {
                                    query = starter
                                    onSearch(starter)
                                },
                                label = { Text(starter, maxLines = 1) },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("web_starter_$idx")
                            )
                        }
                    }
                }
            }
        }

        when (state) {
            WebSearchUiState.Idle -> {
                item(key = "web_idle", contentType = "search_idle_card") {
                    Surface(
                        color = Color(0xFF1D1B1B),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Ask any up-to-date question above—or ask MAX Live by voice—and MAX will search Google and cite verified web sources.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFC9C6BE),
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            }
            is WebSearchUiState.Searching -> {
                item(key = "web_loading", contentType = "search_loading_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF211F1F)),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, Color(0xFFC9C6C2).copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp, color = Color(0xFFC9C6C2))
                            Column {
                                Text("Searching Google...", style = MaterialTheme.typography.titleSmall, color = Color(0xFFE6E1E1))
                                Text(
                                    state.query,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFC9C6BE)
                                )
                            }
                        }
                    }
                }
            }
            is WebSearchUiState.Error -> {
                item(key = "web_error", contentType = "search_error_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Search couldn't complete", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                            Text(state.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onSearch(state.query) }) {
                                    Text("Retry Search")
                                }
                                OutlinedButton(onClick = onOpenSettings) {
                                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("API Key / Settings")
                                }
                            }
                        }
                    }
                }
            }
            is WebSearchUiState.Result -> {
                val res = state.result
                item(key = "web_answer", contentType = "search_result_card") {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = res.query,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFC9C6C2)
                            )
                            Text(
                                text = res.answerText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE6E1E1)
                            )

                            if (res.sources.isNotEmpty()) {
                                Text(
                                    text = "Grounded Web Sources (${res.sources.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFC9C6BE)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    res.sources.forEachIndexed { idx, src ->
                                        Surface(
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_VIEW, src.uri.toUri()).apply {
                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                runCatching { context.startActivity(intent) }
                                            },
                                            color = Color(0xFF2B2A2A),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("web_source_$idx")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(src.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, color = Color(0xFFE6E1E1))
                                                    Text(
                                                        src.uri,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(0xFFC9C6C2),
                                                        maxLines = 1
                                                    )
                                                }
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.OpenInNew,
                                                    contentDescription = "Open web source",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = Color(0xFFC9C6C2)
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
        }
    }
}

@Composable
private fun ImageStudioSubTab(
    state: ImageStudioUiState,
    activeAiEngineLabel: String,
    onOpenSettings: () -> Unit,
    onSetMode: (String) -> Unit,
    onUpdatePrompt: (String) -> Unit,
    onUpdateCanvasPreset: (String) -> Unit = {},
    onPickImage: () -> Unit,
    onClearSourceImage: () -> Unit,
    onUseGeneratedAsEditSource: () -> Unit,
    onRun: () -> Unit,
    onSaveGeneratedImage: () -> Unit
) {
    val listState = rememberLazyListState()
    val startersRowState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    var surpriseIndex by rememberSaveable { mutableIntStateOf(0) }
    var holdOriginalPreview by remember { mutableStateOf(false) }

    val activeStarters = if (state.mode == "EDIT") imageEditStarters else imageCreateStarters

    LaunchedEffect(state.isGenerating, state.generatedBitmap, state.errorMessage) {
        if (state.isGenerating || state.generatedBitmap != null || state.errorMessage != null) {
            runCatching { listState.animateScrollToItem(2) }
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = smoothFling,
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. MAX STUDIO Hero Header Card (code_be0e971a.html)
        item(key = "max_studio_hero", contentType = "studio_hero") {
            Surface(
                color = Color(0xFF1D1B1B),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            Surface(
                                color = Color(0xFF2B2A2A),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFFC9C6C2),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "GEMINI 2.5 FLASH",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                                        color = Color(0xFFE6E1E1),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = "· Studio Core",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFC9C6BE)
                            )
                        }

                        Surface(
                            onClick = onOpenSettings,
                            color = Color(0xFF2B2A2A),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.4f)),
                            modifier = Modifier.testTag("tools_studio_engine_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Key,
                                    contentDescription = "Configure AI engine or API key",
                                    tint = Color(0xFFC9C6C2),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = activeAiEngineLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE6E1E1),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Text(
                        text = "MAX STUDIO",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE6E1E1)
                    )
                    Text(
                        text = "Create anything with AI. Precision visual synthesis fueled by deep dark-luxe aesthetics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFC9C6BE)
                    )
                }
            }
        }

        // 2. Creative Prompt & Canvas Preset Studio Workspace Card (code_be0e971a.html)
        item(key = "image_studio_controls", contentType = "studio_controls_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Create vs Edit mode switcher
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = state.mode == "CREATE",
                            onClick = { onSetMode("CREATE") },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("studio_mode_create")
                        ) { Text("Create Image") }
                        SegmentedButton(
                            selected = state.mode == "EDIT",
                            onClick = { onSetMode("EDIT") },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("studio_mode_edit")
                        ) { Text("Image Editor V2.5") }
                    }

                    // Creative Prompt Header + Surprise Prompt button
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
                                Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = Color(0xFFC9C6C2),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Creative Prompt",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFE6E1E1),
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Surface(
                            onClick = {
                                val nextPrompt = activeStarters[surpriseIndex % activeStarters.size]
                                surpriseIndex += 1
                                onUpdatePrompt(nextPrompt)
                            },
                            color = Color.Transparent,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Casino,
                                    contentDescription = null,
                                    tint = Color(0xFFC9C6BE),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Surprise prompt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFC9C6BE)
                                )
                            }
                        }
                    }

                    // Obsidian Recessed Prompt Box
                    Surface(
                        color = Color(0xFF0F0E0E),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = state.prompt,
                                onValueChange = onUpdatePrompt,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_prompt_input"),
                                label = {
                                    Text(if (state.mode == "EDIT") "Describe the edit (e.g. 'Make this image cinematic')" else "Describe the image to create")
                                },
                                maxLines = 3,
                                shape = RoundedCornerShape(14.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${state.prompt.length} / 500 chars",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = Color(0xFFC9C6BE).copy(alpha = 0.65f)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (state.prompt.isNotBlank()) {
                                        IconButton(
                                            onClick = { onUpdatePrompt("") },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Clear prompt",
                                                tint = Color(0xFFC9C6BE),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = {
                                            val current = state.prompt.trim()
                                            val enhanced = if (current.isEmpty()) {
                                                activeStarters.first()
                                            } else if (!current.contains("cinematic", ignoreCase = true)) {
                                                "$current, obsidian dark-luxe aesthetic, cinematic lighting, 4K HDR ultra-detailed"
                                            } else {
                                                current
                                            }
                                            onUpdatePrompt(enhanced)
                                        },
                                        color = Color(0xFF2B2A2A),
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = Color(0xFFC9C6C2),
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Enhance",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFE6E1E1),
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Style & Composition Reference Upload Zone (code_be0e971a.html)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    Icons.Rounded.Image,
                                    contentDescription = null,
                                    tint = Color(0xFFC9C6C2),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Style & Composition Reference",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFE6E1E1),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = onPickImage,
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("studio_pick_photo_button")
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (state.sourceBitmap == null) "Pick Photo" else "Change Photo",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                if (state.sourceBitmap == null && state.generatedBitmap != null) {
                                    OutlinedButton(
                                        onClick = onUseGeneratedAsEditSource,
                                        shape = RoundedCornerShape(999.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("studio_use_last_image_button")
                                    ) {
                                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Use Last Image", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                if (state.sourceBitmap != null) {
                                    TextButton(onClick = onClearSourceImage) {
                                        Text("Clear", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        if (state.sourceBitmap != null) {
                            val sourceImageBitmap = remember(state.sourceBitmap) {
                                state.sourceBitmap.asImageBitmap()
                            }
                            Image(
                                bitmap = sourceImageBitmap,
                                contentDescription = "Selected source photo to edit",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                        } else {
                            Surface(
                                onClick = onPickImage,
                                color = Color(0xFF0F0E0E),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp, horizontal = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = Color(0xFF211F1F),
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.4f)),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.AddPhotoAlternate,
                                                contentDescription = null,
                                                tint = Color(0xFFC9C6C2),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Tap to upload photo or reference image",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(0xFFE6E1E1),
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Optional image to guide generation style or edit directly",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFC9C6BE).copy(alpha = 0.75f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("PNG", "WEBP", "JPG", "Max 25MB").forEach { badge ->
                                            Surface(
                                                color = Color(0xFF211F1F),
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text(
                                                    text = badge,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = Color(0xFFC9C6BE),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Canvas Preset & Fidelity Pills (Square 1:1 | Portrait 9:16 | Landscape 16:9 | HD Quality 4K Ultra)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "CANVAS PRESET & FIDELITY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color(0xFFC9C6BE)
                        )
                        LazyRow(
                            flingBehavior = smoothFling,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val presets = listOf("Square (1:1)", "Portrait (9:16)", "Landscape (16:9)", "HD Quality (4K Ultra)")
                            itemsIndexed(presets) { idx, label ->
                                val selected = state.canvasPreset == label || (idx == 0 && state.canvasPreset.isBlank())
                                Surface(
                                    onClick = { onUpdateCanvasPreset(label) },
                                    color = if (selected) Color(0xFFC9C6C2) else Color(0xFF0F0E0E),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, if (selected) Color(0xFFC9C6C2) else Color(0xFF484740).copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) Color(0xFF31302E) else Color(0xFFC9C6BE),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Starter Prompt Chips
                    LazyRow(
                        state = startersRowState,
                        flingBehavior = smoothFling,
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = activeStarters,
                            key = { idx, _ -> "studio_starter_${state.mode}_$idx" },
                            contentType = { _, _ -> "studio_starter_chip" }
                        ) { idx, starter ->
                            AssistChip(
                                onClick = { onUpdatePrompt(starter) },
                                label = { Text(starter.take(36) + "...", maxLines = 1) },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("studio_starter_$idx")
                            )
                        }
                    }

                    // Primary Metallic Capsule Generate CTA
                    Button(
                        onClick = onRun,
                        enabled = !state.isGenerating && (state.mode == "CREATE" || state.sourceBitmap != null || state.generatedBitmap != null),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFC9C6C2),
                            contentColor = Color(0xFF31302E)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("studio_generate_button")
                    ) {
                        if (state.isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF31302E)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(state.statusMessage ?: "Synthesizing with Gemini Pro Vision...", fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (state.mode == "EDIT") "Apply AI Edit" else "Generate Image",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // 3. Realtime 4-Stage Generation Progress Card (code_be0e971a.html)
        if (state.isGenerating) {
            item(key = "studio_progress_card", contentType = "studio_progress") {
                StudioGenerationProgressCard(statusMessage = state.statusMessage)
            }
        }

        // 4. Error Banner
        if (state.errorMessage != null) {
            item(key = "studio_error", contentType = "studio_error_card") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onRun) {
                                Text("Retry")
                            }
                            OutlinedButton(onClick = onOpenSettings) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("API Key / Settings")
                            }
                        }
                    }
                }
            }
        }

        // 5. Generated / Edited Result Hero Card + 5-Button Tactile Action Bar + Synthesis Specs (code_12f85d52.html & code_7448493e.html)
        if (state.generatedBitmap != null) {
            item(key = "studio_result", contentType = "studio_result_card") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                        shape = RoundedCornerShape(26.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "IMAGE CANVAS",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            letterSpacing = 1.4.sp
                                        ),
                                        color = Color(0xFFC9C6BE)
                                    )
                                    Text(
                                        text = if (state.mode == "EDIT") "Image Editor V2.5 · Completed" else "Generation Completed",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFE6E1E1)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = onSaveGeneratedImage,
                                        shape = RoundedCornerShape(999.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("studio_save_result_button")
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = "Save image to Photos", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Save")
                                    }
                                    OutlinedButton(
                                        onClick = onUseGeneratedAsEditSource,
                                        shape = RoundedCornerShape(999.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("studio_edit_result_button")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit this result", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Edit")
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(20.dp))
                            ) {
                                val displayBitmap = if (holdOriginalPreview && state.sourceBitmap != null) {
                                    state.sourceBitmap
                                } else {
                                    state.generatedBitmap
                                }
                                val displayImageBitmap = remember(displayBitmap) {
                                    displayBitmap.asImageBitmap()
                                }
                                Image(
                                    bitmap = displayImageBitmap,
                                    contentDescription = "AI generated image result",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Top-left AI Render status badge
                                Surface(
                                    color = Color(0xFF141313).copy(alpha = 0.78f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFC9C6C2))
                                        )
                                        Text(
                                            text = if (holdOriginalPreview) "BEFORE • ORIGINAL" else "AFTER • AI RENDER 100%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.8.sp),
                                            color = Color(0xFFE6E1E1),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                // Bottom Metadata Overlay
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color(0xFF0F0E0E).copy(alpha = 0.9f))
                                            )
                                        )
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            color = Color(0xFF2B2A2A).copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = "4K HDR",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = Color(0xFFC9C6C2),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        Surface(
                                            color = Color(0xFF2B2A2A).copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = "2048 × 2048 px",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontFamily = MonoFontFamily),
                                                color = Color(0xFFC9C6BE),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = state.prompt.ifBlank { "Obsidian Studio Concept" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFFE6E1E1),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Hold / Toggle to Reveal Original bar when editing
                            if (state.sourceBitmap != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = { holdOriginalPreview = !holdOriginalPreview },
                                        color = Color(0xFF2B2A2A),
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Visibility,
                                                contentDescription = null,
                                                tint = Color(0xFFC9C6C2),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = if (holdOriginalPreview) "Showing Original (Tap for AI Render)" else "Tap to Reveal Original",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFE6E1E1)
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Compare,
                                            contentDescription = null,
                                            tint = Color(0xFFC9C6C2),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Split Compare",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFC9C6BE)
                                        )
                                    }
                                }
                            }

                            // Engine & Rating Footer
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = Color(0xFF2B2A2A),
                                        shape = CircleShape,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = Color(0xFFC9C6C2),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "Gemini 2.5 Pro Vision",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFFE6E1E1),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Architecture & Environment Preset",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFC9C6BE)
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFC9C6C2),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "9.9/10",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                        color = Color(0xFFE6E1E1),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "studio_result_specs", contentType = "studio_result_specs_card") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // 5-Button Tactile Action Bar: Re-roll | Edit Magic | Refine | Export | Share (code_12f85d52.html)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioTactileActionPill(
                            icon = Icons.Rounded.Refresh,
                            label = "Re-roll",
                            highlighted = false,
                            onClick = onRun,
                            modifier = Modifier.weight(1f)
                        )
                        StudioTactileActionPill(
                            icon = Icons.Rounded.AutoAwesome,
                            label = "Edit Magic",
                            highlighted = true,
                            onClick = onUseGeneratedAsEditSource,
                            modifier = Modifier.weight(1f)
                        )
                        StudioTactileActionPill(
                            icon = Icons.Rounded.Tune,
                            label = "Refine",
                            highlighted = false,
                            onClick = {
                                onUpdatePrompt("${state.prompt.trim()}, anamorphic lens flare, enhanced atmospheric depth")
                                onRun()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        StudioTactileActionPill(
                            icon = Icons.Rounded.Download,
                            label = "Export",
                            highlighted = false,
                            onClick = onSaveGeneratedImage,
                            modifier = Modifier.weight(1f)
                        )
                        StudioTactileActionPill(
                            icon = Icons.Rounded.Share,
                            label = "Share",
                            highlighted = false,
                            onClick = onSaveGeneratedImage,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Synthesis Specs Card (code_12f85d52.html)
                    SynthesisSpecsCard(prompt = state.prompt)

                    // Suggested Refinements (code_12f85d52.html & code_7448493e.html)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    Icons.Rounded.AutoFixHigh,
                                    contentDescription = null,
                                    tint = Color(0xFFC9C6C2),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Suggested Refinements",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFFE6E1E1),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "Tap to apply",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFC9C6BE)
                            )
                        }

                        val refinements = listOf(
                            Triple("Golden Hour Wet Mist", "Warm dusk light filter", "Apply Golden Hour Wet Mist warm dusk light filter and atmospheric reflections"),
                            Triple("Anamorphic 35mm", "Cinematic wide lens flare", "Make this image cinematic with anamorphic 35mm lens flare and moody teal-and-gold color grade"),
                            Triple("Modern Executive Office", "Obsidian architectural backdrop", "Change background to modern dark-luxe architectural office with soft ambient lighting")
                        )
                        LazyRow(
                            flingBehavior = smoothFling,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(refinements) { idx, (title, subtitle, instruction) ->
                                Surface(
                                    onClick = {
                                        onUseGeneratedAsEditSource()
                                        onUpdatePrompt(instruction)
                                        onRun()
                                    },
                                    color = Color(0xFF1D1B1B),
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
                                    modifier = Modifier.testTag("studio_refinement_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            color = Color(0xFF2B2A2A),
                                            shape = CircleShape,
                                            modifier = Modifier.size(32.dp)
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
                                        Column {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color(0xFFE6E1E1),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = subtitle,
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
        }

        // 6. Image Generation Studio Presets / History (code_be0e971a.html)
        item(key = "studio_concept_gallery", contentType = "studio_concept_gallery_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = Color(0xFFC9C6C2),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Image Generation Presets",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFE6E1E1),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Tap to synthesize",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFC9C6BE)
                    )
                }

                val studioConcepts = listOf(
                    Triple(
                        "Obsidian Watch Concept",
                        "4K Ultra · Luxury chronograph on dark slate with brushed rose-gold bezel",
                        "Luxury obsidian black chronograph watch with brushed soft gold bezel on a dark slate table, macro studio lighting, 4K Ultra photorealistic"
                    ),
                    Triple(
                        "Kyoto Garden at Dusk",
                        "HD Quality · Zen courtyard with warm lantern reflections on dark water",
                        "Zen Kyoto garden at twilight with warm glowing stone lanterns and serene reflections on dark water, cinematic atmosphere"
                    ),
                    Triple(
                        "Abstract Gold Waves",
                        "4K Ultra · Liquid metallic champagne and obsidian silk ribbons in motion",
                        "Abstract 3D liquid gold and obsidian black metallic waves flowing in dark studio lighting, specular highlights, 4K wallpaper"
                    )
                )

                studioConcepts.forEachIndexed { idx, (title, subtitle, conceptPrompt) ->
                    Surface(
                        onClick = {
                            onSetMode("CREATE")
                            onUpdatePrompt(conceptPrompt)
                            onRun()
                        },
                        color = Color(0xFF1D1B1B),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_preset_card_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = Color(0xFF2B2A2A),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.4f)),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color(0xFFC9C6C2),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color(0xFFE6E1E1),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFC9C6BE),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = Color(0xFF2B2A2A),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = "Synthesize $title",
                                        tint = Color(0xFFE6E1E1),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Generate",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFE6E1E1),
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
private fun StudioGenerationProgressCard(statusMessage: String?) {
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color(0xFFC9C6C2).copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = Color(0xFFC9C6C2)
                    )
                    Column {
                        Text(
                            text = "Synthesizing Image with Gemini Pro Vision",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE6E1E1)
                        )
                        Text(
                            text = statusMessage ?: "Applying lighting models and rendering details... 75%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFC9C6BE)
                        )
                    }
                }
                Surface(
                    color = Color(0xFF2B2A2A),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "75%",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = Color(0xFFE6E1E1),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { 0.75f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = Color(0xFFC9C6C2),
                trackColor = Color(0xFF0F0E0E)
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioStageRow(label = "Parsing prompt & stylistic semantics", status = "Done", state = 2)
                StudioStageRow(label = "Generating latent space diffusion geometry", status = "Done", state = 2)
                StudioStageRow(label = "Refining textures & specular gold reflections", status = "In progress", state = 1)
                StudioStageRow(label = "Final upscaling & HDR color calibration", status = "Queued", state = 0)
            }
        }
    }
}

@Composable
private fun StudioStageRow(label: String, status: String, state: Int) {
    Surface(
        color = if (state == 1) Color(0xFF2B2A2A) else Color(0xFF211F1F).copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        border = if (state == 1) BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.4f)) else null,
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
                Icon(
                    imageVector = when (state) {
                        2 -> Icons.Rounded.CheckCircle
                        1 -> Icons.Rounded.HourglassTop
                        else -> Icons.Rounded.RadioButtonUnchecked
                    },
                    contentDescription = null,
                    tint = if (state >= 1) Color(0xFFC9C6C2) else Color(0xFFC9C6BE).copy(alpha = 0.5f),
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state >= 1) Color(0xFFE6E1E1) else Color(0xFFC9C6BE).copy(alpha = 0.6f)
                )
            }
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (state == 1) Color(0xFFE6E1E1) else Color(0xFFC9C6BE).copy(alpha = 0.7f),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun StudioTactileActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (highlighted) Color(0xFFC9C6C2) else Color(0xFF1D1B1B),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            1.dp,
            if (highlighted) Color(0xFFE5E2DE) else Color(0xFF484740).copy(alpha = 0.35f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = if (highlighted) Color(0xFF31302E).copy(alpha = 0.14f) else Color(0xFF2B2A2A),
                shape = CircleShape,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (highlighted) Color(0xFF31302E) else Color(0xFFE6E1E1),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (highlighted) Color(0xFF31302E) else Color(0xFFC9C6BE),
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SynthesisSpecsCard(prompt: String) {
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Synthesis Specs",
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFFE6E1E1),
                fontWeight = FontWeight.SemiBold
            )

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
                        text = "PROMPT",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
                        color = Color(0xFFC9C6BE)
                    )
                    Text(
                        text = prompt.ifBlank { "Futuristic obsidian black and liquid gold ambient lighting, ultra-detailed render." },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE6E1E1)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Seed" to "849201934",
                    "Sampling" to "42 Steps",
                    "CFG Scale" to "7.5"
                ).forEach { (k, v) ->
                    Surface(
                        color = Color(0xFF0F0E0E),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.2f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = k,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color(0xFFC9C6BE)
                            )
                            Text(
                                text = v,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = Color(0xFFE6E1E1),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShoppingSubTab(
    items: List<ShoppingItemEntity>,
    onOpenAdd: () -> Unit,
    onToggleBought: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val listState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    val toBuyCount = remember(items) { items.count { !it.bought } }
    val boughtCount = remember(items) { items.count { it.bought } }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$toBuyCount to buy • $boughtCount bought",
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFFE6E1E1)
            )
            Button(
                onClick = onOpenAdd,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFC9C6C2),
                    contentColor = Color(0xFF31302E)
                ),
                modifier = Modifier.testTag("shopping_add_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Item", fontWeight = FontWeight.SemiBold)
            }
        }
        LazyColumn(
            state = listState,
            flingBehavior = smoothFling,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (items.isEmpty()) {
                item(key = "shopping_empty_state", contentType = "empty_state") {
                    Surface(
                        color = Color(0xFF1D1B1B),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Shopping list is clear. Say \"Add milk and bread to shopping\" or tap Add Item.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFC9C6BE),
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(
                    items = items,
                    key = { it.id },
                    contentType = { "shopping_item_row" }
                ) { item ->
                    Surface(
                        color = Color(0xFF1D1B1B),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.bought,
                                onCheckedChange = { onToggleBought(item.id) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color(0xFFE6E1E1),
                                    textDecoration = if (item.bought) TextDecoration.LineThrough else TextDecoration.None
                                )
                                Text(
                                    text = "Qty: ${item.quantity} • ${item.category}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFC9C6BE)
                                )
                            }
                            IconButton(onClick = { onDelete(item.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove item", tint = Color(0xFFC9C6BE))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpensesSubTab(
    expenses: List<ExpenseEntity>,
    onOpenAdd: () -> Unit,
    onDelete: (String) -> Unit
) {
    val listState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    val totalMinorUnits = remember(expenses) { expenses.sumOf { it.amountMinorUnits } }
    val topCat = remember(expenses) {
        expenses
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amountMinorUnits } }
            .maxByOrNull { it.value }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, Color(0xFFC9C6C2).copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Total Logged Spend",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFC9C6BE)
                    )
                    Text(
                        text = formatInr(totalMinorUnits),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
                        color = Color(0xFFE6E1E1),
                        fontWeight = FontWeight.Bold
                    )
                    if (topCat != null) {
                        Text(
                            text = "Top category: ${topCat.key} (${formatInr(topCat.value)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFC9C6C2)
                        )
                    }
                }
                Button(
                    onClick = onOpenAdd,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFC9C6C2),
                        contentColor = Color(0xFF31302E)
                    ),
                    modifier = Modifier.testTag("expense_add_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Log ₹", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        LazyColumn(
            state = listState,
            flingBehavior = smoothFling,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (expenses.isEmpty()) {
                item(key = "expenses_empty_state", contentType = "empty_state") {
                    Surface(
                        color = Color(0xFF1D1B1B),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No expenses logged yet. Stored in exact integer paise (INR) with zero rounding drift.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFC9C6BE),
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(
                    items = expenses,
                    key = { it.id },
                    contentType = { "expense_item_row" }
                ) { exp ->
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
                                Text(
                                    text = exp.merchant.ifBlank { exp.note.ifBlank { exp.category } },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFFE6E1E1)
                                )
                                Text(
                                    text = "${exp.category} • ${formatShortTime(exp.occurredAtUtc)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFC9C6BE)
                                )
                            }
                            Text(
                                text = formatInr(exp.amountMinorUnits),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = Color(0xFFC9C6C2)
                            )
                            IconButton(onClick = { onDelete(exp.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete expense", tint = Color(0xFFC9C6BE))
                            }
                        }
                    }
                }
            }
        }
    }
}

private val focusLabelPresets = listOf("Deep Focus", "Study Sprint", "Coding", "Reading")

@Composable
private fun FocusSubTab(
    focusState: FocusTimerState,
    sessions: List<FocusSessionEntity>,
    onSelectPhase: (PomodoroPhase) -> Unit,
    onUpdateLabel: (String) -> Unit,
    onSelectDuration: (Int, String) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onCompleteEarly: () -> Unit
) {
    val listState = rememberLazyListState()
    val presetsRowState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    val totalSeconds = (focusState.plannedMinutes * 60).coerceAtLeast(1)
    val rawProgress = (focusState.remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pomodoro_ring_progress"
    )
    val mm = focusState.remainingSeconds / 60
    val ss = focusState.remainingSeconds % 60
    val timeText = String.format(Locale.US, "%02d:%02d", mm, ss)

    val activeColor = Color(0xFFC9C6C2)
    val trackColor = Color(0xFF2B2A2A)
    val isPausedMidway = !focusState.isRunning && focusState.remainingSeconds in 1 until totalSeconds

    val startOfToday = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val completedSessionsToday = remember(sessions, startOfToday) {
        sessions.filter {
            it.status == "COMPLETED" && it.endedAtUtc >= startOfToday &&
                !it.label.contains("Break", ignoreCase = true)
        }
    }
    val totalMinutesToday = remember(completedSessionsToday) {
        completedSessionsToday.sumOf { it.completedMinutes }
    }
    val totalCompletedAllTime = remember(sessions) {
        sessions.count { it.status == "COMPLETED" }
    }

    LazyColumn(
        state = listState,
        flingBehavior = smoothFling,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "pomodoro_card", contentType = "pomodoro_timer_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(
                    width = if (focusState.isRunning) 1.5.dp else 1.dp,
                    color = if (focusState.isRunning) activeColor.copy(alpha = 0.6f) else Color(0xFF484740).copy(alpha = 0.35f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        PomodoroPhase.entries.forEachIndexed { idx, phase ->
                            SegmentedButton(
                                selected = focusState.phase == phase,
                                enabled = !focusState.isRunning,
                                onClick = { onSelectPhase(phase) },
                                shape = SegmentedButtonDefaults.itemShape(idx, PomodoroPhase.entries.size),
                                modifier = Modifier.testTag("pomodoro_phase_${phase.name.lowercase()}")
                            ) {
                                Text(phase.shortLabel, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val filledDots = focusState.completedPomodorosInCycle.coerceIn(0, 4)
                        repeat(4) { index ->
                            val isFilled = index < filledDots
                            val isCurrent = index == filledDots && focusState.phase == PomodoroPhase.FOCUS && focusState.isRunning
                            Box(
                                modifier = Modifier
                                    .size(if (isCurrent) 12.dp else 10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isFilled -> activeColor
                                            isCurrent -> activeColor.copy(alpha = 0.45f)
                                            else -> Color(0xFF2B2A2A)
                                        }
                                    )
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Cycle ${focusState.completedPomodorosInCycle}/4 • ${focusState.phase.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFC9C6BE)
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(210.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = this.center
                            val glowRadius = size.minDimension * 0.5f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        activeColor.copy(alpha = if (focusState.isRunning) 0.18f else 0.08f),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = glowRadius
                                ),
                                radius = glowRadius,
                                center = center
                            )
                            val strokeWidth = 14.dp.toPx()
                            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = stroke
                            )
                            drawArc(
                                color = activeColor,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                style = stroke
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                color = Color(0xFF2B2A2A),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = when {
                                        focusState.isRunning -> "ACTIVE"
                                        isPausedMidway -> "PAUSED"
                                        else -> "READY"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = activeColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.displayMedium.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE6E1E1),
                                modifier = Modifier.testTag("focus_timer_readout")
                            )
                            Text(
                                text = focusState.label.ifBlank { focusState.phase.displayName },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFC9C6BE)
                            )
                        }
                    }

                    if (focusState.phase == PomodoroPhase.FOCUS) {
                        OutlinedTextField(
                            value = focusState.label,
                            onValueChange = onUpdateLabel,
                            enabled = !focusState.isRunning,
                            label = { Text("Focus Session Label") },
                            placeholder = { Text("e.g., Deep Focus, DBMS Notes") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("focus_label_input")
                        )

                        LazyRow(
                            state = presetsRowState,
                            flingBehavior = smoothFling,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = focusLabelPresets,
                                key = { "focus_preset_$it" },
                                contentType = { "focus_preset_chip" }
                            ) { preset ->
                                AssistChip(
                                    onClick = { onUpdateLabel(preset) },
                                    enabled = !focusState.isRunning,
                                    label = { Text(preset) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 25, 45, 60).forEach { mins ->
                                FilterChip(
                                    selected = focusState.plannedMinutes == mins,
                                    enabled = !focusState.isRunning,
                                    onClick = { onSelectDuration(mins, focusState.label) },
                                    label = { Text(if (mins == 25) "25m Pomodoro" else "${mins}m") },
                                    modifier = Modifier.testTag("focus_duration_${mins}m")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = if (focusState.isRunning) onPause else onStart,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFC9C6C2),
                                contentColor = Color(0xFF31302E)
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("focus_start_pause_button")
                        ) {
                            Icon(
                                imageVector = if (focusState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    focusState.isRunning -> "Pause"
                                    isPausedMidway -> "Resume"
                                    else -> "Start ${focusState.plannedMinutes}m"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        OutlinedButton(
                            onClick = onReset,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("focus_reset_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset")
                        }
                    }

                    if (focusState.isRunning || isPausedMidway) {
                        TextButton(
                            onClick = onCompleteEarly,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("focus_complete_now_button")
                        ) {
                            Icon(Icons.Rounded.Done, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Finish & Log Session Now")
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = Color(0xFFC9C6BE)
                        )
                        Text(
                            text = "Alerts with chime, vibration & notification upon completion",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFC9C6BE)
                        )
                    }
                }
            }
        }

        item(key = "pomodoro_stats", contentType = "pomodoro_stats_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PomodoroStatCard(
                    label = "Today",
                    value = "${completedSessionsToday.size}",
                    sub = "Pomodoros",
                    modifier = Modifier.weight(1f)
                )
                PomodoroStatCard(
                    label = "Focus Time",
                    value = "${totalMinutesToday}m",
                    sub = "Logged today",
                    modifier = Modifier.weight(1f)
                )
                PomodoroStatCard(
                    label = "All History",
                    value = "$totalCompletedAllTime",
                    sub = "Completed",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "focus_history_header", contentType = "section_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.History,
                    contentDescription = null,
                    tint = Color(0xFFC9C6C2),
                    modifier = Modifier.size(18.dp)
                )
                Text("Pomodoro & Focus History (${sessions.size})", style = MaterialTheme.typography.titleMedium, color = Color(0xFFE6E1E1))
            }
        }

        if (sessions.isEmpty()) {
            item(key = "empty_focus_history", contentType = "empty_state") {
                Surface(
                    color = Color(0xFF1D1B1B),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.SelfImprovement,
                            contentDescription = null,
                            tint = Color(0xFFC9C6C2),
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Start a 25-minute Pomodoro above. Completed focus sessions and breaks are automatically logged here and in MAX's history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFC9C6BE)
                        )
                    }
                }
            }
        } else {
            items(
                items = sessions,
                key = { it.id },
                contentType = { "focus_session_row" }
            ) { session ->
                val isCompleted = session.status == "COMPLETED"
                val isBreak = session.label.contains("Break", ignoreCase = true)
                Surface(
                    color = Color(0xFF1D1B1B),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = when {
                                    isBreak -> Icons.Rounded.Coffee
                                    isCompleted -> Icons.Rounded.CheckCircle
                                    else -> Icons.Rounded.Timer
                                },
                                contentDescription = null,
                                tint = Color(0xFFC9C6C2),
                                modifier = Modifier.size(22.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(session.label, style = MaterialTheme.typography.titleSmall, color = Color(0xFFE6E1E1))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = Color(0xFF2B2A2A),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = session.status,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFC9C6C2),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "${session.completedMinutes}/${session.plannedMinutes} min",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFC9C6BE)
                                    )
                                }
                            }
                        }
                        Text(
                            formatShortTime(session.endedAtUtc),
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
private fun PomodoroStatCard(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF1D1B1B),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFC9C6BE))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE6E1E1)
            )
            Text(sub, style = MaterialTheme.typography.labelSmall, color = Color(0xFFC9C6BE))
        }
    }
}

@Composable
private fun DialerSubTab(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onSearchContacts: (String) -> List<ContactCandidate>,
    onDialCandidate: (ContactCandidate) -> Unit
) {
    val listState = rememberLazyListState()
    val smoothFling = rememberSmoothFlingBehavior()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ContactCandidate>>(emptyList()) }
    val displayed = remember(hasPermission, query, results) {
        if (!hasPermission) emptyList()
        else if (query.isBlank() && results.isEmpty()) onSearchContacts("")
        else results
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        if (!hasPermission) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1B1B)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Contacts, contentDescription = null, tint = Color(0xFFC9C6C2))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Safe Contact Lookup & Dialer", style = MaterialTheme.typography.titleMedium, color = Color(0xFFE6E1E1))
                    }
                    Text(
                        text = "MAX requests Contacts access only when you want to search by name. MAX always shows matching contacts for confirmation and hands off to Android's native dialer (ACTION_DIAL)—never placing a silent call.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFC9C6BE)
                    )
                    Button(
                        onClick = onRequestPermission,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFC9C6C2),
                            contentColor = Color(0xFF31302E)
                        ),
                        modifier = Modifier.testTag("contacts_permission_button")
                    ) {
                        Text("Grant Contacts Permission", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    results = onSearchContacts(it)
                },
                label = { Text("Search contact name or number") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dialer_search_input"),
                shape = RoundedCornerShape(18.dp)
            )

            LazyColumn(
                state = listState,
                flingBehavior = smoothFling,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (displayed.isEmpty()) {
                    item(key = "dialer_empty_state", contentType = "empty_state") {
                        Surface(
                            color = Color(0xFF1D1B1B),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, Color(0xFF484740).copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No matching contacts found on this device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFC9C6BE),
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(
                        items = displayed,
                        key = { "${it.id}_${it.phoneNumber}" },
                        contentType = { "contact_candidate_row" }
                    ) { candidate ->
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
                                    Text(candidate.displayName, style = MaterialTheme.typography.titleSmall, color = Color(0xFFE6E1E1))
                                    Text(
                                        "${candidate.phoneNumber} • ${candidate.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFC9C6BE)
                                    )
                                }
                                Button(
                                    onClick = { onDialCandidate(candidate) },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFC9C6C2),
                                        contentColor = Color(0xFF31302E)
                                    )
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = "Open dialer", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Dial", fontWeight = FontWeight.SemiBold)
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
private fun AddShoppingDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, qty: String, cat: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("1") }
    var cat by remember { mutableStateOf("Groceries") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Shopping Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Quantity (e.g., 1L, 2 packs)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, qty, cat) }, enabled = name.isNotBlank()) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (amountInr: Double, cat: String, merchant: String, note: String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Food") }
    var merchant by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Expense (INR ₹)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount in ₹") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Food", "Travel", "Bills", "Study", "Other").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                OutlinedTextField(value = merchant, onValueChange = { merchant = it }, label = { Text("Merchant / Place") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            val parsed = amountText.toDoubleOrNull()
            Button(
                onClick = { if (parsed != null && parsed > 0) onSave(parsed, category, merchant, note) },
                enabled = parsed != null && parsed > 0
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
