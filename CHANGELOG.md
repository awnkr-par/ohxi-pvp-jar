## [0.27.0] - 2026-12-24

### Fixed
- Make terrain resets scan actual non-air blocks from the world's maximum height instead of relying on heightmap results, which can omit fluids and non-motion-blocking blocks such as cobwebs.

## [0.26.1] - 2026-12-24

### Fixed
- Keep `/tutorial` strictly player-facing; remove all admin-only setup and terrain-reset instructions.

## [0.26.0] - 2026-12-24

### Added
- Add `/tutorial` with player-facing explanations of arena rules, safezone and combat tagging, kits, stats, kill tags, and useful commands.
- Show terrain reset and setup guidance to admins only; no FightBot instructions are included.

## [0.25.0] - 2026-12-20

### Fixed
- Persist Kit Workshop inventory backups in SQLite so players recover their original inventory after reconnects and normal plugin restarts.
- Restore a workshop player's saved inventory before teleporting them back to the arena; clear temporary Creative inventory if no valid backup exists, preventing Creative items from leaking into the arena.
- Preserve normal item and experience drops in non-arena worlds; only arena deaths clear drops and experience.

### Documentation
- Update the README to match the current 0.25.0 feature set and remove obsolete Citizens bot instructions.

## [0.24.0] - 2026-12-20

### Fixed
- Persist a natural-ground height baseline for the 150x150 arena and clear every block above it during manual and timed resets, including blocks missed by change events.
- Stop fluid flow when its destination is inside the enabled safezone.
- Keep the 15x15 safezone excluded from surface clearing and block restoration.

## [0.23.0] - 2026-12-20

### Added
- Add persistent `/mapreset on` and `/mapreset off` controls for the automatic timed arena reset.
- Keep manual `/mapreset` available even while automatic resets are disabled.

## [0.22.0] - 2026-12-20

### Fixed
- Update the configured arena world border and displayed arena size to 150x150 blocks.
- Add `/mapreset baseline` to clear previously remembered block states after admins clean the arena, so later tracked changes restore to the cleaned map.
- Preserve the 15x15 safezone and the 10-minute reset interval.

## [0.21.0] - 2026-12-20

### Fixed
- Track fluid, fire, physics, growth, spread, formation, and falling-entity block changes for the scheduled arena reset, including changes above the surface.
- Enforce combat-tagged players and FightBot server-side bots outside the safezone with a tick-level position guard.
- Preserve the existing safezone and 10-minute reset interval.
