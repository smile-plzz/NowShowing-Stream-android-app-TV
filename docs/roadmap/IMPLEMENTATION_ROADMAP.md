# Implementation Roadmap

Classification tags: **[CRIT]** critical fix, **[STRUCT]** structural refactor, **[VIS]** visual, **[OPT]** optional enhancement. Sizes: S under 1 day, M 1-3 days, L 3-7 days for one agent (rough; calibrate after Phase 1).

## Phase 0 — Baseline and decisions
**Objective:** know where we start; unblock choices.
| Task | Tag | Agent | Size |
|---|---|---|---|
| 0.1 Run `./gradlew testDebugUnitTest assembleDebug assembleRelease`; record results (docs claim 158 tests) | CRIT | 8 | S |
| 0.2 Device baseline per `docs/PERF_BASELINE.md` protocol on the lowest-spec TV available; commit numbers | CRIT | 4 (owner device) | M |
| 0.3 Read-check items marked verify in the audit (R3, R4, A3, A6, backup UI, `HomeScreen` rest) | CRIT | 1 | S |
| 0.4 Add PR requirement for `catalog/` and `.github/` on the repo | STRUCT | 1 | S |
| 0.5 Owner decisions D1-D6 (below) | CRIT | owner | S |
**Dependencies:** none. **Exit:** baseline committed, decisions recorded. **Risk:** no TV hardware means no baseline; mitigate with an Android TV emulator and mark numbers "emulator, not representative".

## Phase 1 — Foundation
**Objective:** one design system, resources, clean deps, contracts.
| Task | Tag | Agent | Size |
|---|---|---|---|
| 1.1 Contract PR (routes, `AppContainer`, `FocusKey`, component stubs) | STRUCT | 1 | M |
| 1.2 Token fixes: tertiary contrast, `NsRatingStar` wiring, type-floor and contrast tests | VIS | 2 | S |
| 1.3 `NsButton` moved out of `ui/player` (pure move, alias old name) | STRUCT | 2 + 7 | S |
| 1.4 `strings.xml` scaffolding and prefix scheme | STRUCT | 2 | S |
| 1.5 Remove unused deps; icons trim; `network_security_config`; backup rules check | CRIT | 4 + 7 | S |
| 1.6 Dependency upgrades in one PR (after confirming latest stable), full test run | STRUCT | 1 | M |
| 1.7 ADR-3 execution (native player build flag or removal) | STRUCT | 7 | M |
**Exit:** `main`-equivalent branch green, no visual change except contrast, contracts merged.
**Risks:** dependency upgrade breaks Robolectric tests; mitigate by upgrading before UI work, separate PR, revert path.

## Phase 2 — Navigation and focus core
| Task | Tag | Agent | Size |
|---|---|---|---|
| 2.1 Extract `AppNavGraph`; tab `saveState/restoreState` | CRIT | 1 | M |
| 2.2 `tvKeys` modifier; long-press and Menu support | CRIT | 3 | M |
| 2.3 Focus groups/restorers; new `ReturnFocus` with `shelfId:imdbId` keys, scroll index | CRIT | 3 | L |
| 2.4 `NsNavBar` replaces `TvTopBar` on all 7 screens | VIS | 2 + 3 | M |
| 2.5 `NsShelf` with pivot scrolling spike (ADR-2 result) | STRUCT | 3 + 2 | M |
| 2.6 Key-event test harness and focus-walk test | CRIT | 8 | M |
**Exit:** acceptance Navigation section passes on all current screens (unchanged layouts).
**Risks:** focus restore for lazy lists is timing dependent; mitigate with retry-after-composition and tests on a slow Robolectric clock plus real device pass.

## Phase 3 — Screen modernization (parallel by owner)
| Task | Tag | Agent |
|---|---|---|
| 3.1 Home: hierarchy, hero, cards 176x264, parallel shelves, section hide (N-1, N-2, N-5) | VIS/CRIT | 5 (+4 for VM) |
| 3.2 Browse, Moods, Search: chips, grid, filters, sparse states | VIS | 5 |
| 3.3 Details: Play-first, next-up label, episode actions, split file | VIS/STRUCT | 6 |
| 3.4 Watchlist and Library: sort, undo, backup entry | VIS | 6 |
| 3.5 Settings: four groups, Test key | VIS | 6 |
| 3.6 Player: shared components, HUD, token alignment, split file | STRUCT | 7 |
| 3.7 Delete `TvFocusableCard`, `TvContentRow`, `TvTopBar`, `TvSectionTab`, color aliases | STRUCT | 2 |
**Exit:** every screen matches UX spec; zero legacy component usage; strings fully externalized.
**Risks:** screens diverge visually; mitigate with the debug component gallery and Agent 2 review gate.

## Phase 4 — Features
| Task | Tag | Agent |
|---|---|---|
| 4.1 Next-up logic (N-4) | OPT | 6 |
| 4.2 Onboarding (N-6) | OPT | 5 |
| 4.3 Catalog collections (N-10) | OPT | 5 |
| 4.4 Source memory (N-7), DB v4 | OPT | 6 (if approved) |
| 4.5 Watch Next (N-8) | OPT | 6 (if approved) |
| 4.6 Hero preview (N-3) | OPT | 5 (only if perf budget allows) |
**Exit:** each shipped feature has spec, tests, copy, remote walk-through.

## Phase 5 — Performance
| Task | Tag | Agent |
|---|---|---|
| 5.1 Baseline Profile and Macrobenchmark | STRUCT | 4 |
| 5.2 Recomposition audit of Home/Browse (counts before/after) | CRIT | 4 |
| 5.3 Image sizing and decode checks on 4K | CRIT | 4 |
| 5.4 Low-memory run (1 GB TV or emulator constraint) with App Health recorder | CRIT | 4 + 8 |
**Exit:** budgets in QA doc met.

## Phase 6 — Integration, regression, release
| Task | Agent |
|---|---|
| 6.1 Full regression matrix, device matrix, long-session soak (2 h browse and play) | 8 |
| 6.2 Docs consolidation and drift fix; archive old handoffs | 9 |
| 6.3 RC build, release notes, migration notes, version bump through scripts | 9 |
| 6.4 Owner on-device sign-off, then stable | owner |
**Exit:** `ACCEPTANCE` checklist ticked with evidence.

## Dependency summary
`0 -> 1 -> 2 -> 3 -> {4, 5} -> 6`. Within Phase 3 the owner groups (5, 6, 7) are independent. Within Phase 1, 1.2-1.5 run parallel after 1.1.

## Owner decisions needed
| ID | Question | Recommendation |
|---|---|---|
| D1 | Which physical TV(s) are the lowest supported target? | Name the cheapest device in use; baseline against it |
| D2 | Keep or remove native Media3 (ADR-3) | Keep behind a build flag |
| D3 | Opt in to optional TMDB artwork key (N-9, ADR-6)? | Defer; ship rest first |
| D4 | Approve DB v4 and Watch Next (N-7, N-8)? | Approve N-7 later; N-8 optional |
| D5 | Canonical repo name (`...Android-TV` vs `...android-app-TV`) | Match what the in-app updater and catalog URLs use today |
| D6 | Is the shared public OMDb key acceptable long term? | Add Test key and onboarding prompt for personal keys |

## Progress log
- Phase 0.1 baseline (2026-12-12, local, JDK 21): 171 tests; `DatabaseMigrationAndBackupTest.resetData_keepWatchlistRespectsFlag` failed once with `SQLiteBusyException` and passed on rerun (flaky, Robolectric SQLite locking). Not yet root-caused.
- Phase 1 partial: 1.2 `NsTextTertiary` alpha 0.40 -> 0.50 (>=4.5:1 on all surfaces, `ContrastTest`); 1.5 removed unused `tv-foundation`/`tv-material`.
- Phase 2 partial: 2.1 `AppNavGraph` extracted with tab `saveState/restoreState`; 2.2 `tvKeys` modifier added (not yet wired to screens); 2.4 `TvTopBar` now delegates to `NsNavBar` (scrollable, focus restorer) on all 7 screens.
- Follow-up: `FocusKey` helper (`{shelfId}:{imdbId}`) used by all card call sites; nav labels moved to `strings.xml`; `FocusKeyAndKeysTest` added; Robolectric `sqliteMode=NATIVE` fixes the flaky `DatabaseMigrationAndBackupTest` (legacy mode locked across `Dispatchers.IO` threads). Two clean full runs. `backup_rules.xml`/`data_extraction_rules.xml` verified to exclude `metadata.xml`.
- Not done: 1.1 full contract PR, 1.3, 1.6, 1.7, 1.5 `network_security_config` (superseded: PR 26 denies cleartext via `network_security_config`, unverified on device), 2.3 scroll-index restore and `focusRestorer` per shelf, 2.5, focus-walk test; no device or emulator run.
- Follow-up 2: per-shelf `focusRestorer` on `TvContentRow`. Source has no hardcoded `http://` URLs (only scheme stripping in `ContentBlockEngine`), but WebView providers may load HTTP subresources and `network_security_config` also governs WebView on API 28+; PR 26 now denies cleartext, so on-device provider playback must be checked. `NsButton` move skipped: `TvPlayerActionButton` is `internal` in `PlayerScreen.kt` and moving it is best done with the Phase 3.6 file split.
- Follow-up 3: all `fontSize` literals below 16 sp outside `ui/player/` raised to 16 sp (about 70 sites), guarded by `TypeFloorGuardTest`. Player/WebEmbed (~26 sites) left for 3.6 per ADR-9. `TvSectionTab` kept in Settings (its focus-entry requester is not supported by `NsSegmentedControl` yet). Release APK (`assembleRelease`, debug-signed without keystore) builds, 10.5 MB, aapt shows leanback launcher, signature verifies. Layout impact of 16 sp bump not eyeballed on a device.

## Execution log
### 2026-12-12 (Phase 0/1 subset; **no Android SDK in the work environment, nothing below was built or run**)
Done by static change only: 1.2 (tertiary text raised 40% -> 54%, about 3.6:1 -> 5.5:1; card rating star uses `NsRatingStar`; `DesignSystemTest` now alpha-blends and checks all text tokens on all surfaces), 1.5 (removed `tv-foundation`, `tv-material`, `logging-interceptor`; `network_security_config` denies cleartext, no `http://` provider URL exists in source; backup rules already exclude `metadata.xml`, audit R4 verified), 0.4 (`.github/CODEOWNERS`), 6.2 partial (`ARCHITECTURE.md` schema v3, `KNOWN_LIMITATIONS.md` backup note).
Verified by reading: R3, R4, A6 (appcompat is required by `Theme.AppCompat`; kept).
Not done: everything else, notably 0.1/0.2 baselines, 1.1, 1.3, 1.4, 1.6, 1.7, Phases 2-6, owner decisions D1-D6. First action for the next session with an SDK: `./gradlew testDebugUnitTest assembleDebug assembleRelease`.
- Step 7 status: Settings already had four groups and Test key before this work. Added N-2 (hide Home shelves): `HomeShelves`/`HomeShelfPrefs`, toggles in Settings > Playback, hidden shelves are not loaded and not rendered, `HomeShelvesTest`. Reorder done in follow-up: Up/Down buttons, saved order, `HomeShelves.orderedIds/moved/visibleOrder` tested.
- Step 9 status: not started; Baseline Profile and Macrobenchmark need a TV or Android TV emulator. `profileinstaller` dependency is in place.
