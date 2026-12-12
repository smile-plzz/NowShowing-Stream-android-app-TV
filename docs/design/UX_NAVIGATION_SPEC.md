# UX and D-pad Navigation Specification

Every rule below is testable. Test IDs link to `docs/qa/TESTING_AND_ACCEPTANCE.md`.

## 1. Key map (all non-player screens)

| Key | Behavior |
|---|---|
| D-pad arrows | Move focus; never leave focus on nothing |
| Select / Enter / DPAD_CENTER | Activate |
| Long-press Select (>= 500 ms) | Context actions on cards (see section 4); no-op elsewhere |
| Back | Close overlay, then clear text input, then pop screen (see section 3) |
| Menu | Context actions for the focused card; on Details = episode/source menu; on Player = app controls |
| Media Play/Pause | Player only |
| Search / Assistant voice key | Open Search with voice if available |
| Page Up/Down, channel +/- | Jump one viewport in lists and grids (**optional**, if hardware sends them) |
Today `MainActivity.onKeyDown` is an empty stub and only Player/WebEmbed handle keys. Implement key handling in one `Modifier.tvKeys(...)` helper in `ui/common`, so screens declare intent instead of matching keycodes.

## 2. Focus model

Structure: `Screen > FocusGroup(NavBar) + FocusGroup(Content)`. Use `focusGroup()`, `focusProperties { enter = ...; exit = ... }` and `focusRestorer()` from Compose foundation (stable; avoids relying on `tv-foundation` alpha).

Rules:
1. **Initial focus** is defined per screen (section 5) and set once when the first target composes. Never request focus again on recomposition.
2. **Entering a group** lands on its remembered item: Up from content into the nav bar focuses the active tab; Down from the nav bar lands on the last-focused content item, or the first if none.
3. **Rows** remember their own last-focused item (`focusRestorer` per row). Moving Down/Up between rows keeps the column index when the target row is long enough, else the last item.
4. **Edges**: Left at the first item of a row does nothing (no wrap, no sidebar exit). Down at the last row does nothing. Up at the top row enters the nav bar.
5. **Return restore**: on Back from Details/Player to a list screen, focus returns to the same item key, scroll position unchanged. If the item no longer exists, focus the nearest neighbor in the same row, else the first item in the row.
6. **No traps**: any dialog or overlay has a visible dismiss target and closes on Back.
7. **Stable keys**: focus keys are `"{shelfId}:{imdbId}"`, never title or poster URL.
8. **Disabled controls** are removed from the focus order, not just dimmed.

Implementation notes for Agent 3: replace `ReturnFocusScope`'s single string with a map `shelfId -> imdbId` plus screen scroll index, saved with `rememberSaveable`. Wait for the target to be composed (`LazyListState.scrollToItem` then `awaitFrame`, retry up to 3 frames) before `requestFocus`.

## 3. Back behavior

| From | Back goes to |
|---|---|
| Home | Exit app (system default). Single press, no intermediate step, to match platform convention. |
| Movies, Series, Moods, Search, Watchlist, Settings | Home, with Home state restored |
| Details | Previous screen (list, Search results, Home), focus restored on the originating card |
| Player (web) | Closes provider fullscreen if active, else opens app controls, else Details (existing rules in `docs/REMOTE_NAVIGATION.md`; unchanged) |
| Dialog or overlay | Closes it, focus returns to the control that opened it |
| Search with text | Clear text, second Back leaves |
Opening Player from Home (Recently Opened, Hero Play): Back from Player lands on **Details of that title** (existing `MainActivity.kt:~235` behavior), second Back to Home. Keep; it gives a safe place to change source. Document as intended.

Top-level tabs use `popUpTo(Home){ saveState = true } + restoreState = true + launchSingleTop`, so a tab's scroll, focus and ViewModel survive switching.

## 4. Context actions (long-press / Menu)

| Surface | Actions |
|---|---|
| Poster card in Home/Browse/Search | Add to / Remove from watchlist, Open details |
| Recently Opened card | Mark watched / unwatched, Remove from history, Open details |
| Watchlist card | Remove (with undo), Open details |
| Episode row | Mark watched / unwatched, Mark previous as watched |
Presentation: anchored `NsDialog` menu, max 4 items, first item focused. Always also reachable without long-press (Details has visible buttons) so no function depends on the gesture.

## 5. Per-screen specification

### Home
- Initial focus: hero Play. If hero missing and Recently Opened exists: first Recently Opened card. Else first shelf item. Else Retry.
- Order: Nav, Hero, Recently Opened, Featured, genre shelves, popular.
- Down from hero Play goes to Recently Opened or first shelf. Left/Right inside hero switches Play and More Info.
- "Refresh" and "Manage history" leave the main path: Refresh = Menu key on Home or Settings; Manage history = row heading action focusable via Up from the first Recently Opened card.
- Return from Details: same card, same scroll.
- Error: `NsStateMessage` with Retry focused, secondary "Metadata settings".

### Browse (Movies, Series)
- Initial focus: first poster in grid (not the filter chips). Up from first row goes to chips, then nav bar.
- Grid: 5-6 columns; Left at col 0 does nothing; Down loads next page when within 2 rows of end (existing pagination), focus stays put during load.
- Tab switch restores everything.

### Moods
- Initial focus: last used mood, else first. Phrase tiles in a grid; Select loads results shelf below; year picker is a compact `NsDialog` (All Years default).
- Back from results to tiles restores the tile.

### Search
- Initial focus: on-screen keyboard "A" key (or last cursor key). Result grid reachable with Right from keyboard; Left from first result returns to the nearest keyboard key.
- Voice key opens voice recognition when available; result lands in query and focus moves to results.
- Recent searches are chips above the keyboard; Select re-runs.
- No-result: message plus buttons to Moods and Browse.

### Details
- Initial focus: Play. Left/Right among Play, Watchlist, Watched, Sources. Down to seasons row then episodes.
- Series Play = last opened or next unwatched episode, labelled on the button ("Play S2 E5").
- Season row: Left/Right selects season (Select not required to preview episodes; focus change updates the list after 250 ms debounce **only if** cost is low; otherwise Select).
- Related titles row at the bottom; Back returns to the exact card.

### Watchlist
- Initial focus: first item. Empty: `NsStateMessage` with "Browse movies" focused.
- Remove via long-press, 4 s undo toast that never steals focus; focus moves to the next item (else previous, else Browse button).

### Settings
- Four group tabs on the left or top (decide in design review); Down enters the group's first control. Every control is a focusable row with label, current value and description. Text-entry rows open an `NsDialog` with the on-screen keyboard.
- Initial focus: last visited group; Metadata group first if a metadata failure is recorded (existing behavior).

### Player
Do not change provider interaction behavior (pointer emulation, fullscreen handling). Changes limited to: shared components, 4 s auto-hiding bottom HUD, copy, and consistent focus rings. Existing key map in `docs/REMOTE_NAVIGATION.md` stays authoritative.

## 6. Cross-screen consistency
- Select always activates the focused control; never two actions on one press.
- A destructive action always has undo or a confirm dialog with the safe option focused.
- Nav bar present on all top-level screens, absent on Details and Player.
- The same card never behaves differently by screen (Select opens Details everywhere; Play is a button, not a card press).

## 7. Remote configurations to support
Standard D-pad remote (Back, Home, Menu optional); Google TV remote with Assistant and no Menu key (so every Menu action must have a long-press equivalent); Fire-style and generic Bluetooth remotes sending `DPAD_*` plus `BUTTON_A/B`; keyboard arrows and Enter on emulator. Map `BUTTON_A` to Select, `BUTTON_B` to Back. Not required: touch, mouse (the WebView pointer is emulated by app code).

## 8. Validation checklist
Run on every PR touching `ui/`: tab through every screen using only arrows, Select, Back; record any dead end, lost focus, or wrong restore. Automated checks in section 3 of the QA doc.
