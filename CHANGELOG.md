# 1.6.0 (16007): Discover, your own media servers and smoother navigation

The same app as 1.6.0-rc.7, published as the stable version. The [release notes](docs/releases/v1.6.0.md) cover everything new since rc.5 and how to update.

# 1.6.0-rc.7 (16006): smoother navigation, one look, smaller app

- **Navigation.** The rail opens and closes as one smooth movement, and its highlight glides between sections. Sections, title pages and the player each have their own short transition, and side panels slide in and out. Choosing a section always opens that section, even from a title page.
- **Focus.** Coming back from a title lands on the poster or episode you left, and a series page opens at the top.
- **One look.** Buttons, filters, headings, posters and loading states are now the same on every screen. Discover keeps its layout and categories.
- **Smaller download.** The release APK is about 3 MB instead of about 10 MB.
- **Fewer OMDb requests.** Title details are kept for seven days instead of one.

Fixed:

- Updates to the online catalogue take effect again. The app had been rejecting them because one section holds more than 100 titles.
- "Mark earlier episodes watched" uses the real length of each season. It used to assume 24 episodes.
- Buttons that turn busy, such as Refresh and Check for updates, keep focus. The navigation rail used to open by itself.
- When the shared OMDb key has no requests left for the day, the app says so. It used to call the key invalid.
- Importing a library starts on **Paste**, not behind the keyboard, and says what went wrong if it fails.
- The update check recognises rc.10 as newer than rc.9, and offers pre-releases only to people already on one.

The web sources, Discover's index, the library backup format and the database are unchanged.

**Before updating:** this is the first release with a permanent signing key. Move your library first with the [steps in the release notes](docs/releases/v1.6.0-rc.7.md#installing-over-an-earlier-version).

# 1.6.0-rc.6 (16005): navigation rail, Discover and your own media servers

- **Navigation rail.** Every section is on the left edge of every screen. Press Left to open it and Right to return to where you were.
- **Discover.** Browse about 6,600 films and series by collection, genre, language, country and year. Filtering uses no OMDb requests.
- **Hold OK on a poster** to open its details, change the watchlist, mark it watched or remove it from your history. In Watchlist, holding OK no longer removes the title immediately.
- **Media servers.** Add your own Jellyfin servers in Settings, under Playback. Titles they have show a "Play from" button, with resume, audio and subtitle choice, next episode, and automatic switching to another server when one stops working.
- **Public domain films.** A small number of films from 1930 or earlier play from the Internet Archive in the same player, without a server.
- **Home** opens on the featured title. Refresh and Manage history are now at the end of the page.
- **Library backup** includes resume positions. Importing keeps watched labels and never replaces newer history on the TV.

- **Backups from the rc.5 release APK** can be imported again. That build wrote them in a form no other build could read.

The existing web sources and the Play button are unchanged. The database schema is still version 3.

**Before updating from rc.5:** earlier releases were signed with one-time keys, so Android will not install this version over them, and uninstalling deletes local data. Move your library first with the [steps in the handoff](https://github.com/smile-plzz/NowShowing-Stream-Android-TV/blob/main/docs/NOWSHOWING_REFACTOR_HANDOFF.md#releasing).

# 1.6.0-rc.5 (16004) — Product Excellence, Apple-like TV Restraint Design System, Database Schema v3, Watched Episode Tracking, and Library Backup/Restore

- **Apple-like TV Restraint Design System**: Replaced high-contrast white inversion and neon borders with a sophisticated cinematic design token system (`NsBackground`, `NsSurface1`, `NsSurface2`, `NsAccent`, `NsTextPrimary`, `NsTextSecondary`, `NsTypography`, `NsShape`). Cards now feature 1.04x focus scaling, 2dp accent borders, and subtle glow.
- **Unified Component Suite (`NsComponents.kt`)**: Implemented standardized TV components across all screens: `NsPosterCard`, `NsShelf`, `NsNavBar`, `NsButton`, `NsSegmentedControl`, `NsStateMessage`, and `NsToast`.
- **Database Schema v3 & Migration**: Safely upgraded `NowShowingDatabase` to version 3 with additive `watched_episodes` table, non-destructive migration preserving all existing watchlist, history, and cache data.
- **Per-Episode Watched Marks**: Added manual per-episode watched toggles in `DetailsScreen` and one-press "Mark up to E$N Watched" action for ordered series advancement.
- **Local JSON Library Backup & Restore**: Added export and import for user library data (watchlist, recently opened titles, and watched episodes) with strict schema validation, duplicate protection, and merge semantics. Excludes API keys, secrets, and provider URLs.
- **Settings Reorganization (4 Groups)**: Reorganized fragmented settings into four clean groups:
  1. *Playback*: Autoplay next episode, remote pointer sensitivity / speed cycler ("Precision", "Slow", "Normal", "Fast").
  2. *Library & Data*: JSON library export, JSON library import, cache clearing, and local application reset (with Watchlist preservation prompt).
  3. *Privacy & Metadata*: EasyList / EasyPrivacy toggle controls, personal OMDb key management with live test key verification, and demo key fallback.
  4. *About & Support*: Live memory diagnostics, health photo report, remote control guide, GitHub release update checking, and source repository links.
- **Web-Session Continuation Honesty**: Clarified shelf and action copy across `HomeScreen` ("Recently opened", "Continue Watching · Direct streams", "Reopen Episode") without false resume-at-timestamp claims.
- **Watchlist Polish & Undo Toast**: Implemented one-press item removal with an interactive 4-second undo toast (`NsToast`), animated grid transitions, and type filtering.
- **Search Polish**: Added 300ms query debouncing, clear distinction between empty search results ("No results found for '$query'") and metadata service errors, and refined D-pad on-screen keyboard focus physics.
- **Player Overlay & Translucent Ring Cursor**: Softened remote pointer into a thin translucent circular ring with micro-accent center dot, keeping provider player controls 95% visible. Player overlay auto-hides after 4s without covering bottom controls.
- **Full Documentation Truth Sync**: Created `docs/PRODUCT_STATE.md` and `docs/PERF_BASELINE.md`, and synchronized `README.md`, `context.md`, `ARCHITECTURE.md`, `KNOWN_LIMITATIONS.md`, and `WEB_PLAYBACK.md` with release candidate specifications.
- **Testing & Build Verification**: 171 unit tests passing (0 failures), 12 python script tests passing, with clean R8-shrunk `app-release.apk` (10.55 MB) and `app-debug.apk` (22.75 MB).

# 1.6.0-rc.5-pre (16004) — TV player remote keys, voice search, update checker, privacy shield refinement, and final stabilization

- **Physical Remote Media Keys**: Intercept hardware media keys (`PLAY_PAUSE`, `PLAY`, `PAUSE`, `FAST_FORWARD`, `REWIND`) in web embed playback, executing guarded JS actions with ±10s seeking and safe no-ops when video elements are unmounted or inside cross-origin iframes.
- **1-Click Next Source**: Instant provider cycler in `SourceRegistry` preserving IMDb ID, season, and episode, accessible from the web player controls drawer and via `KEYCODE_MEDIA_NEXT` on physical remotes, with top-center TV HUD notification.
- **Voice Search**: Added a focusable TV microphone button in `SearchScreen` launching Android system speech recognition (`ACTION_RECOGNIZE_SPEECH`) with graceful fallback if speech engines are unavailable.
- **GitHub Releases Update Checker**: Integrated `UpdateChecker` in `SettingsScreen` (About) comparing `BuildConfig.VERSION_NAME` against the latest GitHub release tag with semver evaluation and release note modal dialog.
- **Privacy Shield & Adblock Hardening**: Injected idempotent MutationObserver DOM sweeper for deceptive QR bot-verification overlays, hard-blocked verified hostile redirect networks, pruned speculative domains, moved generic web push services to user-configurable filters, and dropped broad keyword patterns.
- **Catalog JSON Validation & Syntax Repair**: Repaired 50 unquoted IMDb IDs in `catalog/catalog.json` so all 41 curated catalog sections parse strictly with zero JSON syntax errors according to `CloudCatalog` spec.
- **Compiler & R8 Optimization**: Migrated `SearchScreen` backspace icon to `Icons.AutoMirrored.Filled.Backspace`, added `@OptIn(coil.annotation.ExperimentalCoilApi::class)` on disk cache interactions, and preserved `GitHubRelease` deserialization DTO in `proguard-rules.pro` for shrunk release builds.
- **Comprehensive Unit Testing**: 158 unit tests passing across 39 suites (100% green), including 17 new regression tests for media keys, source advance, update checking, and network filtering.
- **10-Foot Focus Physics & Tactile Vibe**: Upgraded card focus scale from subtle 1.035x to confident 1.06x with 14dp ambient glow halo, 12dp rounded corners, and padded content rows preventing edge clipping. Added fluid focus scale animations across action buttons, navigation tabs, mood pills, episode cards, and on-screen keyboard keys for tactile remote responsiveness.
- **Cinematic Top Bar & Shelves**: Refined navigation header with vertical ambient gradient scrim, branded champagne glow dot, pill-shaped tabs with focus elevation, and warm accent category indicators across browsing shelves.
- **Rich Actionable Empty States & Artwork Fallback**: Redesigned empty states in Watchlist and Search into inviting discovery gateways with 1-click focusable buttons and cinema iconography. Replaced missing poster text with a stylized movie slate emblem and clean placeholder bounds.
- **Cast, Director & Settings Polish**: Added prominent director and starring cast tags to Title Details, upgraded Settings toggle items into tactile illuminated pill switches, and added border elevation to information cards.
- **Search State Flow Concurrency & Test Isolation**: Hardened `SearchViewModel` with atomic `_uiState.update` CAS operations and sequential history updates to eliminate TOCTOU state clobbering, restored `Dispatchers.Unconfined` teardown hygiene across test suites, and widened CI test timeouts.

## 1.6.0-rc.4 (16003) — Daily-use reliability

- Retry a failed search page without discarding earlier pages; show loading immediately and clear obsolete filter/error state.
- Show season loading and an explicit Retry episodes action; normalize episode lists and retain only valid remembered selections.
- Clear prior player/episode state on title changes and cancel old episode requests.
- Prevent overlapping watchlist toggles and refresh stale watchlist snapshots after removal.
- Use IMDb IDs for search/watchlist return focus.
- Add seven regression tests for request state, pagination recovery, season recovery and player title changes. Candidate TV acceptance is still required.

Editable title input with Android keyboard/IME Search support alongside the D-pad keyboard; scrollable search controls; result counts and visible recovery; local watchlist type filters and recent/title/release-year sorting. Debug builds install separately as NowShowing Preview, with their own storage. Includes all rc.1 performance/diagnostics changes. CI checks both package identities, signatures and release-bundle integrity. See docs/releases/v1.6.0-rc.2.md. Stable signing continuity and real-TV acceptance remain pending.

# 1.6.0-rc.1 (candidate)

Progressive cached-first collections, refresh/sort corrections, local photo diagnostics and opt-in window-frame recording, demo media removal, expanded About, OMDb year search and loaded collection filters. See docs/releases/v1.6.0-rc.1.md. Real-TV acceptance remains pending.

# 1.5.1 — local metadata credential recovery

Ordered, masked configuration for up to five local OMDb keys; automatic invalid/inactive credential fallback; bounded attempts and session rejection tracking; retained legacy settings and stale-cache recovery. Quota, network, service and no-results responses do not cycle credentials. Additional personal credentials remain outside public source and APKs. Adds parser, selection and repository regressions.

# 1.5.0 — final UI and distribution polish

Scrollable TV navigation; five clear Settings sections; readable diagnostic dialog; explicit personal/demo-key actions; disabled busy controls; Browse/Mood recovery; cancellation of superseded Mood requests; disappearing first-use hints; static AsyncImage artwork states. Adds Compose UI regressions and publication bundle integrity checks. The gated workflow ships versioned APKs with checksums and public certificate/build details. Development signing is explicitly distributed as a prerelease. Web autoplay/progress and physical-TV validation remain limited as documented.

# 1.5.0-rc.2 — daily-use candidate

Metadata recovery/caching, watched-label preservation, safe filter replacement, direct player entry, default Play focus, cached related titles, bounded image/network work, manual episode controls and persisted autoplay preference, About and redacted Diagnostics. Web completion remains unsupported. Tests and release build evidence belong to the final CI run; TV checks remain pending. See docs/releases/v1.5.0-rc.2.md.

# 1.5.0-rc.1 — 2026-10-18

- Refined TV player menu, first-use help, precise/accelerated pointer movement, fullscreen pointer forwarding, and predictable Back navigation.
- Added current episode metadata and manual episode selection; kept provider-managed video controls.
- Moved native diagnostic streams to Settings and added visible app/build versions.
- Included local Recently opened, shared metadata caching, progressive shelves, and navigation-state restoration from the preceding polish pass.
- Added versioned GitHub release packaging, APK signature verification, checksums, build metadata, optional permanent signing, and honest prerelease status.
- Rewrote installation/update instructions and added known limitations, troubleshooting, and release-signing guidance.

---

# Changelog

All notable changes to the NowShowing project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.5.0] - 2026-10-18

### Added
- **Web Provider Fallback & TV Pointer Controls (PR #1)**:
  - Added `WebEmbedScreen.kt` and `WebEmbedPolicy.kt` enabling TV pointer and D-pad controls for web provider streams.
  - Implemented return focus persistence (`ReturnFocus.kt`) restoring remote focus to provider controls upon exit.
  - Added `WebEmbedPolicyTest.kt` verifying embedding policy and fallback constraints.
  - Added documentation: `docs/WEB_PLAYBACK.md`.
- **Viewing History & TV Browsing Polish (PR #2)**:
  - Added local SQLite viewing history tracking (`RecentItem.kt`, `HistoryManager.kt`).
  - Added offline metadata recovery and warm upgrade cache preservation (`MetadataCache.kt`).
  - Added unit tests: `RecentItemTest.kt` and `MetadataCacheTest.kt`.
  - Added documentation: `docs/POLISH_AND_HISTORY.md`.

## [1.4.0] - 2026-10-17

### Added
- **Subtitles & Multi-Audio Track Selection**:
  - Remote-navigable "Audio & Subs" drawer modal in `PlayerScreen.kt` using ExoPlayer's `TrackSelectionParameters`.
  - D-pad toggles for embedded WebVTT subtitles and multi-language audio track preferences (Auto, English, Original).
- **Network Error Recovery & Fallback**:
  - `onPlayerError` listener in `PlayerScreen.kt` catching network timeout, bad HTTP status, and connection failure exceptions.
  - Cinematic TV Retry Dialog with instant retry, next-source fallback, and exit options.
- **Series Progression & Finale**:
  - Season boundary rollover support in `PlaybackCoordinator.kt` (`getNextEpisode` with `maxEpisodesInSeason`, e.g. S1E10 -> S2E1).
  - TV series/movie completion card overlay upon playback finish.
  - Dedicated unit tests for season rollover and fallback source resolution.
- **Design Polish & Cinematic Refinements**:
  - `TvFocusableCard.kt`: Smooth `FastOutSlowInEasing` focus scale animation (150ms), soft elevation drop shadow with `FocusGlow`, and animated `ShimmerBox` loading skeleton.
  - `HomeScreen.kt`: Multi-stop vertical bottom gradient scrim (`#0D0E12` fade) for 100% typography contrast, `ShimmerHomeScreen` skeleton carousel placeholders, and crossfade backdrops.
  - `DetailsScreen.kt`: Left-edge and bottom gradient scrims ensuring pristine title legibility against high-key artwork, plus crossfade backdrops.
  - `PlayerScreen.kt`: Custom timeline scrubber with buffered percentage segment and played duration, frosted glass seek pill (`⏪ -10s`, `⏩ +10s`), and live countdown timer on 30s auto-next prompt.
  - `SettingsScreen.kt`: 1.2x scaled TV toggle switches for 10-foot visibility.

### Optimized
- **Low-End Hardware Memory & APK Size (Chromecast HD & Xiaomi Mi Box)**:
  - Memory-bounded Coil downsampling on all images: `size(300, 450)` for poster cards and `size(1280, 720)` for hero backdrops.
  - Activated R8 code shrinking and resource optimization (`isMinifyEnabled = true`, `isShrinkResources = true`).
  - Hardened ProGuard rules preserving Room SQLite, Media3 ExoPlayer renderers, Retrofit, OkHttp, and Gson.
  - Release APK size reduced by 34% (from 15.8 MB down to **9.95 MB**).
- **Hardware Remote & Standby Lifecycle**:
  - Audio focus configured via `AudioAttributes(USAGE_MEDIA, CONTENT_TYPE_MOVIE)` and `handleAudioFocus = true`.
  - Handled `KEYCODE_MEDIA_STOP`, `PLAY`, `PAUSE`, `FAST_FORWARD`, `REWIND`.
  - TV standby / HDMI-CEC sleep audit: `onPause`/`onResume` manages `FLAG_KEEP_SCREEN_ON` to allow hardware sleep while releasing wakelocks and persisting playback positions.

## [1.3.0] - 2026-10-17

### Added
- **Signed Release Packaging (`app/build.gradle.kts`)**:
  - Configured `signingConfigs.release` with automated keystore fallback, ensuring `assembleRelease` produces a hardware-installable APK ready for sideloading onto physical Android TV and Google TV devices.
  - ProGuard / R8 code shrinking and resource optimization reducing release APK size to 15.1 MB (30% reduction from debug build).
- **Unit Test Suite Expansion**:
  - `PlaybackCoordinatorTest.kt`: Unit tests for fallback resolution, TV series episode calculations (`getNextEpisode`, `getPreviousEpisode`), seek boundary clamping, and 30s auto-next prompt eligibility.
  - `DataModelsTest.kt`: Unit tests verifying `ContinueItem` progressFraction calculation, `WatchlistItem`, and `GenreRowSeed` data model integrity.
  - Total automated test suite expanded to 33 unit tests across 7 suites with 100% pass rate.
- **TV UI Compatibility Indicators**:
  - `DetailsScreen.kt`: Added `SourceChip` compatibility badges displaying cyan `[NATIVE]` for direct HLS/MP4 feeds and coral `[EMBED]` for legacy web embeds.
  - `TvTopBar.kt`: Updated top bar navigation tab from "Shields" to "Settings" for intuitive 10-foot remote access.

### Changed
- **Privacy Subsystem Reconciliation (`com.nowshowing.tv.privacy`)**:
  - Eliminated obsolete WebView player interception classes (`ProtectedWebViewClient.kt` and `PopupProtection.kt`) in accordance with the mandatory native playback architecture.
  - Refactored `ContentBlockEngine.kt`, `ProtectionPreferences.kt`, and `BlockingStatistics.kt` to protect metadata API queries and source resolution network requests.
  - Connected `SourceValidation.kt` to live blocking metrics: recording isolated redirects, blocked tracker domains, and rejected unsafe URI schemes.
  - Modernized `SettingsScreen.kt` and `SettingsViewModel.kt` to display real-time network safety statistics and provide D-pad controls for ad blocking, tracker protection, and strict redirect validation.

### Repository Restructuring
- Promoted Android TV project from `android-tv/` to root directory (`app/`, `gradle/`, `build.gradle.kts`, `settings.gradle.kts`, `gradlew`).
- Removed legacy web application assets (`css/`, `js/`, `public/`, `index.html`) to maintain a 100% pure native Android TV codebase.
- Reconfigured `.gitignore` to standard Android specification.

### Documentation & Release Preparation
- Created `docs/CLAUDE_HANDOFF.md`: Comprehensive handoff guide detailing architecture, 3 targeted workstreams (Design Polish, Functionality & Lifecycle Audit, Performance & R8 Stabilization), test baselines, and hardware testing procedures.
- Hardened `app/proguard-rules.pro` with explicit keep rules for Room SQLite and Media3 ExoPlayer internal classes.
- Updated `docs/PRIVACY_AND_BLOCKING.md` and `docs/REMOTE_NAVIGATION.md` to reflect native ExoPlayer HUD, D-pad seek feedback, series sequencing, and network-level security.
- Updated `README.md` with complete Android TV instructions, build procedures, and handoff guide link.

## [1.2.0] - 2026-10-17

### Added
- **Mandatory Native Playback Engine (`com.nowshowing.tv.playback`)**:
  - Exclusive video playback powered by AndroidX Media3 / ExoPlayer with complete removal of embedded WebViews, iframe players, and browser pop-ups.
  - Native hardware-accelerated playback for HLS (`.m3u8`), MPEG-DASH (`.mpd`), and progressive MP4 streams.
  - Dedicated Media Source Resolution Layer (`MediaSourceResolver.kt` & `PlayableSource.kt`) evaluating configured providers prior to playback.
  - Incompatible Web Embed Rejection: All 11 legacy embed sources are recognized and safely rejected with an informative TV error card (*"Native playback is unavailable for this source. Try another source."*).
  - Protocol & Redirect Isolation (`SourceValidation.kt`): Enforces HTTPS (with local network RFC-1918 exemptions), blocks unauthorized URI schemes (`intent:`, `market:`, `javascript:`, `file:`), caps redirect chains at 5 hops, and filters redirect destinations against ad/tracker rules.
  - Playback Coordination (`PlaybackCoordinator.kt`): Handles source fallbacks, TV series previous/next episode sequencing, and 30-second next-episode prompt eligibility.
  - 10-Foot Remote-Controlled TV HUD (`PlayerScreen.kt`):
    - D-pad Left/Right seek (-10s / +10s) with animated visual feedback pills (`⏪ -10s`, `⏩ +10s`).
    - D-pad Center / OK / Media Play-Pause toggle.
    - Up/Down HUD overlay with auto-hide timer.
    - Scrubber timeline, elapsed/total duration, and series navigation.
    - TV Source Selection dialog displaying all 15 sources with `[NATIVE PLAYABLE]` or `[UNSUPPORTED WEB EMBED]` badges.
    - Automatic next-episode prompt in the lower right during the final 30 seconds of an episode.
- **Unit Test Suite Expansion**:
  - `SourceValidationTest.kt`: Testing protocol enforcement, local IP exemptions, media format detection, and redirect loop capping.
  - `MediaSourceResolverTest.kt`: Testing rejection of unsupported web embeds, resolution of HLS/MP4 streams, and episode sequencing.
  - `SourceRegistryTest.kt`: Updated with native source classification.
- **Documentation Suite Updates**:
  - Updated `docs/PLAYBACK_COMPATIBILITY.md` with complete 4-tier audit table (Native-playable vs Unsupported web-only embed).
  - Updated `docs/ANDROID_TV_PRD.md`, `docs/ARCHITECTURE.md`, `docs/QA_TEST_PLAN.md`, and `docs/RELEASE_CHECKLIST.md`.

## [1.1.0] - 2026-10-17

### Added
- **Native Brave-Inspired Privacy & Content Blocking (`android-tv/app/src/main/java/com/nowshowing/tv/privacy/`)**:
  - Native network request interception via `WebViewClient.shouldInterceptRequest` returning empty 200 OK responses for blocked requests.
  - High-performance Pure-Kotlin Adblock Plus (ABP) rule matcher (`ContentBlockEngine.kt`) supporting domain anchors (`||domain^`), path wildcards (`/ads/*`), and a 1000-entry LRU decision cache.
  - Automatic media bypass guaranteeing `.m3u8`, `.ts`, `.mpd`, `.m4s`, and `.mp4` video segments are never disrupted.
  - Unsolicited pop-up, background tab, and alert dialog suppression via `PopupProtection.kt` (`WebChromeClient`).
  - Bundled offline filter rules (`assets/filters/filters_adblock.txt`, `filters_tracking.txt`) with background HTTPS update capabilities.
  - Per-source shield exemption overrides with persistence in SharedPreferences.
  - Thread-safe local atomic telemetry counters (`BlockingStatistics.kt`) tracking blocked ads, trackers, and suppressed pop-ups without any remote data transmission.
- **TV Player HUD Shields Integration (`PlayerScreen.kt`)**:
  - Live HUD shield badge showing active protection state and blocked item counter (`🛡️ Shields: ON (N blocked)`).
  - Remote-friendly one-click toggle to disable shields for the active streaming source if playback fails.
  - Recovery prompt integration allowing users to disable shields or switch sources upon detecting a blank player.
- **Privacy & Content Blocking TV Settings Screen (`SettingsScreen.kt`)**:
  - Dedicated TV-first settings screen accessible via top navigation.
  - D-pad toggles for Ad Blocking, Tracker Blocking, Pop-up Blocking, and Third-Party Cookie restrictions.
  - Real-time blocking counters and one-click statistics reset.
  - Manual "Update Filter Rules" trigger for refreshing blocklists from remote repositories.
- **Privacy Documentation**:
  - Added `docs/PRIVACY_AND_BLOCKING.md` detailing architecture, network interception, rule syntax, and threat model.
  - Updated `docs/ARCHITECTURE.md`, `docs/PLAYBACK_COMPATIBILITY.md`, `docs/QA_TEST_PLAN.md`, and `docs/RELEASE_CHECKLIST.md`.

## [1.0.0] - 2026-10-17

### Added
- **Native Android TV Application (`android-tv/`)**:
  - Independent, sideloadable Android TV APK with `LEANBACK_LAUNCHER` and TV banner (`@drawable/banner`).
  - 10-foot remote-controlled UI designed with Jetpack Compose for TV & TV Material.
  - Alphanumeric D-pad on-screen keyboard with filter chips and search history.
  - Full port of the precision 29-mood recommendation engine (`MoodRecommendationEngine.kt`) with candidate deduplication, cached genre verification, and composite score ranking.
  - Multi-tier playback engine (`PlayerScreen.kt`): Native AndroidX Media3 (ExoPlayer) for direct media streams, TV-optimized hardware-accelerated WebView for third-party embed providers, and external player intent handoff (VLC / Just Player).
  - 10-second blank player detection and one-click source rotation.
  - Persistent storage in SQLite (`NowShowingDatabase.kt`) for Watchlist, Continue Watching with true playback progress, and OMDb request caching.
  - Complete test suite: `SourceRegistryTest.kt` and `MoodRecommendationEngineTest.kt` (100% pass).
- **Documentation Suite (`docs/`)**:
  - `ANDROID_TV_PRD.md` — Product requirements, TV ergonomics, and acceptance criteria.
  - `ARCHITECTURE.md` — Clean architecture, domain boundaries, and data flow.
  - `REMOTE_NAVIGATION.md` — D-pad navigation matrix, focus indicators, and state restoration.
  - `PLAYBACK_COMPATIBILITY.md` — Provider-by-provider compatibility matrix and playback tiers.
  - `QA_TEST_PLAN.md` — Comprehensive test execution matrix.
  - `INSTALLATION.md` — Sideloading via ADB (USB/Wi-Fi), flash drive, and launcher integration.
  - `RELEASE_CHECKLIST.md` — Pre-distribution readiness checklist.
- Project workflow tracking: `context.md`, `dev-log.md`, `CHANGELOG.md`.

## 1.6.0-rc.3 (unreleased source)

Mood phrases and six specific choices; local exact-year picker; bounded IMDb-ID seed/cached recommendation candidates; conservative theme-aware More Like This; creator social links. Android verification and TV acceptance pending. Dynamic collection sourcing remains unresolved.

