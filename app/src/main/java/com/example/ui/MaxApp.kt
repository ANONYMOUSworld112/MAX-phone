package com.example.ui

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Trace
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawn
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.core.ExecutionUiStatus
import com.example.core.PlatformCapability
import com.example.data.local.MaxDatabase
import com.example.data.remote.GoogleAuthHelper
import com.example.platform.ReminderScheduler
import com.example.ui.screens.CommandHomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsPrivacyScreen
import com.example.ui.screens.TasksRemindersActions
import com.example.ui.screens.TasksRemindersScreen
import com.example.ui.screens.TasksRemindersUiState
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.MaxTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox

const val ROUTE_COMMAND = "command"
const val ROUTE_TODAY = "today"
const val ROUTE_TASKS = "tasks"
const val ROUTE_VAULT = "vault"
const val ROUTE_TOOLS = "tools"
const val ROUTE_SETTINGS = "settings"

private data class NavDest(
    val route: String,
    val label: String,
    val topTitle: String,
    val icon: ImageVector
)

private val primaryDestinations = listOf(
    NavDest(ROUTE_COMMAND, "Home", "Home", Icons.Rounded.Mic),
    NavDest(ROUTE_TASKS, "Tasks", "Tasks", Icons.Rounded.CheckBox),
    NavDest(ROUTE_TODAY, "Calendar", "Calendar", Icons.Rounded.CalendarMonth),
    NavDest(ROUTE_TOOLS, "Studio", "Studio", Icons.Rounded.AutoAwesome),
    NavDest(ROUTE_VAULT, "More", "More", Icons.Rounded.MoreHoriz)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun MaxApp(viewModel: MaxViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManagerHolder = remember(context) {
        lazy(LazyThreadSafetyMode.SYNCHRONIZED) { CredentialManager.create(context) }
    }

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showSettingsOverlay by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }
    var pendingMicAction by remember { mutableStateOf("LIVE") }
    val activeAiEngineLabel = if (preferences.useCustomApiKey && preferences.customApiKeyConfigured) "API KEY" else "FIREBASE AI"

    // Defer non-essential Firebase, database warm-up queries, CredentialManager, and system-level
    // initialization into Dispatchers.IO after the initial Compose frames settle.
    LaunchedEffect(Unit) {
        delay(1_200L)
        withContext(Dispatchers.IO) {
            Trace.beginSection("MaxApp.backgroundWarmupIO")
            try {
                val appContext = context.applicationContext
                runCatching { MaxDatabase.getInstance(appContext).openHelper.readableDatabase }
                runCatching { ReminderScheduler.ensureNotificationChannels(appContext) }
                runCatching { GoogleAuthHelper.ensureAuthInitialized(appContext) }
                val credentialManager = runCatching { credentialManagerHolder.value }.getOrNull()
                if (!viewModel.authState.value.isSignedIn && credentialManager != null) {
                    GoogleAuthHelper.attemptAutoSignIn(
                        context = context,
                        credentialManager = credentialManager,
                        scope = scope,
                        onAuthSuccess = {
                            viewModel.onAuthStateChanged(triggerSync = true)
                        },
                        onUnauthenticated = { viewModel.refreshCapabilities() }
                    )
                } else {
                    viewModel.refreshCapabilities()
                }
            } finally {
                Trace.endSection()
            }
        }
    }

    // If a persisted Firebase Auth session is already active AND profile setup was already done, skip onboarding
    LaunchedEffect(authState.isSignedIn, preferences.onboardingComplete, preferences.profileSetupCompleted) {
        if (authState.isSignedIn && !preferences.onboardingComplete && preferences.profileSetupCompleted) {
            viewModel.completeOnboarding(aiConsent = true)
        }
    }

    // Just-in-time runtime permission launchers
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshCapabilities()
        if (granted) {
            when (pendingMicAction) {
                "VOICE_COMMAND" -> viewModel.startVoiceCapture()
                "VOICE_NOTE" -> viewModel.startVoiceNoteRecording()
                else -> viewModel.startGeminiLive()
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Microphone permission denied. You can still type commands anytime.")
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshCapabilities()
        scope.launch {
            snackbarHostState.showSnackbar(
                if (granted) "Reminder notifications enabled." else "Notifications remain disabled; enable them in OS Settings for alerts."
            )
        }
    }

    // Zero-permission Android Photo Picker for AI Image Editing (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bitmap = decodeBitmapFromUri(context, uri)
                if (bitmap != null) {
                    viewModel.setImageStudioSourceBitmap(bitmap)
                } else {
                    snackbarHostState.showSnackbar("Could not load selected photo. Please try another image.")
                }
            }
        }
    }

    val triggerGoogleSignIn: (onComplete: () -> Unit) -> Unit = { onComplete ->
        isSigningIn = true
        authErrorMessage = null
        GoogleAuthHelper.onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManagerHolder.value,
            scope = scope,
            onAuthSuccess = {
                isSigningIn = false
                authErrorMessage = null
                viewModel.onAuthStateChanged(triggerSync = true)
                onComplete()
            },
            onAuthError = { err ->
                isSigningIn = false
                authErrorMessage = err
                scope.launch { snackbarHostState.showSnackbar(err) }
            },
            onAuthCancelled = {
                isSigningIn = false
                authErrorMessage = "Google Sign-In was cancelled. You can retry or continue in Local Guest mode."
                scope.launch { snackbarHostState.showSnackbar("Google Sign-In cancelled.") }
            }
        )
    }

    MaxTheme(preference = preferences.themePreference) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true }
        ) {
        ReportDrawn()
        if (!preferences.onboardingComplete) {
            OnboardingScreen(
                isSigningIn = isSigningIn,
                authErrorMessage = authErrorMessage,
                onSaveProfile = { name, role, style, responseStyle, goal ->
                    viewModel.saveUserProfile(name, role, style, responseStyle, goal)
                },
                onContinueGoogle = { aiConsent ->
                    triggerGoogleSignIn {
                        viewModel.completeOnboarding(aiConsent)
                    }
                },
                onStartGuest = { aiConsent ->
                    viewModel.completeOnboarding(aiConsent)
                }
            )
            return@Box
        }

        val executionStatus by viewModel.executionStatus.collectAsStateWithLifecycle()
        val focusAlert by viewModel.focusCompletionAlert.collectAsStateWithLifecycle()
        val contactDisambiguation by viewModel.contactDisambiguation.collectAsStateWithLifecycle()
        val capabilities by viewModel.capabilitySnapshot.collectAsStateWithLifecycle()
        val openTaskBadgeCount by viewModel.openTaskBadgeCount.collectAsStateWithLifecycle()

        val contactsPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            viewModel.refreshCapabilities()
            val pendingQuery = contactDisambiguation?.query
            if (granted && pendingQuery != null) {
                viewModel.searchContactsForDial(pendingQuery)
            } else if (!granted) {
                scope.launch {
                    snackbarHostState.showSnackbar("Contacts permission denied. MAX will not access your contacts.")
                }
            }
        }

        if (showSettingsOverlay) {
            val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
            val apiKeyTestState by viewModel.apiKeyTestState.collectAsStateWithLifecycle()
            val receipts by viewModel.receipts.collectAsStateWithLifecycle()
            BackHandler { showSettingsOverlay = false }
            SettingsPrivacyScreen(
                preferences = preferences,
                authState = authState,
                isSigningIn = isSigningIn,
                pendingSyncCount = pendingSyncCount,
                capabilities = capabilities,
                receipts = receipts,
                onBack = { showSettingsOverlay = false },
                onSignInGoogle = { triggerGoogleSignIn {} },
                onSyncNow = { viewModel.syncWithCloud() },
                onSignOut = {
                    GoogleAuthHelper.signOut(credentialManagerHolder.value, scope) {
                        viewModel.onSignedOut()
                    }
                },
                onSetAiConsent = viewModel::setAiConsent,
                onSetPrivateMode = viewModel::setPrivateMode,
                onSetTtsFeedback = viewModel::setTtsFeedback,
                onSetQuietHours = viewModel::setQuietHours,
                onSetDailyDigestEnabled = viewModel::setDailyDigestEnabled,
                onSetDailyDigestTime = viewModel::setDailyDigestTime,
                onSendDailyDigestNow = viewModel::sendDailyDigestNow,
                onSetTheme = viewModel::setThemePreference,
                onOpenAppSettings = { openAppDetailsSettings(context) },
                onExportJson = {
                    viewModel.exportJson { json ->
                        shareJsonExport(context, json)
                    }
                },
                onWipeAllData = viewModel::wipeAllLocalData,
                onUndoOperation = viewModel::undoOperation,
                apiKeyTestState = apiKeyTestState,
                onSaveAndTestApiKey = { key, model -> viewModel.saveAndTestCustomApiKey(key, model, true) },
                onSetUseCustomApiKey = viewModel::setUseCustomApiKey,
                onSetCustomGeminiModel = viewModel::setCustomGeminiModel,
                onClearCustomApiKey = viewModel::clearCustomApiKey,
                onSetLiveHandsFreeBargeIn = viewModel::setLiveHandsFreeBargeIn,
                onSaveUserProfile = viewModel::saveUserProfile
            )
            return@Box
        }

        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: ROUTE_COMMAND

        // Listen for banner/undo events
        LaunchedEffect(Unit) {
            viewModel.bannerEvents.collect { event ->
                val result = snackbarHostState.showSnackbar(
                    message = event.message,
                    actionLabel = if (event.undoOperationId != null) "Undo" else null,
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed && event.undoOperationId != null) {
                    viewModel.undoOperation(event.undoOperationId)
                }
            }
        }

        // Listen for tool-triggered navigation (e.g. "Daily overview", "Search vault", "Start focus", "Settings")
        LaunchedEffect(Unit) {
            viewModel.navigationRequests.collect { targetRoute ->
                if (targetRoute == ROUTE_SETTINGS) {
                    viewModel.refreshCapabilities()
                    showSettingsOverlay = true
                } else {
                    navController.navigate(targetRoute) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        }

        val navigateToTab: (String) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("max_navigation_rail")
                    ) {
                        primaryDestinations.forEach { dest ->
                            NavigationRailItem(
                                selected = currentRoute == dest.route,
                                onClick = {
                                    if (dest.route == ROUTE_TOOLS) {
                                        viewModel.selectToolsTab(1)
                                    }
                                    navigateToTab(dest.route)
                                },
                                icon = {
                                    if (dest.route == ROUTE_TASKS && openTaskBadgeCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                ) {
                                                    Text(openTaskBadgeCount.toString())
                                                }
                                            }
                                        ) {
                                            Icon(dest.icon, contentDescription = dest.label)
                                        }
                                    } else {
                                        Icon(dest.icon, contentDescription = dest.label)
                                    }
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        Column {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                title = {
                                    val activeDest = primaryDestinations.firstOrNull { it.route == currentRoute }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            ),
                                            modifier = Modifier
                                                .size(34.dp)
                                                .testTag("topbar_brand_logo")
                                        ) {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_brand_logo),
                                                contentDescription = "MAX brand logo",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = "MAX AI",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    letterSpacing = 1.6.sp
                                                ),
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = activeDest?.topTitle ?: "Home",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { navigateToTab(ROUTE_VAULT) },
                                        modifier = Modifier.testTag("topbar_search_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Search,
                                            contentDescription = "Search Memory Vault",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (preferences.privateMode) {
                                        IconButton(
                                            onClick = { viewModel.setPrivateMode(false) },
                                            modifier = Modifier.testTag("topbar_private_badge")
                                        ) {
                                            Icon(
                                                Icons.Rounded.Shield,
                                                contentDescription = "Private Mode active — tap to disable",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.refreshCapabilities()
                                            showSettingsOverlay = true
                                        },
                                        modifier = Modifier.testTag("topbar_settings_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Settings,
                                            contentDescription = "Privacy and Settings",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val displayInitial = remember(preferences.profileName, authState.displayName) {
                                        val raw = preferences.profileName.ifBlank { authState.displayName ?: "A" }
                                        raw.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
                                    }
                                    Surface(
                                        onClick = {
                                            viewModel.refreshCapabilities()
                                            showSettingsOverlay = true
                                        },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        ),
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .size(34.dp)
                                            .testTag("topbar_profile_avatar")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (displayInitial.isNotBlank()) {
                                                Text(
                                                    text = displayInitial,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.Person,
                                                    contentDescription = "User profile",
                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            )

                            // Global Execution Governor Bar with instant Stop button
                            val running = executionStatus as? ExecutionUiStatus.Running
                            if (running != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = buildString {
                                                append(running.label)
                                                if (running.queuedCount > 0) append(" (+${running.queuedCount} queued)")
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        TextButton(
                                            onClick = { viewModel.stopEverything() },
                                            modifier = Modifier.testTag("global_stop_button")
                                        ) {
                                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Stop")
                                        }
                                    }
                                }
                            }
                        }
                    },
                    bottomBar = {
                        val isKeyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                        if (!useRail && !isKeyboardOpen) {
                            Column {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                )
                                NavigationBar(
                                    containerColor = Color(0xFF141313).copy(alpha = 0.96f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    tonalElevation = 0.dp,
                                    modifier = Modifier.testTag("max_navigation_bar")
                                ) {
                                    primaryDestinations.forEach { dest ->
                                        val isSelected = currentRoute == dest.route
                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = {
                                                if (dest.route == ROUTE_TOOLS) {
                                                    viewModel.selectToolsTab(1)
                                                }
                                                navigateToTab(dest.route)
                                            },
                                            icon = {
                                                if (dest.route == ROUTE_TASKS && openTaskBadgeCount > 0) {
                                                    BadgedBox(
                                                        badge = {
                                                            Badge(
                                                                containerColor = MaterialTheme.colorScheme.primary,
                                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                                            ) {
                                                                Text(
                                                                    text = openTaskBadgeCount.coerceAtMost(99).toString(),
                                                                    fontSize = 9.sp,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            }
                                                        }
                                                    ) {
                                                        Icon(dest.icon, contentDescription = dest.label)
                                                    }
                                                } else {
                                                    Icon(dest.icon, contentDescription = dest.label)
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = dest.label,
                                                    maxLines = 1,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                                indicatorColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                unselectedIconColor = MaterialTheme.colorScheme.outline,
                                                unselectedTextColor = MaterialTheme.colorScheme.outline
                                            ),
                                            modifier = Modifier.testTag("nav_${dest.route}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_COMMAND
                        ) {
                            composable(ROUTE_COMMAND) {
                                val liveState by viewModel.liveState.collectAsStateWithLifecycle()
                                val commandStage by viewModel.commandStage.collectAsStateWithLifecycle()
                                val commandInputText by viewModel.commandInputText.collectAsStateWithLifecycle()
                                val speechState by viewModel.speechState.collectAsStateWithLifecycle()
                                val activityMonitor by viewModel.activityMonitorState.collectAsStateWithLifecycle()
                                val receipts by viewModel.homeRecentReceipts.collectAsStateWithLifecycle()
                                val learnedMemoryCount by viewModel.homeLearnedMemoryCount.collectAsStateWithLifecycle()
                                val learningState by viewModel.learningState.collectAsStateWithLifecycle()
                                val isOnline by viewModel.isOnlineState.collectAsStateWithLifecycle()
                                val interactionMode by viewModel.interactionMode.collectAsStateWithLifecycle()
                                val voiceNoteState by viewModel.voiceNoteState.collectAsStateWithLifecycle()

                                var allowHomeHistorySubscription by remember { mutableStateOf(false) }
                                LaunchedEffect(Unit) {
                                    delay(900L)
                                    allowHomeHistorySubscription = true
                                }
                                val shouldCollectSharedTurns = interactionMode == InteractionMode.CHAT || allowHomeHistorySubscription
                                val sharedConversationTurns = if (shouldCollectSharedTurns) {
                                    viewModel.conversationTurns.collectAsStateWithLifecycle().value
                                } else {
                                    emptyList()
                                }
                                val totalConversationTurnCount = if (shouldCollectSharedTurns) {
                                    viewModel.totalConversationTurnCount.collectAsStateWithLifecycle().value
                                } else {
                                    0
                                }

                                CommandHomeScreen(
                                    liveState = liveState,
                                    authState = authState,
                                    isSigningIn = isSigningIn,
                                    stage = commandStage,
                                    inputText = commandInputText,
                                    speechState = speechState,
                                    activityMonitor = activityMonitor,
                                    recentReceipts = receipts,
                                    learnedMemoryCount = learnedMemoryCount,
                                    isLearningNow = learningState.isLearning,
                                    privateMode = preferences.privateMode,
                                    isOnline = isOnline,
                                    onStartGeminiLive = {
                                        if (viewModel.capabilities.hasMicPermission()) {
                                            viewModel.startGeminiLive()
                                        } else {
                                            pendingMicAction = "LIVE"
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    onTogglePauseLive = {
                                        if (viewModel.capabilities.hasMicPermission()) {
                                            viewModel.togglePauseGeminiLive()
                                        } else {
                                            pendingMicAction = "LIVE"
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    onStopGeminiLive = viewModel::stopGeminiLive,
                                    onSwitchToListening = viewModel::interruptGeminiLive,
                                    onSpeakBriefing = viewModel::speakActivityBriefing,
                                    onSelectLiveVoice = viewModel::selectLiveVoice,
                                    onToggleMonitoring = viewModel::toggleActivityMonitoring,
                                    onFinishActivityNow = viewModel::finishMonitoredActivityNow,
                                    onDismissCompletedNotice = viewModel::dismissCompletedNotice,
                                    onSignInGoogle = { triggerGoogleSignIn {} },
                                    onOpenAiMemory = viewModel::openAiMemoryTab,
                                    onOpenWebSearch = viewModel::openWebSearchTab,
                                    onOpenImageStudio = viewModel::openImageStudioTab,
                                    onInputChange = viewModel::updateCommandInput,
                                    onSubmitCommand = viewModel::sendMessageOrCommand,
                                    onToggleProposal = viewModel::toggleProposalSelection,
                                    onEditProposalTitle = viewModel::editProposalTitle,
                                    onEditProposalAmount = viewModel::editProposalAmount,
                                    onShiftProposalReminderMinutes = viewModel::shiftProposalReminderMinutes,
                                    onConfirmBatch = viewModel::confirmPreviewBatch,
                                    onResetStage = viewModel::resetCommandStage,
                                    onUndoOperation = viewModel::undoOperation,
                                    onOpenSettings = {
                                        viewModel.refreshCapabilities()
                                        showSettingsOverlay = true
                                    },
                                    onOpenManualTasks = { navigateToTab(ROUTE_TASKS) },
                                    activeAiEngineLabel = activeAiEngineLabel,
                                    onStartVoiceCommand = {
                                        if (viewModel.capabilities.hasMicPermission()) {
                                            viewModel.startVoiceCapture()
                                        } else {
                                            pendingMicAction = "VOICE_COMMAND"
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    onCancelVoiceCommand = viewModel::cancelVoiceCapture,
                                    onOpenCalendar = viewModel::openCalendarTab,
                                    onOpenTodayOverview = viewModel::openTodayOverviewTab,
                                    interactionMode = interactionMode,
                                    onSelectInteractionMode = viewModel::setInteractionMode,
                                    sharedConversationTurns = sharedConversationTurns,
                                    totalConversationTurnCount = totalConversationTurnCount,
                                    onLoadMoreConversationTurns = viewModel::loadMoreConversationHistory,
                                    onClearConversationHistory = viewModel::clearConversationHistory,
                                    voiceNoteState = voiceNoteState,
                                    onStartVoiceNote = {
                                        if (viewModel.capabilities.hasMicPermission()) {
                                            viewModel.startVoiceNoteRecording()
                                        } else {
                                            pendingMicAction = "VOICE_NOTE"
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    onStopAndExtractVoiceNote = viewModel::stopAndProcessVoiceNoteRecording,
                                    onCancelVoiceNote = viewModel::cancelVoiceNoteRecording
                                )
                            }

                            composable(ROUTE_TODAY) {
                                val tasks by viewModel.tasks.collectAsStateWithLifecycle()
                                val taskCategories by viewModel.taskCategories.collectAsStateWithLifecycle()
                                val todayCategoryFilter by viewModel.todayCategoryFilter.collectAsStateWithLifecycle()
                                val selectedTodaySubTab by viewModel.selectedTodaySubTab.collectAsStateWithLifecycle()
                                val reminders by viewModel.reminders.collectAsStateWithLifecycle()
                                val expenses by viewModel.expenses.collectAsStateWithLifecycle()
                                val activityMonitor by viewModel.activityMonitorState.collectAsStateWithLifecycle()

                                TodayScreen(
                                    tasks = tasks,
                                    categories = taskCategories,
                                    selectedCategory = todayCategoryFilter,
                                    reminders = reminders,
                                    expenses = expenses,
                                    preferences = preferences,
                                    activityMonitor = activityMonitor,
                                    initialSubTab = selectedTodaySubTab,
                                    onSelectCategory = viewModel::selectTodayCategory,
                                    onToggleTaskDone = viewModel::toggleTaskDone,
                                    onMarkReminderDone = viewModel::markReminderDone,
                                    onSnoozeReminder = { viewModel.snoozeReminder(it, 15) },
                                    onSkipReminder = viewModel::skipReminder,
                                    onSetDailyDigestEnabled = viewModel::setDailyDigestEnabled,
                                    onSetDailyDigestTime = viewModel::setDailyDigestTime,
                                    onSendDailyDigestNow = viewModel::sendDailyDigestNow,
                                    onNavigateToCommand = { navigateToTab(ROUTE_COMMAND) },
                                    onNavigateToTasks = { navigateToTab(ROUTE_TASKS) },
                                    onNavigateToHistory = { viewModel.openTasksTimelineHistory(todayCategoryFilter) },
                                    onAddCalendarEvent = viewModel::createCalendarEvent
                                )
                            }

                            composable(ROUTE_TASKS) {
                                val tasks by viewModel.tasks.collectAsStateWithLifecycle()
                                val taskSteps by viewModel.taskSteps.collectAsStateWithLifecycle()
                                val taskCategories by viewModel.taskCategories.collectAsStateWithLifecycle()
                                val taskTags by viewModel.taskTags.collectAsStateWithLifecycle()
                                val tasksCategoryFilter by viewModel.tasksCategoryFilter.collectAsStateWithLifecycle()
                                val tasksTagFilter by viewModel.tasksTagFilter.collectAsStateWithLifecycle()
                                val tasksSubFilter by viewModel.tasksSubFilter.collectAsStateWithLifecycle()
                                val reminders by viewModel.reminders.collectAsStateWithLifecycle()
                                val breakdownDialog by viewModel.breakdownDialog.collectAsStateWithLifecycle()

                                val notificationsEnabled = remember(capabilities) {
                                    capabilities.firstOrNull { it.capability == PlatformCapability.NOTIFICATIONS }?.available ?: true
                                }
                                val exactAlarmsEnabled = remember(capabilities) {
                                    capabilities.firstOrNull { it.capability == PlatformCapability.EXACT_ALARMS }?.available ?: true
                                }

                                val tasksActions = remember(viewModel, context, notificationPermissionLauncher) {
                                    TasksRemindersActions(
                                        onSelectCategory = viewModel::selectTasksCategory,
                                        onSelectTag = viewModel::selectTasksTag,
                                        onSelectTaskFilter = viewModel::selectTasksSubFilter,
                                        onAddCategory = viewModel::addCustomCategory,
                                        onUpdateTaskCategoryAndTags = viewModel::updateTaskCategoryAndTags,
                                        onAddTask = viewModel::addTaskManual,
                                        onToggleTaskDone = viewModel::toggleTaskDone,
                                        onToggleTopThree = viewModel::toggleTopThree,
                                        onDeleteTask = viewModel::deleteTask,
                                        onToggleTaskStep = viewModel::toggleTaskStep,
                                        onRequestBreakdown = viewModel::requestAiTaskBreakdown,
                                        onUpdateBreakdownStep = viewModel::updateBreakdownStep,
                                        onRemoveBreakdownStep = viewModel::removeBreakdownStep,
                                        onSaveBreakdown = viewModel::saveApprovedBreakdown,
                                        onDismissBreakdown = viewModel::dismissBreakdownDialog,
                                        onAddReminder = viewModel::addReminderManual,
                                        onMarkReminderDone = viewModel::markReminderDone,
                                        onSnoozeReminder = { viewModel.snoozeReminder(it, 15) },
                                        onSkipReminder = viewModel::skipReminder,
                                        onDeleteReminder = viewModel::deleteReminder,
                                        onRequestNotificationPermission = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                openAppDetailsSettings(context)
                                            }
                                        },
                                        onOpenAlarmSettings = { openExactAlarmSettings(context) }
                                    )
                                }

                                TasksRemindersScreen(
                                    state = TasksRemindersUiState(
                                        tasks = tasks,
                                        taskSteps = taskSteps,
                                        categories = taskCategories,
                                        tags = taskTags,
                                        selectedCategory = tasksCategoryFilter,
                                        selectedTag = tasksTagFilter,
                                        taskFilter = tasksSubFilter,
                                        reminders = reminders,
                                        breakdownDialog = breakdownDialog,
                                        notificationsEnabled = notificationsEnabled,
                                        exactAlarmsEnabled = exactAlarmsEnabled
                                    ),
                                    actions = tasksActions
                                )
                            }

                            composable(ROUTE_VAULT) {
                                val selectedVaultTab by viewModel.selectedVaultTab.collectAsStateWithLifecycle()
                                val memories by viewModel.memories.collectAsStateWithLifecycle()
                                val conversationTurns by viewModel.conversationTurns.collectAsStateWithLifecycle()
                                val recentIntentSummaries by viewModel.recentIntentSummaries.collectAsStateWithLifecycle()
                                val learningState by viewModel.learningState.collectAsStateWithLifecycle()
                                val ideas by viewModel.ideas.collectAsStateWithLifecycle()
                                val notes by viewModel.notes.collectAsStateWithLifecycle()
                                val vocabulary by viewModel.vocabulary.collectAsStateWithLifecycle()
                                val vaultSearchPrefill by viewModel.vaultSearchPrefill.collectAsStateWithLifecycle()
                                val duplicateIdeaPrompt by viewModel.duplicateIdeaPrompt.collectAsStateWithLifecycle()

                                VaultScreen(
                                    selectedTab = selectedVaultTab,
                                    onSelectTab = viewModel::selectVaultTab,
                                    memories = memories,
                                    conversationTurns = conversationTurns,
                                    intentSummaries = recentIntentSummaries,
                                    isCloudSynced = authState.isSignedIn,
                                    learningState = learningState,
                                    ideas = ideas,
                                    notes = notes,
                                    vocabulary = vocabulary,
                                    searchQuery = vaultSearchPrefill,
                                    duplicatePrompt = duplicateIdeaPrompt,
                                    onSearchQueryChange = viewModel::updateVaultSearchPrefill,
                                    onReflectNow = { viewModel.reflectAndLearnFromConversations(silent = false) },
                                    onAddMemory = viewModel::addManualMemory,
                                    onToggleMemoryPinned = viewModel::toggleMemoryPinned,
                                    onDeleteMemory = viewModel::deleteMemory,
                                    onClearHistory = viewModel::clearConversationHistory,
                                    onClearIntentHistory = viewModel::clearIntentHistory,
                                    onAddIdea = viewModel::addIdeaWithDuplicateCheck,
                                    onUpdateIdeaStatus = viewModel::updateIdeaStatus,
                                    onDeleteIdea = viewModel::deleteIdea,
                                    onConfirmDuplicateDecision = viewModel::confirmIdeaDuplicateDecision,
                                    onDismissDuplicatePrompt = viewModel::dismissDuplicateIdeaPrompt,
                                    onAddNote = viewModel::addNoteManual,
                                    onDeleteNote = viewModel::deleteNote,
                                    onAddVocabulary = viewModel::addVocabulary,
                                    onDeleteVocabulary = viewModel::deleteVocabulary,
                                    onEditMemory = viewModel::editMemory
                                )
                            }

                            composable(ROUTE_TOOLS) {
                                val selectedToolsTab by viewModel.selectedToolsTab.collectAsStateWithLifecycle()
                                val webSearchState by viewModel.webSearchState.collectAsStateWithLifecycle()
                                val imageStudioState by viewModel.imageStudioState.collectAsStateWithLifecycle()
                                val shoppingItems by viewModel.shoppingItems.collectAsStateWithLifecycle()
                                val expenses by viewModel.expenses.collectAsStateWithLifecycle()
                                val focusState by viewModel.focusState.collectAsStateWithLifecycle()
                                val focusSessions by viewModel.focusSessions.collectAsStateWithLifecycle()
                                val hasContactsPermission = remember(capabilities) {
                                    capabilities.firstOrNull { it.capability == PlatformCapability.CONTACTS_LOOKUP }?.available ?: false
                                }

                                ToolsScreen(
                                    selectedTab = selectedToolsTab,
                                    onSelectTab = viewModel::selectToolsTab,
                                    webSearchState = webSearchState,
                                    imageStudioState = imageStudioState,
                                    shoppingItems = shoppingItems,
                                    expenses = expenses,
                                    focusState = focusState,
                                    focusSessions = focusSessions,
                                    hasContactsPermission = hasContactsPermission,
                                    onAskGoogleSearch = viewModel::askGoogleSearch,
                                    onClearWebSearch = viewModel::clearWebSearch,
                                    onSetImageMode = viewModel::setImageStudioMode,
                                    onUpdateImagePrompt = viewModel::updateImageStudioPrompt,
                                    onUpdateImageCanvasPreset = viewModel::updateImageStudioCanvasPreset,
                                    onPickImageForEdit = {
                                        runCatching {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }.onFailure {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Photo Picker unavailable on this device. Try creating an image first, then tap Edit This Result.")
                                            }
                                        }
                                    },
                                    onClearSourceImage = { viewModel.setImageStudioSourceBitmap(null) },
                                    onUseGeneratedAsEditSource = viewModel::useGeneratedImageAsEditSource,
                                    onRunImageStudio = viewModel::runImageStudioAction,
                                    onSaveGeneratedImage = {
                                        val bmp = imageStudioState.generatedBitmap
                                        if (bmp != null) {
                                            scope.launch {
                                                val saved = saveBitmapToGallery(context, bmp)
                                                snackbarHostState.showSnackbar(
                                                    if (saved) "Saved image to Pictures / MAX Studio."
                                                    else "Could not save image to Photos."
                                                )
                                            }
                                        }
                                    },
                                    onAddShopping = viewModel::addShoppingManual,
                                    onToggleShoppingBought = viewModel::toggleShoppingBought,
                                    onDeleteShopping = viewModel::deleteShoppingItem,
                                    onAddExpense = viewModel::addExpenseManual,
                                    onDeleteExpense = viewModel::deleteExpense,
                                    onSelectFocusDuration = viewModel::selectFocusDuration,
                                    onSelectPomodoroPhase = viewModel::selectPomodoroPhase,
                                    onUpdateFocusLabel = viewModel::updateFocusLabel,
                                    onStartFocus = { viewModel.startFocusTimer() },
                                    onPauseFocus = viewModel::pauseFocusTimer,
                                    onResetFocus = viewModel::resetFocusTimer,
                                    onCompleteFocusEarly = viewModel::completeFocusEarly,
                                    onRequestContactsPermission = {
                                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                    },
                                    onSearchContacts = { q -> viewModel.contactsAdapter.searchContacts(q) },
                                    onDialCandidate = viewModel::dialCandidate,
                                    activeAiEngineLabel = activeAiEngineLabel,
                                    onOpenSettings = {
                                        viewModel.refreshCapabilities()
                                        showSettingsOverlay = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Global Contact Disambiguation Dialog (triggered from voice command "Call Rahul")
        val disambig = contactDisambiguation
        if (disambig != null) {
            AlertDialog(
                onDismissRequest = viewModel::dismissContactDisambiguation,
                title = { Text("Confirm Contact to Dial") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (disambig.permissionNeeded) {
                            Text("Grant Contacts permission so MAX can look up \"${disambig.query}\" and let you confirm before opening the dialer.")
                        } else if (disambig.candidates.isEmpty()) {
                            Text("No contacts matched \"${disambig.query}\".")
                        } else {
                            Text("Select who you want to open in the Android dialer:")
                            disambig.candidates.take(5).forEach { cand ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cand.displayName, style = MaterialTheme.typography.titleSmall)
                                            Text("${cand.phoneNumber} (${cand.label})", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Button(onClick = { viewModel.dialCandidate(cand) }) {
                                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Dial")
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    if (disambig.permissionNeeded) {
                        Button(onClick = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) }) {
                            Text("Grant Access")
                        }
                    } else {
                        TextButton(onClick = viewModel::dismissContactDisambiguation) { Text("Close") }
                    }
                },
                dismissButton = {
                    if (disambig.permissionNeeded) {
                        TextButton(onClick = viewModel::dismissContactDisambiguation) { Text("Cancel") }
                    }
                }
            )
        }

        // Global Pomodoro Focus Completion Alert Dialog (visible from any tab)
        val activeFocusAlert = focusAlert
        if (activeFocusAlert != null) {
            AlertDialog(
                onDismissRequest = viewModel::dismissFocusCompletionAlert,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = {
                    Text(
                        if (activeFocusAlert.completedPhase == PomodoroPhase.FOCUS) {
                            "Pomodoro Complete! (${activeFocusAlert.completedPomodorosInCycle}/4)"
                        } else {
                            "${activeFocusAlert.completedPhase.displayName} Complete!"
                        }
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "\"${activeFocusAlert.label}\" (${activeFocusAlert.completedMinutes} min) has been logged to your Focus & Action History.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (activeFocusAlert.completedPhase == PomodoroPhase.FOCUS) {
                                "Recommended next step: Take a ${activeFocusAlert.nextRecommendedPhase.defaultMinutes}-minute ${activeFocusAlert.nextRecommendedPhase.displayName.lowercase()}."
                            } else {
                                "Ready to start your next 25-minute Pomodoro focus cycle?"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = viewModel::startNextPomodoroPhaseFromAlert,
                        modifier = Modifier.testTag("pomodoro_alert_start_next_button")
                    ) {
                        Text("Start ${activeFocusAlert.nextRecommendedPhase.shortLabel}")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = viewModel::dismissFocusCompletionAlert,
                        modifier = Modifier.testTag("pomodoro_alert_dismiss_button")
                    ) {
                        Text("Dismiss")
                    }
                }
            )
        }
        }
    }
}

private fun openAppDetailsSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    } else {
        openAppDetailsSettings(context)
    }
}

private fun shareJsonExport(context: Context, json: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_SUBJECT, "MAX Personal Command Center Export")
        putExtra(Intent.EXTRA_TEXT, json)
    }
    val chooser = Intent.createChooser(sendIntent, "Export MAX JSON Data").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}

private suspend fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    val maxEdgePx = 1536
    runCatching {
        val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = true
                val srcW = info.size.width
                val srcH = info.size.height
                val largest = maxOf(srcW, srcH)
                if (largest > maxEdgePx && srcW > 0 && srcH > 0) {
                    val scale = maxEdgePx.toFloat() / largest.toFloat()
                    val targetW = (srcW * scale).toInt().coerceAtLeast(1)
                    val targetH = (srcH * scale).toInt().coerceAtLeast(1)
                    decoder.setTargetSize(targetW, targetH)
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            val largest = maxOf(bounds.outWidth, bounds.outHeight)
            while (largest / sampleSize > maxEdgePx) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } ?: return@runCatching null

        // Normalize HDR / wide-gamut (RGBA_F16) or hardware bitmaps to software ARGB_8888
        if (rawBitmap.config != Bitmap.Config.ARGB_8888) {
            rawBitmap.copy(Bitmap.Config.ARGB_8888, true) ?: rawBitmap
        } else {
            rawBitmap
        }
    }.getOrNull()
}

private suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val filename = "MAX_Studio_${System.currentTimeMillis()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MAX Studio")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@runCatching false
        val wrote = resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        }
        if (!wrote) {
            resolver.delete(uri, null, null)
        }
        wrote
    }.getOrDefault(false)
}
