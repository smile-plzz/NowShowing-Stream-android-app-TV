# NowShowing TV — Overhaul Handoff Package

Audit date: 2026-12-12. Target repo: `smile-plzz/NowShowing-Stream-android-app-TV` (code and in-app URLs call it `NowShowing-Stream-Android-TV`). Audited commit: `595c133` on `main` (app `1.6.0-rc.5`, versionCode 16004, DB schema v3).

## Read this first

The brief assumed a rough app needing a rewrite. The repo is not that. It already went through one large "product excellence" pass: Apple-style tokens, a 6-style typography scale, `ReturnFocusScope`, a v3 migration, bounded caches, 158 JVM tests. So the plan here is **finish, unify and harden**, not rebuild. Rewriting the architecture would burn working, tested code.

The biggest real problems, each evidenced in `docs/audit/REPOSITORY_AUDIT.md`:

1. Design-system migration is half done. `NsNavBar`, `NsShelf`, `NsSegmentedControl` have zero call sites. All 7 screens still use legacy `TvTopBar`. About 95 text literals are below the system's own 16 sp floor.
2. Focus handling is one saved string per screen. No focus groups, no `focusRestorer`, no key handling outside the player. Top-level tab switches throw away scroll and focus (no `saveState`).
3. `NsTextTertiary` (used for years, hints, muted copy) computes to about 3.6:1 against the background. The repo's own docs claim 4.5:1.
4. Reliability hangs on a single shared public OMDb key committed in source, and on third-party embed providers.
5. Docs drifted: `ARCHITECTURE.md` says schema v2, code is v3. 20+ overlapping handoff docs.
6. Dead weight: `tv-foundation`/`tv-material` declared, imported nowhere. Media3 (exoplayer, hls, dash) shipped with zero registered native sources.

## Coverage and confidence

Read in full or near-full: manifest, both Gradle files, `NowShowingApp`, `MainActivity`, `Screen`, `ReturnFocus`, `TvFocusableCard`, `TvSectionTab`, `TvContentRow`, `Color`, `Theme`, `HomeViewModel`, `ApiClient`, `MetadataCredentials`, `CloudCatalog`, `ARCHITECTURE`, `PRODUCT_STATE`, `KNOWN_LIMITATIONS`, `PERF_BASELINE`, `REMOTE_NAVIGATION`. Partial: `HomeScreen` (first 200 of 637 lines), `NowShowingDatabase`, `SourceRegistry`, `WebEmbedScreen` (grepped). Pattern-searched only: `PlayerScreen`, `DetailsScreen`, `SettingsScreen`, `SearchScreen`, `MediaRepository`.

Not done: no build, no test run, no device run, no profiling. Every performance statement is a hypothesis to measure, not a measurement. Items marked **(verify)** need a read before work starts.

## Index

| File | Contents |
|---|---|
| `docs/audit/REPOSITORY_AUDIT.md` | Findings with file evidence, keep/refine/redesign table, tech debt register |
| `docs/product/PRODUCT_REQUIREMENTS.md` | Feature refinement plan and prioritized new-feature proposals |
| `docs/design/TV_DESIGN_SYSTEM.md` | Tokens, type scale, components, motion, focus visuals |
| `docs/design/UX_NAVIGATION_SPEC.md` | D-pad and remote spec, per-screen focus maps, Back rules |
| `docs/architecture/TARGET_ARCHITECTURE.md` | Target structure and technical decisions (ADRs) |
| `docs/agents/AGENT_PLAN.md` | Agent roles, file ownership, coordination rules |
| `docs/roadmap/IMPLEMENTATION_ROADMAP.md` | Phases, tasks, dependencies, completion criteria, risks |
| `docs/qa/TESTING_AND_ACCEPTANCE.md` | Test strategy and measurable acceptance criteria |
| `docs/release/RELEASE_PLAN.md` | Versioning, signing, rollout |

Owner decisions blocking work are listed at the end of `docs/roadmap/IMPLEMENTATION_ROADMAP.md`.
