# Product Requirements — NowShowing TV Overhaul

## 1. Product direction

Keep the identity: a calm, honest, sideload TV app that helps you pick something to watch tonight ("Your evening, sorted"). Metadata from OMDb plus curated catalog, playback through external providers. No accounts, no cloud sync, no new backend.

Principles:
1. **Honest state.** Never imply progress, availability or completion the app cannot verify (web providers expose none).
2. **Fewer steps to play.** From launch to a playing video in 3 remote presses for a returning title.
3. **Remote first.** Every action reachable by D-pad; secondary actions by long-press or MENU.
4. **Cached first.** Show something useful within a second on a warm start; never a blank screen.
5. **Performance is a feature.** No effect that costs frames on a low-end TV SoC.

## 2. Requirements for existing features

| ID | Feature | Requirement | Priority |
|---|---|---|---|
| F-HOME-1 | Home | Initial focus on the hero Play button (or first Recently Opened card if present). Utility actions (Refresh, Manage history) move off the primary path. | Must |
| F-HOME-2 | Home | Shelf order: Hero, Recently Opened (honest label), Featured, genre rows, popular. Shelves load in parallel (limiter-bounded), each with its own skeleton and error state. | Must |
| F-HOME-3 | Home | Hero shows backdrop/poster, 2-line plot, Play and More Info. No auto-rotation in v1 (see N-3). | Must |
| F-HOME-4 | Home | Hide the native Continue Watching shelf while no native source exists. | Must |
| F-BROWSE-1 | Browse | Tab switch preserves scroll and focus (state saving). | Must |
| F-BROWSE-2 | Browse | Genre/year/sort as chips >= 18 sp; clear "Showing N of M loaded" copy. | Should |
| F-DET-1 | Details | Initial focus Play. Series: Play resumes the last opened episode or next unwatched one. | Must |
| F-DET-2 | Details | Per-episode Watched toggle via select-then-long-press or MENU, using `watched_episodes`. "Mark previous as watched" action. | Should |
| F-DET-3 | Details | Source chips show last-used provider; one-press retry on another source. | Should |
| F-SEARCH-1 | Search | Type (movie/series) and year filters; recent queries; no-result screen suggests Moods and Browse. | Should |
| F-LIB-1 | Watchlist | Sort (added, title, year); undo toast after remove (NsToast exists). | Should |
| F-LIB-2 | Library | Local JSON export/import of watchlist, recent, watched episodes (never keys). Confirm what already ships first. | Should |
| F-SET-1 | Settings | Four groups: Playback, Library and Data, Privacy and Metadata, About and Support. Add "Test key" for personal OMDb keys. | Must |
| F-A11Y-1 | All | Min text 16 sp, contrast >= 4.5:1, no information by color alone, content descriptions on cards and icon buttons. | Must |
| F-I18N-1 | All | All user-facing text in `strings.xml`. | Must |

## 3. Honest-copy rules (carry forward)

- "Recently opened" means a page was opened. Never "Watched X%" for web sources.
- "Watched" is a manual label.
- A loading provider page is not a playing video; say "Opened in player", not "Playing".
- Metadata failure copy names the cause class (quota, offline, service) and one recovery action.

## 4. New feature proposals

Each: problem, remote interaction, technical needs, dependencies, cost, complexity, release.

### N-1. Parallel, resilient Home loading (initial)
- **Problem:** serial `.join()` delays later shelves; cold launch feels slow.
- **Remote:** none (invisible). Focus lands on the first interactive item as soon as it exists.
- **Tech:** launch shelf jobs concurrently in `HomeViewModel`; split `HomeUiState` into per-shelf `StateFlow`s.
- **Deps:** existing 2-slot limiter in `MediaRepository`.
- **Perf/storage:** same network budget; fewer recompositions. No storage.
- **Complexity:** S. **Release:** initial.

### N-2. Section visibility settings (initial), reorder (later)
- **Problem:** users who never use Moods or Popular TV still scroll past them.
- **Remote:** Settings > Playback/Home > list of shelves with On/Off toggles. Later: Move up/down buttons (no drag).
- **Tech:** SharedPreferences set of hidden shelf IDs read by `HomeViewModel`. Reorder = ordered ID list.
- **Deps:** none. **Perf:** fewer shelves means less loading. **Storage:** < 1 KB.
- **Complexity:** S (hide), M (reorder). **Release:** hide initial, reorder later.

### N-3. Focus-driven hero preview (later)
- **Problem:** hero is static and disconnected from what you browse.
- **Remote:** moving focus over a card swaps hero backdrop and text after a 400 ms dwell.
- **Tech:** hoisted `focusedTitle` state, debounced; backdrop crossfade.
- **Deps:** better artwork than OMDb 300 px poster (see N-9).
- **Perf:** risk on low-end TVs; ship only if App Health shows p95 frame time within budget.
- **Complexity:** M. **Release:** later, gated on measurements.

### N-4. Smarter "Pick up where you left off" (initial)
- **Problem:** Recently Opened lists titles, not what to open next for a series.
- **Remote:** card badge "S2 E5 next"; Select goes to Details with Play focused on that episode.
- **Tech:** combine `recently_opened` (last S/E) with `watched_episodes` and season lengths from cached metadata; pure function, unit-tested (extends `EpisodeProgression`).
- **Deps:** OMDb season data (cached 7 days). Falls back to last opened episode when metadata is missing.
- **Perf/storage:** no new storage. **Complexity:** M. **Release:** initial.
- **Honesty:** label is "Next up", derived from manual marks and opens, not playback.

### N-5. Offline and quota banner (initial)
- **Problem:** quota/offline looks like an empty app.
- **Remote:** a single focusable "Retry" and "Metadata settings" strip at top of content; auto-dismiss on success.
- **Tech:** `ConnectivityManager.NetworkCallback` plus existing `MetadataHealth`.
- **Complexity:** S. **Release:** initial.

### N-6. First-run onboarding and empty states (initial)
- **Problem:** no guidance on first launch (pointer mode in player, history meaning, OMDb key).
- **Remote:** 3 cards: how the player cursor works, what Recently Opened means, optional personal key. Skippable with Back.
- **Tech:** compose dialog, one boolean pref. Existing first-use hints stay.
- **Complexity:** S. **Release:** initial.

### N-7. Per-title preferred source memory (later)
- **Problem:** providers fail often; retrying costs several presses.
- **Remote:** Details shows "Last worked: VidSrc.to"; failed-source toast offers "Try next source".
- **Tech:** add `last_good_source` per imdb_id. Needs DB v4 (additive column or small table). No signal of "worked" exists; define as "user stayed >= 60 s or pressed Mark watched". Weak signal; document.
- **Complexity:** M. **Release:** later; needs owner sign-off on the signal.

### N-8. Android TV "Watch Next" row (later)
- **Problem:** the launcher can't resume NowShowing titles.
- **Remote:** system home screen row; Select deep-links to Details.
- **Tech:** `androidx.tvprovider`, `WatchNextProgram` of type "continue" without playback position (omit duration/position to avoid fake progress). Needs intent filter for deep link.
- **Deps:** new library, manifest permission `com.android.providers.tv.permission.WRITE_EPG_DATA` (verify).
- **Complexity:** M. **Release:** later; user-visible outside the app, treat as opt-in.

### N-9. Higher-resolution artwork via optional TMDB key (later, owner decision)
- **Problem:** OMDb posters are about 300 px wide; they look soft on 4K and cannot serve backdrops.
- **Remote:** none; Settings entry for an optional personal TMDB key.
- **Tech:** second API client behind an interface; only used when a key is present; IMDb ID to TMDB `find` lookup; image CDN via Coil. Contradicts "avoid new infrastructure" unless the owner opts in.
- **Complexity:** L. **Release:** later; blocked on ADR-6.

### N-10. Curated collections via catalog sections (initial, content-only)
- **Problem:** shelves are generic.
- **Remote:** new shelves appear on Home or a "Collections" entry on Browse.
- **Tech:** `catalog.json` already supports named sections up to 64 x 100 IDs. Add review gate (PR required).
- **Complexity:** S. **Release:** initial.

### N-11. Settings: test key, diagnostics shortcut (initial)
Part of F-SET-1.

### Rejected or deferred indefinitely
Accounts and sync (no backend), trailers (needs a video host), downloads, AI or LLM recommendations (adds service and privacy cost; local mood scoring already covers need), always-on background refresh (battery and RAM on TVs).

## 5. Out of scope

New backend, native stream extraction, DRM work, Google Play, Fire TV/Tizen/webOS, touch UI.
