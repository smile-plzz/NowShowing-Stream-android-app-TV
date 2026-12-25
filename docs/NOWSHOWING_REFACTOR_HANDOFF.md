# NowShowing refactor: assessment and handoff

Baseline: `main` at `436a646` (1.6.0-rc.5 / 16004). Work: branch `feat/airwave-rail-discover-library` (1.6.0-rc.6 / 16005).

Three owner decisions shape this work:

- **OMDb stays the metadata provider.** TMDB is not added.
- **The existing web sources stay as they are.** Their code, order and manual "next source" behaviour are unchanged.
- **The owner publishes the release.** See [Releasing](#releasing).

Automatic source selection, health checks and failover exist only for sources the viewer has the right to play: their own Jellyfin servers and public domain films on the Internet Archive. They do not cover the web sources, and a library failure never opens a web source.

## 1. Architecture assessment (baseline)

Kotlin 2.0, Compose with Material 3, Navigation Compose, Media3 1.4.1, Retrofit/OkHttp, Coil 2 and plain `SQLiteOpenHelper` (schema v3). One module, manual construction, no dependency injection framework. This is a sound base and was kept.

| Finding | Effect | Now |
|---|---|---|
| All 11 entries in `SourceRegistry` are web embeds; no native source is registered | Media3, resume and autoplay were built but never ran | Library playback uses them |
| Seven screens each drew their own top bar | Focus rules differed by screen; Details had no active section | One shell around the navigation graph |
| Long-press existed only in Watchlist, where it deleted at once | No quick actions elsewhere | One action panel for poster cards |
| Browse filters apply only to loaded cards | Filtering a full catalog would exhaust the OMDb quota | Offline index; filtering costs no requests |
| Movies and Series can request up to 300 and 200 titles on opening | Heavy use of the free OMDb quota | Unchanged; see section 10 |
| Backup omitted `continue_watching`; import could lose watched labels and replace newer rows | Data loss on restore | Fixed |
| The published rc.5 release APK writes backups with shortened keys (`a`, `b`, `c`), because the shrinker renamed the backup classes | Its backups could not be read by any other build | Fixed; rc.5 files are translated on import |
| Published releases are signed with a new development key each time (the rc.2 and rc.5 certificates differ) | No release can update the one before it | Owner: add a permanent key, see [Releasing](#releasing) |
| `UpdateChecker` compares pre-release names as text | rc.10 would sort below rc.9 | Unchanged; avoid rc.10 or fix first |
| A demo OMDb key is in the public source | Shared quota; anyone can use it up | Unchanged; personal keys are the remedy |

## 2. Airwave to NowShowing: UI and navigation

| Airwave | NowShowing adaptation | Code |
|---|---|---|
| Icon rail that opens over content on focus | Same behaviour, eight sections, NowShowing colours and type | `ui/navigation/AppShell.kt` |
| Focus memory | Existing `ReturnFocusScope` kept; it now yields when the viewer has moved to the rail | `ui/common/ReturnFocus.kt` |
| Long-press side panel | Details, watchlist, watched label, remove from history | `ui/common/SidePanel.kt`, `TitleActions.kt` |
| Content first | Home opens on the featured title; history tools moved to the end | `ui/home/HomeScreen.kt` |
| Recovery messages in the player | Finding, reconnecting, switching, offline and failed states | `ui/libraryplayer/` |

Airwave's tv-material, Hilt and typed routes were not adopted: they would replace working code without a visible gain.

## 3. NXSHA features

Only the public home and browse pages could be read. Its title page, player and source picker were not observed, so nothing here claims to match them.

| Observed | Decision |
|---|---|
| Collections, genres, "Explore Worlds" by region and language | Built as Discover |
| Filtered browse pages | Built: type, genre, year, language, country, sort |
| Mood tiles | NowShowing already has a deeper Moods screen |
| Watchlist and personal space | Already present |
| Rating and vote filters | Not built: OMDb has no query for them and the index carries no ratings |

## 4. Catalog and metadata

- `assets/catalog/titles.json` holds about 6,600 films and series: IMDb ID, title, type, year, genres, languages, countries and a popularity number.
- The data is from Wikidata (CC0), built by `scripts/build_title_index.py`. Popularity is the number of Wikipedia editions that cover a title. It is not a live ranking.
- `TitleIndex` answers every filter on the device. OMDb is asked only for cards that are on screen, through the existing cache and two-request limit.
- To refresh: run the script, run the unit tests (`TitleIndexTest` checks the shipped file), then commit. Titles newer than the last build are missing from Discover, but Search still finds them.

## 5. Playback and sources

`PlaybackProvider` has one job: given a title, return playable candidates. There are two implementations.

- **Jellyfin.** Signs in once and stores the token, not the password. Matches by IMDb ID; title and year are used only when the server has no IMDb ID. Offers the original file, then the server's converted stream.
- **Internet Archive.** Only films whose release year is at least 96 years ago, the United States public domain rule. Uploads labelled as disc copies are skipped, and so are files much shorter than the film, because many uploads contain only the first reel. On 25 December 2026, about 14 of the 61 films from 1930 or earlier in the index had a complete file. Other countries can have longer terms, and a particular restoration or soundtrack can have its own copyright, which the app cannot detect.

`LibraryResolver` asks all providers at once with a 12 second limit; one failing server does not hide another. `LibraryPlayerViewModel` owns a single player with a 32 MB buffer limit for TVs with little memory.

Plex, Emby or a network share could be added as another `PlaybackProvider` without changes to the player.

## 6. Source selection and fallback (library only)

Order: healthy servers first, then the viewer's order in Settings, then the original file before a conversion. A server loses its place for speed only when it is much slower.

| Problem | Response |
|---|---|
| Unreachable or stalled | Retry after 1 and 3 seconds, then the next server |
| Format not supported | The same server's conversion, then another server |
| Refused (sign-in or permission) | Next server |
| No internet | Wait, then continue; no retries are used up |
| Nothing left | Say what failed; offer Try again and Back |

The position is kept across switches. Automatic switching between servers can be turned off in Settings. A failed server is tried last for a period that grows with repeated failures.

## 7. Database and compatibility

- Schema stays at version 3, so there is no migration. An in-place update keeps all data, but it needs a matching signing key; see [Releasing](#releasing).
- The backup format stays at version 1 with an added `continueWatching` list. Older backups import, and older app versions ignore the new list.
- Import no longer replaces newer rows on the TV with older rows from the file.
- Server sign-ins are in `library_servers.xml`, excluded from Android backup and from the JSON export.

## 8. APIs, dependencies and configuration

No new library dependencies.

| Service | Key | Limits |
|---|---|---|
| OMDb | Existing demo or personal keys | About 1,000 requests a day on a free key |
| Wikidata | None; used only when building the index | A build takes several minutes |
| Jellyfin | Viewer's own server and account | `http` only on private addresses, otherwise `https` |
| Internet Archive | None | Public service without a guarantee of availability |

The network security configuration now permits cleartext, because it cannot express private address ranges. `ServerAddress` enforces the restriction in code, and the web player still rejects anything that is not HTTPS.

## 9 and 12. Roadmap and complexity

| Phase | Depends on | Complexity | Status |
|---|---|---|---|
| 1. Shell, rail, focus, action panel | none | Medium | Built |
| 2. Offline index and Discover | 1 | Medium | Built |
| 3. Library providers, ranking, recovery | none | High | Built |
| 4. Library player, resume, next episode | 3 | High | Built |
| 5. Backup fixes | 4 | Low | Built |
| 6. Acceptance on real TVs | 1 to 5 | Medium | Owner |
| 7. Load Movies and Series as the viewer scrolls | 2 | Medium | Not started |
| 8. Scheduled index refresh in CI | 2 | Low | Not started |
| 9. More providers (Plex, Emby, network share) | 3 | Medium each | Not started |

## 10. Risks, limitations and testing

- **Web sources.** They are third-party sites that NowShowing does not control and that generally do not hold distribution rights. This is a legal and store-policy risk for a published app. They also give no progress information, so resume and autoplay cannot work for them.
- **OMDb quota.** Discover adds requests only for visible cards, but Movies and Series still load large collections on opening.
- **Jellyfin.** Tested against a simulated server, not a real one.
- **Rollback.** The data stays readable by 1.6.0-rc.5, but Android refuses a lower version code without uninstalling, which deletes local data. Export a backup first.

Automated coverage: ranking and recovery, provider matching, sign-in, address rules, the shipped index, backup round trips, and D-pad movement through the rail. Results of the checks run for this version are in the [release notes](releases/v1.6.0-rc.6.md).

On a real TV, check: rail and Back on every screen, long-press on a card, Discover filters, a public domain film with seek and resume, a Jellyfin film and episode, unplugging the network during playback, and an update over the installed version.

## 11. Recommended first milestone

Phase 1 and 2 together, because they change every screen and carry no playback risk. They are built here with the later phases, but can be accepted first by testing navigation and Discover without adding a server.

## Library edition

`./gradlew assembleRelease -PwebSources=false` builds an edition without the web sources and their player. It has its own package name (`com.nowshowing.tv.library`) and label, so it installs beside the standard app. The standard build is the default and the unit tests expect it.

## Releasing

**Signing comes first.** Releases so far carry throwaway development keys, so Android will refuse to install rc.6 over rc.5, and uninstalling rc.5 deletes its data. Export copies the library to the TV's clipboard, not to a file, so move it through the side-by-side Preview app:

- In rc.5, open Settings, then Library & Data, and choose **Export Backup**.
- Install the rc.6 `-debug.apk`. It appears as NowShowing Preview next to rc.5. Choose **Import Backup**, then **Paste**, then **Import**, and check that the watchlist is there.
- Only then uninstall rc.5 and install the rc.6 `-release.apk`. Export from Preview and import in the same way.

OMDb keys and settings have to be entered again.

1. Create a permanent key and add the four secrets described in [RELEASE_SIGNING.md](RELEASE_SIGNING.md). Later releases can then update this one in place.
2. Review and merge the branch into `main`. Leave `[publish]` out of the merge message unless you want to publish at once.
3. In Actions, run **Build and Release Android TV** on `main` with **publish** selected.
4. Check that `build-info.json` in the release says `"signingMode": "permanent"`.
