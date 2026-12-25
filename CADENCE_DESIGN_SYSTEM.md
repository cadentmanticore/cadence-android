# Design system

**Reference images: none were supplied to this environment.** Nothing here is derived from them. The visual language continues the existing Cadence 2.0 "Liquid Silver" design.

## Principles
Silver gradient backdrops, frosted surfaces, near-black "ink" feature cards, rounded geometry, few buttons, readable contrast before effect.

## Android tokens (`settings/Themes.kt`, `ui/Design.kt`)
`bg1..bg3`, `surface`, `text`, `muted`, `accent`, `onAccent`, `ink`; materials Frost, Clear, Solid, Metal, Ceramic; surface kinds Panel, Bar, Chip, Feature. Type, corner, spacing, navigation style, motion speed and intensity are user settings. Real backdrop blur needs Android 12+; older versions use a denser fill.

## Web tokens (`src/app/globals.css`)
`.glass`, `.ink`, `.btn`, `.btn-ink`, `.input`, `.row`, `.tag`. Honors reduced-motion and reduced-transparency; visible focus rings; 16px inputs; 40px touch targets.

## Screen map
App tabs: Home, Search (with Sources and **Settings** buttons in its header), Library, Settings. Pushed: Now Playing, Queue, Lyrics, Equalizer, Collection, Stats, Cleanup, theme gallery and editor, appearance studios, Gesture editor and catalogue, Listening Modes, Quick Settings tiles, Action widgets, Widget studio, Notifications, Ambient, Sources, Server, Privacy, Storage, Backup, Account, Feature Explorer, About, Advanced.
Web: Home, Features, Gestures, Account, Owner Headquarters (Overview, Files, Git, Builds, Users, Devices, Platform, Audit).

Not designed yet: Listen Together, music recognition, tablet two-pane layouts, TV.

## Navigation
Bottom bar on phones. States: every list has an empty state; web panels have loading and error states.
