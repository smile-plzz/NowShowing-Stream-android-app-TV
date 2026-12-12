# Target Architecture and Technical Decisions

Principle: evolve the current structure. No framework swaps. Every change is justified by an audit ID.

## 1. Target package layout (single module)

```
com.nowshowing.tv
  app/            NowShowingApp, AppContainer (manual DI), AppNavGraph, Routes
  data/           api/, db/ (split by table group), model/, repository/
  domain/         mood/, recommendation/, source/, library/ (next-up logic)
  playback/       resolver, coordinator, preferences (unchanged behavior)
  privacy/        unchanged
  diagnostics/    unchanged
  ui/
    theme/        Color, Type, Spacing, Shape, Motion (single source)
    common/       Ns* components, tvKeys, focus helpers, state messages
    home/ browse/ mood/ search/ details/ library/ settings/ player/
```
Splits: `PlayerScreen` -> `PlayerScreen` + `PlayerHud` + `SourcePanel` + `EpisodePanel`; `DetailsScreen` -> hero, actions, season/episode list, sources; `SettingsScreen` -> one file per group; `NowShowingDatabase` -> keep the helper, move table-specific methods into `WatchlistStore`, `HistoryStore`, `MetadataStore` classes sharing one helper. Behavior-preserving moves land first, with the existing tests green, before any redesign touches the file.

## 2. Layers and contracts

| Layer | Rule |
|---|---|
| UI | Composables are stateless over `UiState`; events up via lambdas. No repository access. |
| ViewModel | Exposes one `StateFlow<UiState>` per screen (Home: one per shelf). Created by a shared `ViewModelProvider.Factory` taking `AppContainer`. |
| Repository | `MediaRepository` stays the single metadata entry point. Public surface behind small interfaces (`MetadataSource`, `LibraryStore`) so tests substitute fakes without Robolectric. |
| Data | SQLite helper plus stores. Network via the existing OkHttp/Retrofit client. |

**Shared contracts to freeze before parallel work (Agent 1 owns):**
1. `Routes` and nav argument types (`TitleRef(imdbId, type)`).
2. `NsTheme` tokens and `NsTypography` names.
3. Component signatures for `NsPosterCard`, `NsShelf`, `NsButton`, `NsNavBar`, `NsStateMessage`, `NsDialog`.
4. `FocusKey` format `"{shelfId}:{imdbId}"` and `ReturnFocusState` API.
5. `strings.xml` key naming.
6. `LibraryStore` and `MetadataSource` interfaces.

## 3. Navigation architecture
- `AppNavGraph(navController, container)` extracted from `MainActivity` (removes six duplicated lambdas).
- Top-level tabs: `navigate(route){ popUpTo(Home){ saveState = true }; launchSingleTop = true; restoreState = true }`.
- ViewModels scoped to the back-stack entry (current), which `saveState` retains.
- Focus state as in UX spec, stored in a `rememberSaveable` map per entry.

## 4. State and performance rules
- Collect with `collectAsStateWithLifecycle` (already used).
- Lists: stable keys, `contentType`, immutable UI models (`@Immutable` or kotlinx immutable collections only if recomposition counts demand it).
- Images: Coil with explicit `size()`, memory cache 16 MiB (kept), no crossfade, `allowHardware(true)`.
- Home: shelves launch in parallel, each updates only its own flow.
- No `Thread`/`GlobalScope`; app-level jobs on an `AppContainer` scope with `SupervisorJob`.
- Baseline Profile covering Home -> Details -> Back and tab switches. Macrobenchmark module (needs a real device or Android TV emulator).

## 5. Data model changes

| Change | Version | Notes |
|---|---|---|
| None required for UI overhaul | v3 stays | Safe default. |
| N-7 `last_good_source` (later) | v4 | `ALTER TABLE recently_opened ADD COLUMN last_good_source TEXT`; additive; extend `DatabaseMigrationAndBackupTest` with v3->v4. |
| Home section prefs | prefs file | Not DB. |
Rules: additive only; never drop a column; migration tests built from a real v2 and v3 fixture DB checked into test resources; backup/restore format versioned.

## 6. Dependency plan

| Action | Item | Reason |
|---|---|---|
| Remove | `androidx.tv:tv-foundation:1.0.0-alpha11`, `tv-material` (if still unused after Ns migration) | Unused alpha artifact (N5) |
| Remove | `okhttp:logging-interceptor` | Level NONE, adds nothing |
| Decide | Media3 exoplayer/hls/dash/ui | ADR-3 |
| Replace | `material-icons-extended` with the ~15 used vectors as local drawables or `material-icons-core` | APK/compile cost |
| Upgrade | Compose BOM, AGP, Kotlin, Media3 (if kept), Coil, lifecycle, navigation | Check latest stable first; upgrade in a dedicated PR with green CI and unchanged behavior |
| Add | `androidx.profileinstaller`, `androidx.benchmark:benchmark-macro-junit4` (test module), `androidx.tvprovider` (only if N-8) | Startup and Watch Next |
| Keep | Retrofit, OkHttp, Gson, Coil, Robolectric | Working; migration not justified |

## 7. Architecture Decision Records

**ADR-1 Keep single module, manual DI.** Hilt/Koin cost build time and learning for 8 ViewModels. `AppContainer` plus a factory gives test seams. Revisit past about 15 ViewModels.

**ADR-2 Use stable Compose focus APIs, not `tv-foundation` alpha.** `focusGroup`, `focusRestorer`, `focusProperties` meet the spec. Pivot-aligned scrolling is done with `LazyListState` offset logic inside `NsShelf`. If Agent 3's spike shows this is unreliable on a real remote, revisit `tv-material` stable (1.0.0 is stable; verify its Carousel/Immersive APIs before adopting).

**ADR-3 Native player.** Options: (a) delete Media3 code and deps; (b) keep behind a build flag; (c) keep as is. Recommendation: **(b)**, with deps in a `nativePlayback` source set excluded from default release, because a direct-stream "custom URL" pref and tests exist and the owner may re-enable it. Owner decision needed. Saves roughly 1-2 MB of release APK (**measure**).

**ADR-4 Keep SQLite helper, do not migrate to Room.** Six small tables, migrations tested. Room's value (compile-time SQL checks, Flow) does not offset a migration risk to user data. Reconsider if schema exceeds about 10 tables.

**ADR-5 OMDb remains the metadata source.** Handle quota by UX (exists) and by encouraging personal keys (Test Key button, onboarding step). No proxy backend.

**ADR-6 Optional TMDB artwork (N-9).** Not in the initial overhaul. Requires owner opt-in because it adds an API and a per-user key.

**ADR-7 Strings in resources, English only for now.** Enables later localization; no translation work scheduled.

**ADR-8 Design tokens in code, not XML.** Compose-only app; `DesignSystemTest` enforces contrast and type floor.

**ADR-9 Do not change WebView interaction.** Pointer emulation, filters and provider handling are fragile and verified by the owner; change only with `WebEmbedPolicyTest`, `EmbedHostLifecycleTest`, `PointerMotionTest` green and an on-device check.

## 8. Security posture changes
- Add `network_security_config.xml` (cleartext denied); remove `usesCleartextTraffic="true"` after verifying no provider needs HTTP.
- Confirm `backup_rules.xml` and `data_extraction_rules.xml` exclude `metadata` prefs (personal API keys).
- Catalog and filter lists: keep validation; add CODEOWNERS/PR-required rule for `catalog/` on the repo.
- Keep `setWebContentsDebuggingEnabled` DEBUG-only (already true).
