# NowShowing TV — Performance & Resource Baseline
**Date:** 2026-11-30  
**Version:** 1.6.0-rc.5 (versionCode 16004)  
**Baseline commit:** `1d798c2`  
**Variant:** `release` (minified with R8, resource shrunk) & `debug` (preview)

---

## 1. Measured Build & Storage Artifact Baselines

| Metric | Measured Baseline (`1d798c2`) | Notes / Constraints |
|---|---|---|
| **Debug APK size (`app-debug.apk`)** | 22,750,232 bytes (21.70 MiB) | Development-signed Preview package (`com.nowshowing.tv.preview`) |
| **Release APK size (`app-release.apk`)** | 10,553,910 bytes (10.06 MiB) | ProGuard/R8 full mode, resource shrinking enabled (`com.nowshowing.tv`) |
| **Release DEX Footprint** | 2 DEX files, 105,417 method IDs, 24,407 classes | Measured from `classes*.dex` headers in `app-release.apk` |
| **JVM Unit Test Count** | 171 tests passing (`0` failures, `0` skipped) | Robolectric + JUnit 4 across 41 test suites (`./gradlew testDebugUnitTest --rerun-tasks`) |
| **Release Packaging Test Count** | 12 tests passing (`0.108s`) | `python -m unittest discover -s scripts -p 'test_*.py'` |
| **Android Lint (`lintDebug`)** | 0 errors, 49 warnings, 2 info (51 total) | Baseline `app/build/reports/lint-results-debug.xml` |
| **Gradle Build Time (`testDebugUnitTest` + `lintDebug`)** | 2m 29s (`--no-daemon`) | Local JDK 21.0.7 + Android SDK 35 (`build-tools` 35.0.1) |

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

