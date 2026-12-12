# Multi-Agent Execution Plan

## 0. Reality check

The codebase is about 8k lines of production Kotlin in one module. Nine simultaneous agents would collide on a handful of hot files (`NsComponents.kt`, `Theme.kt`, `MainActivity.kt`, `strings.xml`, `build.gradle.kts`). The roles below are kept as requested, but they run in **waves**, and several roles can be one agent session. Recommended staffing: 5 concurrent at peak (Waves 2-3), usually 3.

Agents that need hardware (QA, Performance) are blocked without a physical Android TV or a TV emulator image. Agents write and run JVM tests themselves, but on-device checks need the owner or a device-connected session.

## 1. Waves

| Wave | Agents active | Goal | Gate to next wave |
|---|---|---|---|
| 0 | 1, 4, 8 | Baseline: build, tests, device metrics, owner decisions | Baseline doc committed; decisions D1-D6 answered |
| 1 | 1, 2, 9 | Contracts frozen: tokens, component signatures, routes, focus API, strings scheme | Contract PR merged; `main` green |
| 2 | 2, 3, 4, 8 | Foundation: components, nav graph, focus infra, dep cleanup, file splits | Nav and focus tests green; no screen redesign yet |
| 3 | 5, 6, 7, 3, 8 | Screens in parallel by area (Home/Browse/Mood/Search; Details/Library/Settings; Player) | Each screen passes its section of acceptance criteria |
| 4 | 4, 5, 6, 8 | Features and performance tuning | App Health numbers meet budget |
| 5 | 8, 9, 1 | Regression, docs, release candidate | Acceptance doc fully ticked |

## 2. Agent assignments

### Agent 1 — Technical Lead / Architect
- **Objective:** keep one coherent design; own contracts and integration.
- **Inspect:** `MainActivity.kt`, `ui/navigation/`, `data/repository/MediaRepository.kt`, `build.gradle.kts`, all of `docs/architecture/`.
- **Responsibilities:** write contract PR (routes, `AppContainer`, `FocusKey`, component APIs, `LibraryStore`/`MetadataSource`); review every PR; resolve ADR-3 to 6 with the owner; merge order.
- **May modify:** `app/` (new package), `build.gradle.kts`, `settings.gradle.kts`, `docs/architecture/**`, `docs/agents/**`.
- **Depends on:** owner decisions. **Delivers:** contract PR, merged integration branches, ADR updates.
- **Accept:** contracts compile with stubs; no cyclic package dependency (`ui` -> `data` only through ViewModels).
- **Conflicts:** everyone touches `MainActivity` during nav extraction; Agent 1 does that extraction alone in Wave 2 first.
- **Tests:** compile, all existing JVM tests, new `AppNavGraphTest` (Robolectric).

### Agent 2 — UI/UX Designer (design system)
- **Objective:** one design system, fully adopted.
- **Inspect:** `ui/theme/*`, `ui/common/*`, `DesignSystemTest`, `TvPolishTest`.
- **Responsibilities:** raise tertiary contrast, wire `NsRatingStar`, single `NsPosterCard`, `NsWideCard`, `NsShelf`, `NsNavBar`, `NsButton` (moved out of player), `NsDialog`, `NsStateMessage` variants; strings migration helpers; delete legacy aliases and `Tv*` components after migration; type-floor and contrast tests.
- **May modify:** `ui/theme/**`, `ui/common/**`, `res/values/strings.xml` (append only, own prefix `ds_`), `DesignSystemTest`.
- **Depends on:** Agent 1 contracts. Blocks 5, 6, 7.
- **Deliverables:** component gallery debug screen (route only in debug builds) for visual review and screenshot tests.
- **Accept:** 0 `fontSize =` literals outside `theme/`; every text/background pair >= 4.5:1; `grep` shows no legacy alias usage.
- **Conflicts:** `NsComponents.kt` is the hot file. Only Agent 2 edits it; others request changes by issue.
- **Tests:** `DesignSystemTest`, screenshot (Roborazzi or Paparazzi **if adopted**; otherwise Robolectric semantic tests), contrast unit test.

### Agent 3 — Navigation Specialist
- **Objective:** deterministic D-pad behavior per `UX_NAVIGATION_SPEC.md`.
- **Inspect:** `ReturnFocus.kt`, `TvFocusableCard.kt`, `MainActivity.kt`, `ui/player/PointerMotion.kt`, `docs/REMOTE_NAVIGATION.md`.
- **Responsibilities:** `tvKeys` modifier, focus groups/restorers, `FocusKey` store, tab `saveState`, Back rules, long-press/Menu context menus, Player exit rule, focus-trap tests, spike on pivot scrolling (ADR-2).
- **May modify:** `ui/common/ReturnFocus.kt`, new `ui/common/Focus*.kt`, `ui/common/TvKeys.kt`, navigation lambdas in screens **only** inside focus-related lines; `MainActivity` after Agent 1 hands over.
- **Depends on:** 1 (nav graph), 2 (components accept focus modifiers). **Delivers:** focus API docs, test harness that simulates key events.
- **Accept:** UX spec section 2 rules 1-8 each covered by a test; tab round trip restores scroll and focus.
- **Conflicts:** screens owned by 5/6/7; Agent 3 supplies helper APIs and reviews, screen owners wire them.
- **Tests:** Compose UI tests with `performKeyInput`, Robolectric; physical remote pass.

### Agent 4 — Performance Engineer
- **Objective:** measured, budgeted performance.
- **Inspect:** `HomeViewModel`, `MediaRepository`, `NowShowingApp`, `diagnostics/*`, `docs/PERF_BASELINE.md`.
- **Responsibilities:** device baseline run (needs hardware); Baseline Profile + Macrobenchmark module; parallelize Home loading, per-shelf state; image request sizing; remove `Loading…` text layer; deps cleanup (unused, icons, logging interceptor); R8 check; startup trace; recomposition counts.
- **May modify:** `HomeViewModel.kt`, `data/repository/**`, `NowShowingApp.kt`, `build.gradle.kts` (dependency block only, coordinated with Agent 1), new `baselineprofile/` and `benchmark/` modules, `docs/qa/perf/**`.
- **Depends on:** a TV device or emulator. **Blocks:** nothing, but gates release.
- **Accept:** budgets in QA doc met or documented exception; before/after numbers committed.
- **Conflicts:** `HomeScreen`/`HomeViewModel` shared with Agent 5; Agent 4 owns the ViewModel, Agent 5 owns the composable.
- **Tests:** repository tests unchanged green; new tests for parallel loading and cancellation.

### Agent 5 — Home and Discovery
- **Objective:** Home, Browse, Moods, Search per specs.
- **Inspect:** `ui/home/*`, `ui/browse/*`, `ui/mood/*`, `ui/search/*`, `domain/mood/*`, `catalog/catalog.json`.
- **Responsibilities:** F-HOME-*, F-BROWSE-*, F-SEARCH-*, N-1, N-2, N-5, N-10; hide dead Continue shelf; hero redesign; hierarchy; section visibility.
- **May modify:** those four UI packages, `domain/mood/**`, `catalog/**` (content only, via PR).
- **Depends on:** 2, 3. **Conflicts:** `HomeViewModel` with Agent 4; `SettingsScreen` for section toggles (request Agent 6 add the row).
- **Accept:** UX spec per-screen sections for Home/Browse/Moods/Search; existing tests (`BrowseLoadingTest`, `MoodLoadingTest`, `YearSortTest`, `MoodYearPickerTest`) green.
- **Tests:** screen focus tests, state tests (loading/empty/error/offline).

### Agent 6 — Content Experience
- **Objective:** Details, Watchlist, history, Settings.
- **Inspect:** `ui/details/*`, `ui/library/*`, `ui/settings/*`, `data/db/*`, `playback/EpisodeProgression.kt`, `DatabaseMigrationAndBackupTest`.
- **Responsibilities:** F-DET-*, F-LIB-*, F-SET-*, N-4, N-6, N-7 (if approved), split the three big files, `LibraryStore`.
- **May modify:** those packages and `data/db/**`; DB changes only via migration + test.
- **Depends on:** 2, 3. **Conflicts:** `NowShowingDatabase.kt` (only Agent 6 edits), `strings.xml`.
- **Accept:** v3->v4 (if any) migration test with fixture; watched/next-up unit tests; Settings 4 groups.
- **Tests:** existing DB and settings tests plus new ones.

### Agent 7 — Playback and Integration
- **Objective:** zero regressions in playback, small visual alignment only.
- **Inspect:** `ui/player/*`, `playback/*`, `domain/source/*`, `privacy/*`, `assets/ad_overlay_cleanup.js`, `docs/WEB_PLAYBACK.md`, `PLAYBACK_COMPATIBILITY.md`.
- **Responsibilities:** extract shared widgets out of `ui/player`, split `PlayerScreen`, 4 s auto-hide HUD, apply tokens, `network_security_config`, ADR-3 execution, provider list sanity (dead hosts), key handling parity.
- **May modify:** `ui/player/**`, `playback/**`, `domain/source/**`, `privacy/**`, `AndroidManifest.xml` (network config only).
- **Depends on:** 2. **Constraint:** ADR-9; behavior changes need owner on-device confirmation.
- **Accept:** `WebEmbedPolicyTest`, `EmbedHostLifecycleTest`, `PointerMotionTest`, `QrOverlayCleanupTest`, `ContentBlockEngineTest`, `PlaybackCoordinatorTest` all green; manual provider pass on 3 providers.

### Agent 8 — QA and Testing
- **Objective:** evidence of correctness.
- **Inspect:** all tests, `docs/QA_TEST_PLAN.md`, `TV_ACCEPTANCE.md`.
- **Responsibilities:** executable acceptance checklist, instrumented test setup (`androidTest` does not exist), key-event test harness, focus audit script (walks every screen by D-pad), regression matrix, device matrix, bug triage.
- **May modify:** `app/src/test/**`, `app/src/androidTest/**` (new), `docs/qa/**`, CI workflow (test jobs).
- **Depends on:** all. **Accept:** matrix in QA doc executed and recorded for each RC.

### Agent 9 — Documentation and Release
- **Objective:** repo docs match code; release trains cleanly.
- **Inspect:** `docs/**`, `README.md`, `CHANGELOG.md`, `scripts/*.py`, `.github/workflows/build-apk.yml`, `docs/RELEASE_*`.
- **Responsibilities:** archive overlapping handoffs into `docs/archive/`, fix `ARCHITECTURE.md` (schema v3, `watched_episodes`), limitations, remote-nav doc; changelog; version bump through the existing version-truth script; release notes; migration notes.
- **May modify:** `docs/**`, `README.md`, `CHANGELOG.md`, `scripts/**`, `.github/workflows/**` (with Agent 8), version fields in `app/build.gradle.kts` (release commits only).
- **Accept:** `scripts/test_version_truth.py` and packaging tests pass; docs mention no feature that does not exist.

## 3. Coordination rules

1. **Contracts first.** Wave 1 PR defines the interfaces; later work targets them. Changes to a contract need Agent 1's approval and a note in `docs/architecture/CONTRACT_CHANGELOG.md`.
2. **One owner per file.** Ownership is the "may modify" lists above. Need a change in someone else's file? Open an issue assigned to the owner; do not edit.
3. **Hot files.** `NsComponents.kt` (Agent 2), `MainActivity`/`AppNavGraph` (Agent 1 then 3), `NowShowingDatabase.kt` (Agent 6), `strings.xml` (append-only with per-agent key prefixes: `ds_`, `nav_`, `home_`, `det_`, `set_`, `pl_`), `build.gradle.kts` (Agent 1 merges; Agents 4 and 7 propose diffs).
4. **Branches.** `integration/overhaul` is protected. Each agent works in its own worktree on `agent/<n>-<topic>`; PR into `integration/overhaul`; Agent 1 merges after review and green CI. `main` only gets the release merge.
5. **Small PRs.** One audit ID or task ID per PR, under about 400 changed lines where possible. Pure moves (file splits) are separate PRs from behavior changes.
6. **Evidence in every PR:** what changed, audit/task IDs, tests run with result, screenshots or focus-walk notes, and anything not verified.
7. **Review:** every PR gets a second-agent review; UI PRs reviewed by Agent 3 for focus and Agent 2 for tokens; DB PRs by Agent 1.
8. **No drive-by changes.** Do not reformat files you do not own.
9. **Tracker.** `docs/roadmap/TASKS.md` table (ID, owner, status, depends-on, PR). Agent 1 updates daily.
10. **Stop conditions.** If a task requires changing provider behavior, schema outside the plan, or adding a dependency not in the architecture doc, stop and ask Agent 1.

## 4. Dependency map

```
Owner decisions ──> A1 contracts ──> A2 components ──┬──> A5 Home/Browse/Mood/Search ─┐
                          │                           ├──> A6 Details/Library/Settings ├──> A8 regression ──> A9 release
                          ├──> A3 focus/nav ─────────┤──> A7 Player                   │
                          └──> A4 perf (baseline can start in Wave 0) ──────────────────┘
```
