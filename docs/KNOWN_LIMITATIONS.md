# Known limitations — 1.6.0-rc.6

- Library playback covers Jellyfin servers and public domain films only. It has been tested against a simulated Jellyfin server, not a real one. Discover lists titles known when its index was built.
- Other movie/series sources are external web/iframe providers inside WebView. Native diagnostic demos have been removed. No stream extraction or DRM bypass is implemented.
- Web completion/progress is not integrated. Default-on autoplay does not automatically advance these providers; use manual Next episode. No web timestamp resume or completion-driven related panel is claimed.
- Recently opened means a page was opened. Manual Watched is a title-level label, preserved across reopening any episode. Measured native Continue Watching is separate.
- Provider play buttons, seeking, subtitles, catalog, availability and fullscreen quirks remain provider-dependent. Page loading does not prove video playback.
- Next episode and season boundaries need OMDb metadata. When unavailable, the app explains the limitation and supports retry/explicit selection; it cannot verify the provider's catalog or future episode availability.
- Up to five locally supplied OMDb keys are supported. Invalid/inactive keys fall back in order; quota, network, service and no-results failures do not rotate credentials. Additional supplied keys are not published in source/APKs and require local configuration. Public/demo credentials can reach quota.
- Expired cached metadata is a temporary service-failure fallback, up to 30 days after expiry. Cached related titles may be absent on a fresh device. Shelves are curated picks rather than real-time popularity rankings.
- Filtering handles exposed WebView requests and supported rule syntax; it is not Brave Shields and cannot eliminate every intrusion. Failed updates keep known-good rules.
- Cache clearing preserves user data. SQLite payload sizes differ from database file allocation; no forced VACUUM runs during navigation. Loaded screens and in-flight image work can retain or repopulate content.
- No accounts, cloud sync or downloads. Library backup/restore is manual JSON export/import in Settings (Library & Data); there is no automatic backup. Diagnostic reports exclude viewing history and secrets but include device model and public certificate; review before sharing. Some TVs have no clipboard consumer or share target; the report remains visible.
- PR builds use development signing. Permanent-signing secrets and same-certificate upgrades are not proven by source inspection or CI success. Certificate mismatch prevents in-place upgrades; do not uninstall without understanding data loss.
- Memory/image/network bounds are implemented; no real-TV before/after profiler measurements are available. Device-wide slowness may remain. The previously successful owner playback test predates this candidate.
- Google Play publication, Fire TV certification, Tizen and webOS are outside this release.

## Discovery and recommendation scope

Mood discovery uses fresh cached metadata plus authored IMDb-ID lookups per uncached mood selection (sequential, through the existing two-slot global limiter). Local year changes and repeated mood selections within the session do not hydrate new candidates. Missing details may use the repository's existing stale recovery path. Results are deterministic heuristics over available genre/plot text, not full-catalog recommendations. Specific moods can have no matches. More Like This uses fresh cached details only, no new requests, and requires shared authored theme evidence. It may be absent on a cold installation. Remote collections remain disabled pending a selected permitted source and maintenance process. No automatically refreshed new-release feed is included.
