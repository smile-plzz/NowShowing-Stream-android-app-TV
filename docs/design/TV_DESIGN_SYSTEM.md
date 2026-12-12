# NowShowing TV Design System

Builds on the tokens already in `ui/theme/Color.kt` and `Theme.kt`. This spec closes gaps; it does not restart. Every value marked **(verify on device)** depends on the panel's reported density.

## 1. Principles
Quiet, dark, cinematic. Artwork is the color. One accent. Focus is the loudest thing on screen. Motion under 200 ms, no looping animation in lists.

## 2. Tokens

### Color (keep, fix)
| Token | Value | Rule |
|---|---|---|
| `NsBackground` | `#0B0B0D` | Screen base |
| `NsSurface1` / `NsSurface2` | `#161618` / `#1F1F22` | Cards, controls |
| `NsTextPrimary` | `#F5F5F7` | Titles, selected |
| `NsTextSecondary` | 64% (about 7.5:1) | Body, metadata |
| `NsTextTertiary` | 40% (about 3.6:1, **fails**) | **Raise to about 54%** so it reaches >= 4.5:1; use only for non-essential hints |
| `NsAccent` | `#0A84FF` | Focus, selection, primary action |
| `NsRatingStar` | `#FFD60A` | Rating star only. Wire it up (cards currently show blue). |
| `NsDestructive` | `#FF453A` | Errors, delete |
Delete legacy aliases (`AccentCyan`, `AccentGold`, `BgDark`, `SurfaceDark`, `SurfaceVariant`, `TextPrimary`, `TextSecondary`, `TextMuted`, `FocusBorder`, `FocusGlow`, `CardBorder`) once call sites migrate. A unit test (extending `DesignSystemTest`) computes every text/background pair and fails under 4.5:1 (3:1 for 24 sp and larger).

### Typography (existing `NsTypography`, add enforcement)
| Style | Size | Use |
|---|---|---|
| Display | 48 sp | Hero title only |
| Title | 32 sp | Screen title, Details title |
| Headline | 24 sp | Shelf heading |
| Body | 20 sp | Plot, descriptions |
| Caption | 18 sp | Card title, chips, metadata |
| Micro | 16 sp | Year, tags, hints. **Floor.** |

Rule: no `fontSize =` literal in `ui/` except inside `NsTypography`. A lint-style unit test greps sources for `fontSize = ` and fails on any hit outside `ui/theme/`. Current violation count: 95 under 16 sp.

### Spacing, shape (existing)
`NsSpacing` 4/8/16/24/32/48/64/96. Safe margins 56 dp horizontal, 36 dp vertical (5% overscan at 1080p). Today's screens use hard-coded `48.dp` paddings; replace with `NsSpacing.safeMarginHorizontal`. Radii 12/16/20/28.

### Sizing
| Element | Spec |
|---|---|
| Poster card | 176 x 264 dp (up from 150 x 225), 2:3, 16 dp gap, about 6 visible at 1080p |
| Wide card (Recently Opened, episodes) | 288 x 162 dp, 16:9 |
| Hero | full width, 380 dp, left-aligned content column max 560 dp |
| Minimum focus target | 48 dp high, 64 dp wide |
| Nav bar | 72 dp high |
Validate against 720p, 1080p, 4K (**verify on device**: many 4K TVs report 1080p-equivalent dp, others report 2160p at density 2.0).

## 3. Components (single set, `ui/common/`)

| Component | Replaces | Notes |
|---|---|---|
| `NsNavBar` | `TvTopBar`, `TvSectionTab` | Brand left, tabs center, `Settings` right; selected tab = primary text + 2 dp underline; focused = accent underline + surface fill; tab row is a focus group that remembers the active tab. |
| `NsPosterCard` | `TvFocusableCard` | One implementation. Title 18 sp (1 line), year/rating 16 sp. No `Loading…` text under the image; flat `NsSurface2` placeholder. Gradient overlay only when overlaying text. |
| `NsWideCard` (new) | inline rows in Home | For Recently Opened and episodes. |
| `NsShelf` | `TvContentRow` | Heading 24 sp, no accent bar, pivot-aligned scrolling, skeleton and error slots. |
| `NsButton` | `TvPlayerActionButton` (93 uses) | Moves out of `ui/player`. Variants: Primary (accent fill), Secondary (surface), Icon. Min 56 dp high. |
| `NsSegmentedControl` | ad-hoc chips | Used for Browse/Search filters. |
| `NsStateMessage` | inline messages | Loading, empty, error, offline variants; always includes a focusable recovery action when recovery exists. |
| `NsToast` | | Auto-dismiss 4 s, never takes focus. |
| `NsDialog` (new) | per-screen dialogs | Traps focus inside, restores on dismiss, Back closes. |

## 4. Focus visuals (one rule set)

| State | Poster/wide card | Button | Tab |
|---|---|---|---|
| Rest | Surface1 fill, 1 dp separator border | Surface2 fill | secondary text |
| Focus | scale 1.06 (tween 150 ms, `FastOutSlowInEasing`), 3 dp accent border, soft shadow | accent fill, 1.03 scale | accent underline + Surface2 at 50% |
| Pressed | scale 1.02 | 90% brightness | none |
| Disabled | 40% alpha, not focusable | same | n/a |
Title color does not change on focus (today it flips to blue and bold, which reflows text width). Focus indicator must be visible against both dark artwork and light posters; the 3 dp border is the guarantee.

Reduced motion: if `Settings.Global.ANIMATOR_DURATION_SCALE == 0`, skip scale animation.

## 5. Motion
| Case | Spec |
|---|---|
| Focus scale | 150 ms |
| Screen transition | 200 ms fade, no slide |
| Hero backdrop swap | 300 ms crossfade, only if N-3 ships |
| Skeletons | static, no shimmer (matches current `ShimmerBox`) |
| Infinite animations | none in lists; the player may use one for the loading indicator |

## 6. Content states
| State | Pattern |
|---|---|
| Loading (cold) | Skeleton cards at final size, heading visible, focusable first element available |
| Loading (warm) | Cached content immediately, quiet "Updating" label |
| Empty | Icon, one sentence, one action (e.g. "Browse movies") |
| Error | Cause class, one sentence, Retry focused, secondary Settings link |
| Offline | Top strip, content kept from cache |
| Sparse results | "No matches in the current collection" plus Try a different mood |

## 7. Accessibility
Content descriptions on cards ("Title, year, rating, in watchlist"), selected/checked semantics on tabs and toggles, `Role.Button`. TalkBack traversal order equals D-pad order. No information by color alone (watched = check icon plus text).

## 8. Copy
All strings in `res/values/strings.xml` with a naming scheme `screen_element_purpose`. Tone: plain, short, no exclamation marks, no blame.
