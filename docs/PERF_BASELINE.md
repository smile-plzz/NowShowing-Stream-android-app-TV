# NowShowing TV — Performance & Resource Baseline
**Date:** 2026-11-30  
**Version:** 1.6.0-rc.5 (versionCode 16004)  
**Baseline commit:** `1d798c2`  
**Variant:** `release` (minified with R8, resource shrunk) & `debug` (preview)

---

## 1. Measured Build & Storage Artifact Baselines

| Metric | T-00 Baseline (`1d798c2`) | Post `P-01` (Deps) | Post `P-02` (R8) | Post `C-03` + `U-01` (Final) |
|---|---|---|---|---|
| **Release APK size (`app-release.apk`)** | 10,553,910 B (10.06 MiB) | 10,098,206 B (9.63 MiB) | 3,166,032 B (3.02 MiB) | **1,728,640 B (1.65 MiB)** (`-83.6%`) |
| **Release DEX Footprint** | 2 DEX, 105,417 methods, 24,407 classes | 2 DEX, 101,753 methods, 24,123 classes | 1 DEX, 35,476 methods, 5,689 classes | **1 DEX, 18,529 methods, 3,565 classes** |
| **JVM Unit Test Count** | 171 tests / 41 suites | 173 tests / 41 suites | 173 tests / 41 suites | **157 tests / 38 suites** (0 fail, 0 skip)* |
| **Release Packaging Test Count** | 12 tests passing | 12 tests passing | 12 tests passing | **12 tests passing** |
| **Debug APK size (`app-debug.apk`)** | 22,750,232 B (21.70 MiB) | 33,733,799 B | — | **17,761,610 B (16.94 MiB)** (`-21.9%`) |
| **Android Lint (`lintDebug`)** | 0 errors, 49 warn, 2 info | — | — | **0 errors, 42 warn, 0 info** |

\* `C-03` intentionally removed 3 native-only playback test suites (`MediaSourceResolverTest`, `PlaybackCoordinatorTest`, `SourceValidationTest`) and 2 native-compat assertions in `SourceRegistryTest`; added coverage includes shared `HardBlockedHosts`, 7-day SQLite details cache / `MetadataMetrics.diskHits`, and `F-01` prerelease-aware semver update checks.

---

## 2. In-Memory and Cache Allocation Bounds (Verified in Source)

- **Coil Decoded Image Cache:**  
  - In-memory bitmap pool: capped at **16 MiB**  
  - On-disk cache: capped at **50 MiB**  
  - Downsampling: Posters requested at **300×450**, backdrops at **1280×720**  
  - Lazy grid optimization: Flat placeholders, no image crossfades in LazyRows/LazyColumns.

- **Metadata Repository & SQLite:**  
  - Concurrent network calls: bounded globally to **2 active requests** across all repository instances  
  - Mutex striping: **64 striped mutexes** to prevent duplicate concurrent queries for identical IMDb IDs  
  - In-memory LruCache: **128 entries**, 24-hour TTL  
  - Persistent SQLite payload store (`metadata_cache`): capped at **500 records**, **64 KiB** max per payload (~32 MiB logical cap)  
  - Pruning: performed automatically on app startup and cache insertion.

---

## 3. Physical TV Measurement Protocol (Pending Owner Device Session)

To satisfy the brief's requirement that no performance claims ("smoother", "faster") be made without comparable numbers, the following protocol is established for physical TV evaluation using the built-in App Health Recorder (`BrowsingRecorder`):

### Standard Benchmark Route:
1. **Cold Launch:** App start from closed state → Home first paint → cached shelves visible → network hydration complete.
2. **Navigation Loop:**
   - Home → scroll first shelf
   - Navigate to Movies tab → scroll grid down 3 rows
   - Open title Details → verify initial Play focus
   - Press Back → verify exact scroll and card focus restoration
   - Navigate to Watchlist
   - Navigate to Search → enter query "Batman" → clear query
   - Navigate to Details → select Play → enter WebView provider
   - Press Back → exit fullscreen/controls → return to title
3. **Repetition:**
   - 3 cold runs (clearing process between runs)
   - 3 warm runs (navigating route repeatedly in a single session)

### Metrics to Record from App Health Dialog:
- Frame count & duration
- Median frame time (ms)
- 95th percentile frame time (p95 ms)
- 99th percentile frame time (p99 ms)
- Slow frame count (>16.6ms for 60Hz, >33.3ms for 30Hz)
- Pss / Java heap footprint at route completion
- Target TV Model, Android OS version, WebView implementation version

*Note:* In accordance with ground rule 7 of the handoff brief, all optimization work will be guarded against this protocol.

