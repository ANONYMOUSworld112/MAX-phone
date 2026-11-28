# MAX — Personal AI Command Center (Android-First Mobile & Cloud Platform)

**Enterprise-Grade AI Personal Assistant | Android Native Integration (Kotlin) & Flutter Cross-Platform Client**

---

## 🏛️ System Architecture

MAX operates as an autonomous personal command center combining conversational intelligence with reliable application execution:
```
                      ┌─────────────────────────────────────────┐
                      │            USER INSTRUCTION             │
                      │     (Voice Waveform / Text Prompt)      │
                      └────────────────────┬────────────────────┘
                                           │
                                           ▼
                      ┌─────────────────────────────────────────┐
                      │    MAX ANDROID APP (apps/mobile)        │
                      │  - Material Design 3 (Google Stitch)    │
                      │  - Kotlin Native Bridge (MainActivity)  │
                      │  - AlarmManager Exact Reminders         │
                      │  - Riverpod State & Offline-First Cache │
                      └────────────────────┬────────────────────┘
                                           │ HTTPS / Async JSON
                                           ▼
                      ┌─────────────────────────────────────────┐
                      │      MAX API BACKEND (services/api)     │
                      │  - FastAPI Async Engine (Python 3.11)   │
                      │  - Multi-Intent Gemini Function Caller  │
                      │  - Strict Zero-Trust Per-User Isolation │
                      │  - SQLite Async / PostgreSQL Production │
                      └────────────────────┬────────────────────┘
                                           │
         ┌───────────────────┬─────────────┴───────┬───────────────────┐
         ▼                   ▼                     ▼                   ▼
┌─────────────────┐ ┌─────────────────┐  ┌─────────────────┐ ┌─────────────────┐
│ NATIVE CALENDAR │ │ TASK AUTOMATION │  │ EXACT REMINDERS │ │ MEMORY VAULT    │
│ Decoupled from  │ │ Priority Queues │  │ Background      │ │ Encrypted Notes │
│ Google Calendar │ │ Status Tracking │  │ Android Alarms  │ │ & AI Insights   │
└─────────────────┘ └─────────────────┘  └─────────────────┘ └─────────────────┘
```

---

## 📁 Repository Directory Structure (`D:\max-phone`)

```text
D:\max-phone/
├── apps/
│   └── mobile/                          # Android & Flutter Mobile Client
│       ├── android/                     # Complete Native Android Project
│       │   ├── app/
│       │   │   ├── src/main/
│       │   │   │   ├── AndroidManifest.xml   # Edge-to-edge, notifications, alarms
│       │   │   │   ├── kotlin/com/cyberblack/max/
│       │   │   │   │   ├── MainActivity.kt           # MethodChannel native bridge
│       │   │   │   │   ├── MaxNotificationReceiver.kt# High-priority alert dispatcher
│       │   │   │   │   └── MaxBootReceiver.kt        # Reboot alarm rescheduler
│       │   │   │   └── res/                      # M3 themes, styles, colors
│       │   │   ├── build.gradle.kts     # Target SDK 34, Material 1.11.0
│       │   │   └── proguard-rules.pro
│       │   ├── build.gradle.kts
│       │   ├── settings.gradle.kts
│       │   └── local.properties         # sdk.dir pointing to D:\studio-tools
│       ├── lib/
│       │   ├── app/                     # App configuration & theme binding
│       │   ├── common/components/       # 13+ Material Design 3 UI components
│       │   ├── core/                    # ApiClient, WindowSize, NativeBridge, SyncManager
│       │   ├── features/                # 11 Feature Modules (Domain + Data + UI)
│       │   │   ├── assistant/           # Chat, Voice, Function Receipt display
│       │   │   ├── authentication/      # Google ID Token Auth & Session Vault
│       │   │   ├── calendar/            # Native MAX Calendar (Decoupled)
│       │   │   ├── tasks/               # Priority Task Management
│       │   │   ├── reminders/           # Exact Alarms & Recurrent Notifications
│       │   │   ├── home/                # AI Status Orb & Dynamic Briefing HUD
│       │   │   ├── memory/              # Encrypted Personal Vault
│       │   │   ├── ideas/               # Innovation & Self-Evolution
│       │   │   ├── today/               # Daily Command Overview
│       │   │   ├── discover/            # Skill Catalogue
│       │   │   └── settings/            # Device, Model, & Security Settings
│       │   ├── routing/                 # GoRouter Declarative Routing
│       │   └── theme/                   # Stitch Design System Tokens (Dark HUD)
│       └── test/                        # Unit, Riverpod & Widget Test Suite
├── services/
│   └── api/                             # FastAPI Cloud / Local Backend Service
│       ├── app/
│       │   ├── api/v1/                  # Assistant, Auth, Calendar, Tasks, Reminders
│       │   ├── core/                    # Config, Async Engine, Security, JWT
│       │   ├── domain/                  # Business Logic & Tool Execution Engines
│       │   ├── models/                  # SQLAlchemy 2.0 Async ORM Models
│       │   ├── schemas/                 # Pydantic v2 Contract Validation
│       │   └── static/                  # Interactive CyberBlack Stitch Web Preview
│       ├── tests/                       # Pytest Test Suite (100% Pass, 75% Coverage)
│       ├── requirements.txt
│       └── pytest.ini
├── packages/
│   └── contracts/                       # OpenAPI 3.1 Contract (openapi.json)
├── docs/
│   ├── blueprint/                       # Original Product Strategy & Blueprint DOCX/PPTX
│   ├── design/                          # 10 Android Design & M3 Guideline Specifications
│   ├── ARCHITECTURE.md                  # Comprehensive Technical Architecture
│   ├── DECISIONS.md                     # Architecture Decision Records (ADRs)
│   └── PROJECT_AUDIT.md                 # Security, Compliance, & Isolation Audit
├── scripts/
│   ├── run_backend.bat                  # Starts FastAPI backend at http://localhost:8000
│   └── run_tests.bat                    # Runs test suite with coverage report
├── .env.example                         # Environment configuration template
└── .gitignore                           # Git hygiene rules
```

---

## 🚀 Quick Execution Guide

### 1. Launch Backend & Web HUD
```cmd
cd D:\max-phone
scripts\run_backend.bat
```
- **Interactive Web Command Center:** `http://localhost:8000/`
- **Swagger Interactive API Documentation:** `http://localhost:8000/docs`
- **Health Check Endpoint:** `http://localhost:8000/v1/health`

### 2. Run Backend Test Suite
```cmd
cd D:\max-phone
scripts\run_tests.bat
```

### 3. Native Android Build Setup
- **Android SDK:** Configured in `android/local.properties` (`D:\studio-tools`).
- **JDK:** OpenJDK 25 / OpenJDK 17 available in `D:\Android - studio\jbr`.
- **Target SDK:** Android 14 (API 34) with minSdk 26 (Android 8.0 Oreo).
- **Edge-to-Edge:** Native `WindowCompat.setDecorFitsSystemWindows(window, false)` with transparent system bars.
- **Predictive Back Gesture:** Enabled via `android:enableOnBackInvokedCallback="true"`.
- **Actionable Notifications:** Android 13+ `POST_NOTIFICATIONS` with High-Priority notification channels and snooze/done quick actions.
