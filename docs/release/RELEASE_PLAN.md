# Release Plan

## Versioning
Current `1.6.0-rc.5` (code 16004). Overhaul ships as **1.7.0**: `1.7.0-rc.1` after Phase 3, `rc.2+` after Phases 4-5, stable after Phase 6 sign-off. Current `versionCode` 16004 pairs with `1.6.0-rc.5`; infer the scheme from `scripts/test_version_truth.py` and the release docs before choosing the next code, and do not hand-edit versions across files.

## Signing and upgrade safety
`docs/KNOWN_LIMITATIONS.md` warns that PR builds use development signing and that a certificate mismatch blocks in-place upgrade. Before any RC is offered to users: confirm the permanent keystore secrets exist in CI (`signing_mode` output), install the RC over the previous release on a real device, and record the signing SHA-256 (Settings > App health shows it). Never advise uninstalling without a warning about data loss (watchlist, history); backup/restore (F-LIB-2) reduces that risk once shipped.

## Pipeline
1. Merge `integration/overhaul` to `main` only at RC points.
2. CI: unit tests, Python tests, both variants, packaging script, publisher checks (checksums, both variants, certificate report, exact commit, prerelease flag), as already implemented in `scripts/`.
3. RC published as prerelease; owner installs on target TV; checklist from `TESTING_AND_ACCEPTANCE.md` recorded.
4. Stable only after: acceptance boxes ticked, no open crash, Phase 0 vs final App Health numbers attached.

## Migration notes (user-facing)
- Data kept: watchlist, recently opened, watched episodes, search history, preferences, personal OMDb keys.
- DB schema stays v3 unless N-7 ships (v4, additive).
- Layout and focus change; first launch shows a short onboarding (skippable).
- Native Continue Watching shelf hidden (no native sources); data retained.

## Rollback
Keep the previous APK on the release page. Because v4 would be forward-only, ship N-7 in its own release after the UI overhaul has been stable for a cycle.

## Release documents to update
`CHANGELOG.md`, `README.md`, `docs/releases/v1.7.0*.md`, `docs/ARCHITECTURE.md` (schema, components), `docs/KNOWN_LIMITATIONS.md`, `docs/REMOTE_NAVIGATION.md` (new key map), `docs/INSTALLATION.md`. Archive superseded handoffs under `docs/archive/`.

## Risks
| Risk | Mitigation |
|---|---|
| Focus regression on a remote type not tested | Device matrix with 3 remotes; BUTTON_A/B mapping; no function behind Menu only |
| Visual changes degrade performance | Perf budgets are release gates; remove effect rather than relax budget |
| Provider changes mid-release | Provider pass on 3 hosts; release notes state availability is provider-dependent |
| Shared OMDb quota exhausted at launch | Test key and onboarding prompt; stale-cache fallback already in place |
| Scope growth | Phase 4 items are optional; cut N-3, N-7, N-8 first |
