# Changelog

## [0.4.0] - 2026-12-19

### Added
- /kit opens an interactive kit manager GUI.
- Enter Kit Workshop button creates/opens a separate flat workshop world.
- Workshop players receive Creative mode and can place blocks, but cannot break blocks.
- PvP and mob spawning are disabled in the workshop.
- Save Current Kit button prompts for a name and snapshots inventory, armor, and offhand.
- Return to Arena button restores the player's pre-workshop inventory.
- Saved kits appear as clickable buttons in the GUI.
- Workshop inventory is restored on normal disconnect.

### Changed
- Kit creation and deletion now require the Kit Workshop instead of the arena safezone.
- Version bumped to 0.4.0.

## [0.3.0] - 2026-12-19

### Added
- SQLite-backed persistent player kills and deaths (arena world only).
- Cosmetic kill tags with eight unlock tiers.
- Tag selection and tab-list display.
- Player-created kits with a maximum of 10 per player.
- Kit save, load, list, and delete commands.
- Kit snapshots preserve storage inventory, armor, and offhand.
- SQLite JDBC runtime bundled into the plugin JAR.

### Changed
- Safezone protection recognizes player-fired projectiles.
