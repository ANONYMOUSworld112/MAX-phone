# MAX Phone — Performance Baseline & Repository Audit (`PERFORMANCE_BASELINE.md`)

## 1. Repository & Architecture Inventory

| Layer | Key Files Audited | Role |
|---|---|---|
| **Application & Entry** | `app/src/main/java/com/example/MaxApplication.kt`, `MainActivity.kt` | Cold-start entry, Edge-to-Edge window setup, App Check token installation, deferred background warm-up |
| **Root Navigation & State** | `app/src/main/java/com/example/ui/MaxApp.kt`, `MaxViewModel.kt` | Jetpack Navigation Compose host, adaptive `NavigationBar`/`NavigationRail`, lazy Room/Flow subscriptions |
| **Two-Mode Interaction (`LIVE` / `CHAT`)** | `app/src/main/java/com/example/ui/screens/CommandHomeScreen.kt`, `InteractiveVoiceStageSection.kt`, `data/remote/GeminiLiveController.kt`, `platform/SpeechAndTtsController.kt` | Full-duplex `LIVE` voice mode + `CHAT` text mode sharing a single continuous conversation history (`conversation_turns`) |
| **Today & Calendar** | `app/src/main/java/com/example/ui/screens/TodayScreen.kt` | Daily overview, timeline grouping, 42-cell month calendar grid, agenda filtering |
| **Tasks & Reminders** | `app/src/main/java/com/example/ui/screens/TasksRemindersScreen.kt`, `ui/components/TaskOrganizationComponents.kt`, `platform/ReminderScheduler.kt` | Task list, date-wise history timeline, category/tag filters, exact/inexact alarm scheduling |
| **Vault, Memory & History** | `app/src/main/java/com/example/ui/screens/VaultScreen.kt`, `data/history/IntentHistoryManager.kt` | Self-learned AI memories, conversation history turns, ideas, notes, vocabulary |
| **Tools & AI Image Studio** | `app/src/main/java/com/example/ui/screens/ToolsScreen.kt`, `data/remote/GeminiSearchAndImageService.kt`, `GeminiDirectApiClient.kt` | Grounded Google Search, Gemini Image Creation & Editing, Shopping, Expenses, Pomodoro Focus, Dialer |
| **Local Persistence** | `app/src/main/java/com/example/data/local/MaxDatabase.kt`, `MaxEntities.kt`, `MaxDaos.kt`, `UserPreferencesRepository.kt` | Room SQLite (`WRITE_AHEAD_LOGGING`, `Dispatchers.IO` executors) + Jetpack DataStore |
| **Macrobenchmark & Baseline Profile** | `benchmark/src/main/java/com/example/benchmark/StartupBenchmark.kt`, `ScrollAndInteractionBenchmarks.kt`, `BaselineProfileGenerator.kt`, `app/src/main/baseline-prof.txt` | Cold/warm startup, scrolling frame timing (`FrameTimingMetric`), and AOT Baseline Profile rules |

---

## 2. Prioritized Bottlenecks Identified During Audit

1. **High Impact — Missing SQLite Composite Indices on Hot Filter/Sort Columns (`MaxEntities.kt` / `MaxDatabase.kt`)**:
   - `tasks`, `reminders`, `conversation_turns`, `notes`, `ideas`, `shopping_items`, `expenses`, and `user_memories` were queried with `WHERE deleted = 0` and `ORDER BY createdAtUtc DESC` / `triggerAtUtc ASC` / `updatedAtUtc DESC` without composite indices, causing full-table scans and temp B-tree sorts as datasets grew to 500+ tasks, 300+ reminders, and 1,000+ conversation turns.
2. **High Impact — Un-windowed Conversation Turn Loading & Separate `LIVE` vs. `CHAT` Buffers**:
   - `ConversationDao.observeRecentTurns()` had a fixed limit of 80 without progressive window expansion, and `LIVE` mode (`liveState.transcripts`) was not bidirectionally synchronized with `CHAT` mode (`conversation_turns`), nor were `SYSTEM` tool execution outcomes persisted across both modes.
3. **Medium-High Impact — Un-debounced Task Search Input (`TasksRemindersScreen.kt`)**:
   - Typing in the Tasks search bar triggered `computeTasksSnapshot` on every single character keystroke without debouncing, whereas `VaultScreen.kt` debounced search input.
4. **Medium Impact — Cold-Start Home Screen SQLite Subscription Contention (`MaxApp.kt`)**:
   - Subscribing to full conversation history on the very first cold-start frame in `LIVE` mode competed with initial frame traversal. Gating the Room history subscription until `CHAT` mode is selected or 900ms after first frame draw eliminates cold-start I/O contention.
5. **Medium Impact — Missing Explicit ProGuard / R8 Keep Rules (`app/proguard-rules.pro`)**:
   - `app/proguard-rules.pro` contained only template comments; release/benchmark builds with R8 optimization require explicit keep rules for Room entities/DAOs, Kotlinx Serialization generated serializers, and Firebase AI Logic / Firestore classes.
