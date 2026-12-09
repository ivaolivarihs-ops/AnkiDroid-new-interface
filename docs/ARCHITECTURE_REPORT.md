# AnkiDroid Modern UI Redesign — Technical Architecture Report

## 1. Executive Summary
This report maps the architecture of the uploaded `ankidroid/Anki-Android` codebase (`ankiBackend = 0.1.77-anki26.09.4`, `kotlin = 2.4.20`, `androidxComposeBillOfMaterials = 2026.09.00`) to establish strict boundaries between **immutable Anki core infrastructure** and **UI/presentation layers** targeted for redesign.

---

## 2. Module & Package Architecture

| Module | Role | Modification Policy |
| :--- | :--- | :--- |
| `:libanki` | Kotlin wrappers over Anki's Rust core (`Collection`, `Scheduler`, `Sync`, `Media`, `Decks`, `Note`, `Card`, `BackendStats`, `BackendImportExport`) | **DO NOT MODIFY** |
| `rsdroid` (Maven: `anki-backend-android`, `anki-backend-core`, `anki-android-backend-testing`) | Prebuilt JNI + Protobuf bridge to Anki Desktop's Rust `rslib` + SQLite storage | **DO NOT MODIFY** |
| `:api` | `FlashCardsContract` & external ContentProvider contract | **DO NOT MODIFY** |
| `:common` / `:common:android` | Shared utilities and `com.ichi2.compose.theme` (`AnkiDroidTheme`, `Colors.kt`, `Dimensions.kt`, `Borders.kt`) | Extend theme tokens only |
| `:AnkiDroid` | Android app UI, ViewModels, services, `CollectionManager`, `Sync.kt`, `CardContentProvider` | **UI & ViewModels only** (keep `CollectionManager`, `Sync.kt`, `services/`, `provider/` intact) |
| `:feature:browse` | Card Browser feature module (`CardBrowserFragment`) | UI polish only |
| `:note-editor` | Note Editor feature module | UI polish only |
| `:widgets` | Home screen widgets | UI polish only |

---

## 3. Core Backend, Database, Scheduler, Sync & Media (Protected Boundary)

1. **Collection & Database (`CollectionManager.kt`, `libanki/Collection.kt`, `libanki/DB.kt`, `libanki/Storage.kt`)**
   - `CollectionManager.withCol { ... }` serializes all SQLite/Rust operations on a coroutine queue to prevent database locks and UI-thread stalls.
   - Card, note, deck, and notetype IDs are owned by `rslib` and must never be generated or mutated outside `Collection` / `undoableOp`.
2. **Scheduling (`libanki/sched/Scheduler.kt`, `Counts.kt`, `DeckNode.kt`, `Ease.kt`)**
   - Both FSRS and SM-2 scheduling, learning/relearning/review state transitions, and `revlog` history are executed in Rust via `GeneratedBackend` (`getQueuedCards`, `answerCard`, `counts`).
3. **AnkiWeb Synchronization (`AnkiDroid/Sync.kt`, `libanki/Sync.kt`)**
   - `syncCollection` and `syncMedia` delegate directly to `rsdroid` using `SyncAuth` and AnkiWeb endpoints (`FULL_DOWNLOAD`, `FULL_UPLOAD`, `NORMAL_SYNC`, `serverMediaUsn`).
   - **Rule:** Never alter sync protocol calls, `SyncAuth`, or conflict resolution flows.
4. **Media & Import/Export (`libanki/Media.kt`, `libanki/BackendImportExport.kt`, `libanki/Sound.kt`)**
   - Handles `collection.media`, `[sound:...]` / `<img>` extraction, `checkMedia`, and `.apkg` import/export.
5. **WebView Card & Backend Page Bridge (`AnkiDroid/pages/AnkiServer.kt`, `PostRequestHandler.kt`)**
   - Serves card HTML/CSS/JS, MathJax, `congrats.html`, and `graphs` (`BackendStats.kt`) over localhost.

---

## 4. UI Layer & UI ↔ Backend Dependency Map

| Screen / Area | Current Entry Points | Backend Dependencies | Redesign Strategy |
| :--- | :--- | :--- | :--- |
| **Home & Deck Selection** | `DeckPicker.kt`, `DeckPickerViewModel.kt`, `DisplayDeckNode.kt` | `flowOfDeckList`, `flowOfCardsDue`, `flowOfStudiedTodayStats`, `toggleDeckExpand`, `selectDeck` | Replace XML `RecyclerView` with `ModernDeckPickerScreen` (Compose `LazyColumn` + `DailyProgressBanner` + `DeckCard`) |
| **Review Screen & Controls** | `ReviewerFragment.kt`, `ReviewerViewModel.kt`, `AnswerArea.kt`, `StudyCountsView.kt` | `countsFlow`, `answerButtonsNextTimeFlow`, `onShowAnswer()`, `answerCard(Rating)`, `SafeWebViewLayout` | Keep `SafeWebViewLayout` for 100% Anki Desktop card parity; wrap with `ModernReviewerChrome` + existing Compose `AnswerArea` |
| **Statistics & Progress** | `Statistics.kt`, `BackendStats.kt` | `graphsRaw`, `cardStatsRaw`, `AnkiServer` | Add native `ModernProgressSummaryCard` on Home + keep full `Statistics` backend graphs accessible |
| **Navigation & Settings** | `AnkiDroidNavigator.kt`, `BottomNavController`, `preferences/` | `Navigator`, `Prefs.kt`, `UiConfigPrefs.kt` | Introduce `ModernBottomNavBar` and grouped `ModernSettingsOverview` routing to `PreferencesDestination` |

---

## 5. 4GB RAM Performance & Memory Guardrails

- **No full-collection memory loading:** Consume `FlattenedDeckList` (`DisplayDeckNode`) lazily in `LazyColumn` with stable `key = { it.did }` and `contentType`.
- **On-demand media only:** Never preload `collection.media`; let `SafeWebViewLayout` / `AnkiServer` stream media per active card.
- **Lightweight animations:** Use short deterministic `tween` transitions (`<= 220ms`) and avoid offscreen `RenderEffect` blurs or unbounded particle/shimmer loops.
- **Immutable Compose state:** Mark all UI state/token models `@Immutable` to minimize recomposition allocations.

---

## 6. Synchronization & Build Verification Checklist

Before declaring a release ready:
- [ ] `./gradlew :AnkiDroid:testFullDebugUnitTest` passes (using `rsdroid-testing.jar`).
- [ ] `./gradlew :AnkiDroid:assembleFullDebug` produces an installable APK.
- [ ] Existing decks load with identical `DeckId`, `CardId`, `NoteId`, and `ModelId` values.
- [ ] Reviewing cards updates FSRS/SM-2 intervals and `revlog` via `ReviewerViewModel.answerCard`.
- [ ] AnkiWeb sync pushes reviews to Anki Desktop and pulls Desktop changes back without duplicating cards or losing media.
