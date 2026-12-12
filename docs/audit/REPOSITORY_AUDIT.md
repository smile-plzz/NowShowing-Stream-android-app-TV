# Repository Audit — NowShowing TV 1.6.0-rc.5

Commit `595c133`. Paths are under `app/src/main/java/com/nowshowing/tv/` unless stated. Method: static source reading plus targeted grep. Nothing was built or run. See README "Coverage and confidence".

## 1. What the app is

Android TV only (leanback required, touchscreen optional, landscape locked). Kotlin 2.0.21, Compose BOM 2024.10.00, AGP 8.7.2, Navigation-Compose 2.8.3, Media3 1.4.1, Retrofit/OkHttp/Gson, Coil 2.7.0. minSdk 26, target/compile 35. About 14.4k lines of Kotlin (main plus tests). Single module, 8 `AndroidViewModel`s, hand-written `SQLiteOpenHelper` DB (`nowshowing_tv.db`, v3: watchlist, continue_watching, metadata_cache, search_history, recently_opened, watched_episodes).

Data flow: OMDb (metadata) plus a repo-hosted `catalog/catalog.json` (546 IMDb IDs in named sections, fetched from `main`, schema-validated, 128 KiB cap, redirects off) feed Home/Browse/Mood/Search. Playback is 11 third-party embed providers (`domain/source/SourceRegistry.kt`) rendered in a hardened WebView (`ui/player/WebEmbedScreen.kt`) with a content-block engine and pointer emulation. Media3 path exists but no native source is registered.

## 2. Strengths to preserve

| Area | Evidence |
|---|---|
| Honest product copy | `docs/KNOWN_LIMITATIONS.md`: "Recently opened" never claims watched progress; no fake resume. Keep this principle. |
| Bounded resources | Coil 16 MiB mem / 50 MiB disk (`NowShowingApp.kt`); 2 concurrent OMDb calls, 64 striped mutexes, 500x64 KiB metadata cap (`docs/ARCHITECTURE.md`). |
| Metadata resilience | Key failover, circuit breaker (`MetadataHealth`), stale fallback up to 30 days, no URL logging (`ApiClient.kt` logging level NONE). |
| WebView hardening | Mixed content never allowed, popups denied, permission requests denied, remote debugging gated on `BuildConfig.DEBUG` (`WebEmbedScreen.kt:142-159`), render-process-gone handled (`:218`), `web.destroy()` (`:454`). |
| Migrations | Additive `onUpgrade` (`NowShowingDatabase.kt:139`) with `DatabaseMigrationAndBackupTest`. |
| Remote catalog safety | `CloudCatalog.parse` validates version, section count, ID regex; failure keeps last good catalog. |
| Release hygiene | Python tests for version truth, packaging, integrity; CI builds both variants; signing falls back safely. |
| Tests | 39 JVM suites incl. focus/layout (`TvPolishTest`, `DailyUseRegressionTest`, `DesignSystemTest`). No `androidTest` directory. |

## 3. Findings

Severity: **C** critical-to-experience, **H** high, **M** medium, **L** low.

### 3.1 Design system (UI/UX)

| ID | Sev | Finding | Evidence |
|---|---|---|---|
| D1 | H | Migration half done. `NsNavBar`, `NsShelf`, `NsSegmentedControl` have 0 call sites outside `ui/common`; `TvTopBar` is used by 7 screens; `TvFocusableCard` (4 calls) and `NsPosterCard` (3 calls) both live. Two card implementations produce two focus looks. | grep of `ui/` |
| D2 | H | Type floor violated. `NsTypography` says ">= 16 sp". Literals below 16 sp: 10 sp x3, 11 sp x9, 12 sp x12, 13 sp x26, 14 sp x20, 15 sp x25 (95 uses). Card title 13 sp, year/rating 11 sp (`TvFocusableCard.kt`), top-bar tagline 10 sp, Home heading 14 sp (`HomeScreen.kt`). Unreadable at 3 m. | grep `fontSize = N.sp` |
| D3 | H | Muted text fails contrast. `NsTextTertiary` = 40% white on `#0B0B0D` is about 3.6:1 (needs 4.5:1). `TextMuted` aliases it and is used for year, hints, loading text. `PRODUCT_STATE.md` claims >= 4.5:1. Secondary (64%) is about 7.5:1, fine. | `Color.kt`, my calculation |
| D4 | M | Rating star shows accent blue, not gold. `AccentGold = NsAccent` alias; `NsRatingStar` token exists but unused by cards. Legacy aliases (`AccentCyan`, `AccentGold`, `BgDark`...) keep old names alive. | `Color.kt:36-45`, `TvFocusableCard.kt` |
| D5 | M | Poster 150x225 dp with 4 dp padding and 16 dp gaps. Only about 7 posters per row at 1080p, small for 10-foot UI. Hero banner is 340 dp tall and static. | `TvFocusableCard.kt`, `HomeScreen.kt` |
| D6 | M | Zero `stringResource` use in `ui/`. All copy is inline literals. Blocks localization and the planned copy deck. | grep |
| D7 | M | Hierarchy on Home: heading with utility buttons first, then "Recently opened", then hero, then Continue. Utility buttons (`Refresh`, `Manage history`) sit before content in focus order. | `HomeScreen.kt:~120-165` |
| D8 | L | Focus visuals mix 3 dp border + 1.06 scale + 12 dp shadow + title turning blue (`TvFocusableCard.kt`). Restrained enough, but unspecified per component. Tabs use a different treatment (underline + fill). |  |

### 3.2 Navigation and focus

| ID | Sev | Finding | Evidence |
|---|---|---|---|
| N1 | C | Top-level tab switches lose state. Tabs navigate with `popUpTo(Home)` + `launchSingleTop` but no `saveState`/`restoreState`. Each switch destroys the previous entry's ViewModel, scroll and focus; screen re-hydrates from cache. | `MainActivity.kt:~70-170` |
| N2 | H | `ReturnFocusScope` stores one string per entry. Default card key is `"$title:$posterUrl"`; duplicates (same title row twice, missing poster) collide. Pending flag is cleared after one successful `requestFocus`; if the target is off-screen in a lazy list, restore silently fails. | `ReturnFocus.kt`, `TvFocusableCard.kt:70` |
| N3 | H | No structural focus API. 13 `FocusRequester()` uses; 0 `focusProperties`, `focusGroup`, `focusRestorer`. Moving up from row 1 into the top bar relies on default geometric search. Landing spot on the bar after Up is the nearest item, not the active tab. | grep |
| N4 | H | Key handling exists only in `PlayerScreen` (15) and `WebEmbedScreen` (21). `MainActivity.onKeyDown` is a no-op stub (`:260`). No MENU/long-press/media-key behavior on Home, Browse, Details, Watchlist. `Settings` has no `ReturnFocusScope`. | grep `KEYCODE_`, `onKeyEvent` |
| N5 | M | `tv-foundation 1.0.0-alpha11` and `tv-material 1.0.0` are declared but nothing imports `androidx.tv`. App therefore has no pivot-offset row scrolling (focus can sit at the row edge), no `Carousel`, no TV `Surface` focus handling. Alpha artifact is a liability. | grep, `build.gradle.kts:97` |
| N6 | M | Player-exit logic re-navigates to Details when Details is not directly behind (`MainActivity.kt:~235`). Works, but Back semantic depends on route-argument comparison; fragile when entering Player from Home (Recently opened, Hero Play) and Back lands on Details, not Home. Decide intended behavior (see UX spec). |  |
| N7 | M | `FLAG_KEEP_SCREEN_ON` is set for the whole app on resume, including idle browsing. TVs will not sleep or run screensaver while on Home. | `MainActivity.kt:~245` |
| N8 | L | Custom `TvOnScreenKeyboard` in Search (`SearchScreen.kt:317`) plus a voice button. Keep, but it is 563 lines in one file. |  |

### 3.3 Performance and stability (hypotheses, no device data)

| ID | Sev | Finding | Evidence |
|---|---|---|---|
| P1 | H | Home loads shelves **serially**: each block ends in `.join()` (`HomeViewModel.kt:~75-105`). First paint of later shelves waits for every earlier one. Repository limiter allows 2 concurrent calls, so one-at-a-time wastes half the budget. Cached seeds make warm launches fast; cold launch on a fresh install is the worst case. |  |
| P2 | M | `HomeUiState` is one big data class updated per progressive title batch. Every batch recomposes anything reading the whole state. Needs per-shelf state or `derivedStateOf`/stable keys. **(verify with composition counts)** | `HomeViewModel.kt` |
| P3 | M | No Baseline Profile or Macrobenchmark. Compose cold start on low-end TV SoCs is dominated by class loading and JIT. | no `baselineprofile` module |
| P4 | M | Posters requested at 300x450 (OMDb source). On 4K panels a 150 dp card is already upscaled; large future cards will look soft. OMDb gives one poster size only. | `docs/PERF_BASELINE.md`, `TvFocusableCard.kt:121` |
| P5 | M | `Loading…` Text composed *under* every `AsyncImage` (`TvFocusableCard.kt:118`): text layout per card even after the image loads. Replace with a flat colored box. |  |
| P6 | M | `material-icons-extended` brings a very large icon set into debug builds (debug APK 21.7 MB vs release 10.0 MB). Only about 15 icons used. |  |
| P7 | L | Bottom gradient overlay (60 dp, 0.85 black) is drawn on every card even with no text on it. |  |
| P8 | L | `BrowsingRecorder`/App Health frame recorder exists (good) but there is no recorded baseline: `PERF_BASELINE.md` says "Pending Owner Device Session". |  |

### 3.4 Architecture and code quality

| ID | Sev | Finding | Evidence |
|---|---|---|---|
| A1 | H | God files: `PlayerScreen.kt` 1163 lines (also hosts shared `TvPlayerActionButton`, used 93 times across 10 screens), `DetailsScreen` 761, `SettingsScreen` 756, `WebEmbedScreen` 648, `HomeScreen` 637, `NowShowingDatabase` 603, `NsComponents` 563, `SearchScreen` 563. |  |
| A2 | H | A shared button lives in `ui/player/`. Every screen imports from the player package. Layering inverted. | `TvPlayerActionButton`, 88 call sites |
| A3 | M | No DI. Each ViewModel does `MediaRepository(application)` itself (`HomeViewModel.kt:32`); singletons via `getInstance`. VMs with extra constructor args (`DetailsViewModel(application, repository)`) are created by `viewModel()` with the default factory, so they must rely on default parameters. Tests reach seams only through constructor defaults. **(verify)** |  |
| A4 | M | `MainActivity` holds the whole `NavHost` inline (~220 lines, same `popUpTo` lambda pasted 6 times). |  |
| A5 | M | Dead or unreachable paths: Media3 deps (exoplayer, hls, dash, ui) with 0 native sources registered; "Continue Watching (native)" shelf can never fill; `type == "diagnostic"` branch in Player exit; `KEY_CUSTOM_STREAM_URL` pref in `SourceRegistry`; enum name `UNSUPPORTED_WEB_EMBED` means "web". |  |
| A6 | M | Unused/low-value deps: `tv-foundation`, `tv-material`, `okhttp logging-interceptor` (level NONE), `appcompat` **(verify)**. Gson+Retrofit are fine but old; not worth migrating alone. |  |
| A7 | L | Versions are about a year behind (Compose BOM 2024.10, AGP 8.7.2, Media3 1.4.1, Coil 2.7). Confirm current stable versions before bumping. |  |
| A8 | L | Raw `SQLiteOpenHelper` instead of Room. Acceptable at 6 small tables with tests. Do not migrate for its own sake (ADR-4). |  |
| A9 | L | `FilterListManager` fetches rule lists from raw GitHub paths at runtime; has size caps and rollback. Fine. |  |

### 3.5 Data, security, reliability

| ID | Sev | Finding | Evidence |
|---|---|---|---|
| R1 | C | One public demo OMDb key (`ApiClient.DEFAULT_OMDB_KEY = "f5dad388"`) ships to every install. Free OMDb keys have a daily cap, so the shared quota is the single point of failure for all users. The app has good quota UX (breaker, stale fallback) but a fresh install on a busy day shows nothing. | `ApiClient.kt:10` |
| R2 | H | Content depends on 11 third-party embed hosts that can change or vanish without notice. Source status is not remembered per title beyond `recently_opened.source_id`. Legal/availability exposure belongs to the owner; the app is sideload-only. | `SourceRegistry.kt` |
| R3 | M | `android:usesCleartextTraffic="true"` in manifest although audited URLs are HTTPS. Add a `network_security_config` that denies cleartext except where proven necessary. **(verify no provider needs it)** | `AndroidManifest.xml` |
| R4 | M | `allowBackup="true"`. Confirm `backup_rules.xml` excludes the `metadata` prefs (user OMDb keys). **(verify)** |  |
| R5 | M | Remote catalog and filter lists read from mutable `main` branch. Last commit `595c133`, message "Update print statement from 'Hello' to 'Goodbye'", rewrote 884 lines of `catalog/catalog.json`. Message is wrong and shows catalog edits have no review gate. Validation limits blast radius but not content quality. |  |
| R6 | M | Repo name drift: code and in-app update URL use `NowShowing-Stream-Android-TV`; this brief uses `...android-app-TV`. Pick one canonical name. |  |
| R7 | L | Process death: VMs hold state in memory; only `ReturnFocusScope` and some `rememberSaveable` survive. Acceptable; verify Details after process death restores from args. |  |

### 3.6 Documentation

`docs/` is 2,697 lines across 30+ files with heavy overlap (`CLAUDE_HANDOFF`, `PRODUCT-EXCELLENCE-AGENT-HANDOFF`, `FINAL-PRODUCT-REFINEMENT-HANDOFF`, `NOWSHOWING-POST-RELEASE-OPTIMIZATION-HANDOFF`, `REFINEMENT_IMPLEMENTATION_STATUS`, `PRODUCT_READINESS`, `PRODUCT_STATE`...). `ARCHITECTURE.md` says "schema version 2" and omits `watched_episodes`; `KNOWN_LIMITATIONS.md` says "no history backup/restore" while a backup test exists **(verify what shipped)**; `REMOTE_NAVIGATION.md` is headed 1.5.1. Consolidate: one living architecture doc, one limitations doc, archive the rest under `docs/archive/`.

## 4. Feature audit: keep, refine, redesign

| Feature | Verdict | Reason |
|---|---|---|
| Home shelves (featured, genre, popular) | Refine | Works; serial load, weak hierarchy, small cards. |
| Hero banner | Redesign | Static, 340 dp, no focus-driven preview; Play/More Info OK. |
| Recently opened + Manage history | Refine | Honest model is right. Move management off the primary focus path (long-press / secondary row). |
| Continue Watching (native) | Remove from UI until a native source exists | Cannot populate. Keep table. Document removal. |
| Browse Movies/Series | Refine | Needs state saving, filter chips >= 18 sp, sort. |
| Moods (35) | Keep, refine | Deterministic local scoring is a good fit. Fix sparse-state copy and year picker (already planned). |
| Search (custom keyboard, voice, history) | Keep, refine | Add type/year filter chips, better no-result recovery. |
| Details (seasons, episodes, watched marks, sources) | Refine | 761-line screen; split; keep Play-first focus. |
| Watchlist | Keep | Add sort and undo (verify what exists). |
| Source picker / retry / remote help in Player | Keep | Core to daily use; extract shared components. |
| Pointer emulation in WebView | Keep | Required for provider pages; do not touch behavior. |
| Settings (6 or 4 tabs) | Refine | Consolidate to 4 groups; add Test Key. |
| App Health recorder, diagnostics | Keep | Unusual and valuable; becomes the perf gate. |
| Update checker, filter updates | Keep | |
| Native Media3 player code | Decide (ADR-3) | Dead weight today. |

## 5. Technical debt register (prioritized)

| # | Item | Size | Phase |
|---|---|---|---|
| 1 | Finish Ns* migration; delete legacy `Tv*` and color aliases | M | 1-3 |
| 2 | String resources + copy deck | M | 1 |
| 3 | Extract NavHost into `AppNavGraph`, add `saveState` tab navigation | M | 2 |
| 4 | Focus architecture (groups, restorer, stable keys) | M | 2 |
| 5 | Move shared buttons out of `ui/player`; split god files | M | 1, 3 |
| 6 | Parallelize Home loading, per-shelf state | S | 4 |
| 7 | Remove unused deps; decide Media3; icon subset | S | 1 |
| 8 | `network_security_config`, backup rules check | S | 1 |
| 9 | Baseline Profile + Macrobenchmark + recorded device baseline | M | 0, 5 |
| 10 | Docs consolidation and drift fix | S | 6 |
| 11 | Dependency bumps (BOM, AGP, Media3, Coil) behind green CI | M | 1 |
| 12 | Catalog change review gate (PR required) | S | 0 |
