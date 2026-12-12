# Testing Strategy and Acceptance Criteria

## 1. Current state
39 JVM test suites (Robolectric, JUnit4, MockWebServer, coroutines-test), reportedly 158 tests; 8 to 12 Python release-script tests. No `androidTest`. No macrobenchmark. No baseline recorded on a real TV (`PERF_BASELINE.md` pending). Verify counts in Phase 0.

## 2. Test layers

| Layer | Tooling | Covers |
|---|---|---|
| Unit | JUnit4, coroutines-test | Repository, mood scoring, next-up, source validation, filters, migrations |
| Compose/Robolectric | `ui-test-junit4`, `performKeyInput` | Focus order, restore, Back, states, semantics |
| Design-rule tests | JVM, source scan | No `fontSize =` outside theme; contrast >= 4.5:1 for every text/background pair; no legacy alias use |
| Migration | SQLite fixtures v2 and v3 in test resources | Upgrade preserves rows; backup/restore round trip |
| Instrumented (new) | `androidTest`, Android TV emulator in CI if feasible | Launch, navigation walk, rotation absent (landscape lock), process death |
| Macrobenchmark (new) | Macrobenchmark + Baseline Profile | Cold/warm startup, Home scroll jank, tab switch |
| On-device manual | Real remotes | Final focus, provider playback, pointer, performance feel |
| App Health recorder | In-app `BrowsingRecorder` | Frame times along the standard route (existing protocol) |

## 3. Automated acceptance tests (must exist and pass)

| ID | Test |
|---|---|
| NAV-1 | Walk each top-level screen with simulated DPAD keys; every focusable element reachable; no step leaves focus unset |
| NAV-2 | Up from content lands on the active tab; Down from nav lands on last content item |
| NAV-3 | Open Details from card k in shelf s, Back: focus on same key, scroll index unchanged |
| NAV-4 | Tab A -> B -> A restores scroll, focus, and does not reload shelves |
| NAV-5 | Back chain per UX spec section 3 for every screen |
| NAV-6 | Dialogs trap focus; Back closes and restores origin focus |
| NAV-7 | Duplicate titles in two shelves restore the correct card |
| NAV-8 | Removed item on return falls back to neighbor |
| UI-1 | Type floor and contrast tests |
| UI-2 | Every state (loading, empty, error, offline, sparse) renders with a focusable recovery action when recovery exists |
| UI-3 | All user-visible strings come from resources (source scan for quoted literals in `Text(`) |
| DATA-1 | v2->v3 and (if built) v3->v4 migrations keep all rows |
| DATA-2 | Backup export excludes keys; import is idempotent |
| PLAY-1 | Existing playback/embed/pointer/filter tests unchanged and green |
| PERF-1 | Parallel Home load: N shelves finish in about max, not sum, of fake latencies |

## 4. Manual and device matrix

| Dimension | Values |
|---|---|
| Devices | Lowest-spec target TV (D1), one mid-range Google TV, Android TV emulator 1080p, emulator 4K |
| Android | 8.0 (API 26, minSdk), one of 11-12, 14+ |
| Remotes | Stock D-pad remote, Google TV remote (no Menu key), generic Bluetooth remote |
| Network | Good, offline from launch, offline mid-session, slow (throttle) |
| Metadata | Fresh install with demo key, with quota exhausted, personal key |
| Data | Fresh install, upgrade from 1.5.1, upgrade from 1.6.0-rc.5 with real data |
| Providers | 3 of the 11 (record which) |

Manual script: the standard route in `PERF_BASELINE.md` plus the UX spec walk (section 8) per screen.

## 5. Acceptance criteria

### Navigation
- [ ] Every interactive control reachable by D-pad only (NAV-1)
- [ ] Focus never disappears: after any key, `LocalFocusManager` has a focused element, measured in NAV-1
- [ ] Focus restoration passes NAV-3, 4, 7, 8
- [ ] Back chain matches spec (NAV-5)
- [ ] No traps (NAV-6), no unreachable controls

### Performance (device-measured; replace with owner's targets after Phase 0)
Initial budgets, to be confirmed against the Phase 0 baseline:
| Metric | Budget |
|---|---|
| Cold start to first Home content (warm DB cache) | <= 2.5 s on lowest-spec TV; no regression vs baseline |
| Cold start fresh install to first shelf | <= 6 s on good network |
| Frame time while scrolling shelves | p95 <= 33 ms (30 fps panels) or <= 16.6 ms where 60 Hz capable; slow frames < 5% |
| Focus move response | visible change within 100 ms |
| Tab switch (cached) | content visible <= 300 ms |
| Java heap after standard route | no growth > 20% across 3 repeats (no leak trend) |
| Release APK | <= 12 MB (baseline 10.0 MB) |
| 2 h soak | no crash, no ANR, no heap trend |
These numbers are proposals; the documents show no measured data to derive them from.

### Usability
- [ ] All text >= 16 sp; contrast >= 4.5:1 (UI-1)
- [ ] One focus style per component type
- [ ] Every error has cause plus one recovery action
- [ ] Launch to playing for a returning title in <= 3 presses (Recently Opened, Select, Play)

### Reliability
- [ ] Upgrade from 1.5.1 and 1.6.0-rc.5 keeps watchlist, recents, watched marks, prefs, keys
- [ ] Migration tests pass (DATA-1)
- [ ] Playback regression suite green; 3 providers pass manual run
- [ ] Offline launch shows cached content or a clear offline state
- [ ] No new permission added unless approved (Watch Next only)

## 6. CI additions
Existing workflow builds both variants. Add: design-rule tests as a required check; instrumented smoke on emulator (nightly if too slow per PR); Python version-truth already present; failing any required check blocks merges to `integration/overhaul`.

## 7. Evidence format
Each PR: test names run and results; for UI, a short focus-walk note. Each RC: filled device matrix, App Health reports (before/after), known issues list.
