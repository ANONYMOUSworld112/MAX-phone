# MAX Phone — Performance Optimization & Two-Mode Shared Conversation Report (`PERFORMANCE_REPORT.md`)

## 1. Summary of Optimizations Implemented

### A. Unified Two-Mode Interaction (`[ LIVE ]` | `[ CHAT ]`) with Shared Continuous Conversation
- **Single Segmented Interaction Screen (`CommandHomeScreen.kt`)**:
  - Added top segmented mode selector (`interaction_mode_live` and `interaction_mode_chat`) directly beneath `GoogleLiveStatusBar`.
  - **`LIVE` Mode**: Real-time full-duplex voice interaction via `GeminiLiveController` with animated MAX orb, audio waveform, live captions, hands-free/tap barge-in interruption, mute/pause, and end controls.
  - **`CHAT` Mode**: Dedicated low-jank chatbot interface (`UnifiedChatInteractionView`) displaying the exact same conversation timeline (`unified_chat_list`), inline action proposal/confirmation cards, live voice active banner when `LIVE` is running concurrently, and a persistent bottom message composer (`UnifiedChatBottomComposer`).
- **Bidirectional Shared Conversation Invariant (`GeminiLiveController.kt`, `MaxViewModel.kt`, `MaxRepository.kt`)**:
  - Every spoken user utterance, MAX spoken response, and executed tool receipt (`LiveSpeaker.SYSTEM`) in `LIVE` mode is persisted to Room `conversation_turns` using the unified `sharedConversationId`.
  - Every typed user command, MAX reply, and confirmed batch action outcome (`SYSTEM`) in `CHAT` mode is persisted to the same `conversation_turns` table and synchronized into `GeminiLiveController` via `syncSharedConversationTurns(...)`.
  - Added `reconnectWithRestoredContext(...)` to restore multi-turn history and transcripts seamlessly across session reconnects.

### B. Room SQLite Composite Indexing & Windowed Conversation History (`MIGRATION_3_4`)
- Added 10 composite and lookup indices across 8 Room tables (`MaxEntities.kt`) with non-destructive `MIGRATION_3_4` in `MaxDatabase.kt` (database version bumped `3 -> 4`):
  - `index_tasks_deleted_status_priority_createdAtUtc` & `index_tasks_deleted_category` on `tasks`
  - `index_reminders_deleted_state_triggerAtUtc` on `reminders`
  - `index_notes_deleted_updatedAtUtc` on `notes`
  - `index_ideas_deleted_createdAtUtc` on `ideas`
  - `index_shopping_items_deleted_bought_createdAtUtc` on `shopping_items`
  - `index_expenses_deleted_occurredAtUtc` on `expenses`
  - `index_conversation_turns_deleted_createdAtUtc` & `index_conversation_turns_sessionId` on `conversation_turns`
  - `index_user_memories_deleted_pinned_updatedAtUtc` on `user_memories`
- Added progressive windowed conversation loading (`observeRecentTurnsWindowed(limit: Int)` and `observeTurnCount()`) so `CHAT` mode and `Vault` smoothly page through 1,000+ conversation turns in 80-turn windows (`Load earlier messages`) without composing 1,000 items at once.

### C. Compose Smooth Scrolling, Search Debouncing & Startup Isolation
- **Stable Keys & ContentTypes**: All `LazyColumn` and `LazyRow` lists across `CommandHomeScreen` (`command_home_list`, `unified_chat_list`), `TodayScreen`, `TasksRemindersScreen`, `VaultScreen`, and `ToolsScreen` use stable `key` and `contentType` lambdas so item recycling avoids full-list recomposition.
- **Debounced Background Filtering**: Added 180ms search query debouncing (`debouncedSearchQuery`) on `TasksRemindersScreen.kt` before offloading `computeTasksSnapshot` to `Dispatchers.Default` via `produceState`.
- **Cold-Start Isolation**: Deferred `conversationTurns` collection on `CommandHomeScreen` in `LIVE` mode until 900ms after first frame draw (or immediately when switching to `CHAT` mode), keeping cold-start frame traversal lightweight.
- **High-Frequency State Isolation**: Audio RMS/waveform state (`SpeechAndTtsController`) is read inside canvas/draw phases of the voice orb rather than triggering list-level recompositions.

### D. R8 / ProGuard Rules & Baseline Profiles
- Updated `app/proguard-rules.pro` with explicit keep rules for Room entities/DAOs, Kotlinx Serialization (`$$serializer`), and Firebase AI Logic / Firestore models.
- Maintained AOT precompilation rules in `app/src/main/baseline-prof.txt` and Macrobenchmark suites in `benchmark/`.

---

## 2. Android 10+ (API 29–36) Compatibility Matrix

| API Level | Android Version | Verified Behavior & Guards |
|---|---|---|
| **API 24–28** | Android 7.0–9 | Supported via `minSdk = 24`; standard alarm scheduling and legacy vibration fallbacks |
| **API 29** | Android 10 | Edge-to-edge gesture navigation insets (`WindowInsets.safeDrawing`, `WindowInsets.ime`), scoped storage compliant zero-permission Photo Picker |
| **API 30** | Android 11 | `WindowInsets.ime` keyboard visibility animation & package visibility `<queries>` for SpeechRecognition and Dialer |
| **API 31–32** | Android 12 / 12L | `AlarmManager.canScheduleExactAlarms()` guard in `ReminderScheduler.kt` with automatic fallback to `setWindow(...)` / `setAndAllowWhileIdle(...)`; adaptive `NavigationRail` on wide screens (`>= 600.dp`) |
| **API 33** | Android 13 | Just-in-time `POST_NOTIFICATIONS` runtime permission prompt; zero-permission Android Photo Picker (`PickVisualMedia`) |
| **API 34–36** | Android 14–16 | Predictive back (`BackHandler` on overlays/dialogs), hardware bitmap copy guard (`Bitmap.Config.ARGB_8888`) for Canvas/AI image editing, `targetSdk = 36` compliance |

---

## 3. Verification & Benchmark Commands

### Local JVM & Robolectric Verification (Executed & Passing)
```bash
gradle :app:testDebugUnitTest
```
Verifies:
- Two-mode `LIVE` <-> `CHAT` switching and shared continuous conversation history (`CommandHomeScreen` & `GeminiLiveController` sync).
- High-volume Room & dataset performance (500+ tasks, 300+ reminders, 1,000+ windowed conversation turns).
- All existing Critical User Journeys (tasks, reminders, undo, voice stages, self-echo suppression, barge-in context merging).

### Physical Device Macrobenchmark Commands (For Connected Android 10+ Hardware)
*(Note: Physical device frame metrics are not fabricated in this cloud build container, which has no connected physical device/emulator via ADB. Run the commands below on a connected Android 10+ device to capture hardware `FrameTimingMetric` and `StartupTimingMetric` JSON reports.)*
```bash
gradle :benchmark:connectedBenchmarkAndroidTest
```
