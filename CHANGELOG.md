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

## [0.20.0] - 2026-12-20

### Removed
- Remove the incomplete Citizens-based `/bot` feature and all bot AI classes.
- Remove Citizens as a required runtime dependency; bot functionality is delegated to Paper Fight Bot.

## [0.19.0] - 2026-12-20

### Added
- Reintroduce `/bot` as a Citizens-backed player NPC system (Citizens is a required dependency).
- Spawn up to 10 player NPCs with a snapshot of the spawning player's inventory, armor, and offhand.
- Add nearest-player targeting, Citizens navigation, weapon selection, melee attacks, bot death cleanup, and timed respawning.
- Add `/bot spawn [name]`, `/bot list`, `/bot remove <id|name|all>`, and `/bot info`.
- Recognize mace and spear item types when selecting combat equipment; advanced elytra flight and dive attacks remain future work.

## [0.18.0] - 2026-12-20

### Removed
- Remove the built-in zombie bot feature, including `/bot` commands, bot AI, and bot entity lifecycle handling.

## [0.17.0] - 2026-12-19

### Added
- Add up to 10 built-in arena combat bots with configurable names using /bot spawn [name].
- Bots pursue and melee-attack arena players, wear iron armor and swords, take damage, and respawn after being defeated.
- Add /bot list, /bot remove <name|all>, and safezone-aware targeting and damage protection.
- Remove bot entities cleanly when the plugin is disabled.

## [0.16.0] - 2026-12-19

### Changed
- Force players to Survival mode when joining the arena, using /arena, or respawning in the arena.
- Include the 15x15 safezone (X/Z -7 through +7) centered on the origin.

## [0.15.0] - 2026-12-19

### Changed
- Expand the safezone to 15x15 blocks, covering X/Z coordinates -7 through +7 around the origin.
- Update safezone size shown by /ohxi info and /ohxi setup.

## [0.14.0] - 2026-12-19

### Added
- Force the configured arena world's global spawn to X=0, Z=0 (centered at 0.5, 0.5) on plugin startup and respawn.
- Teleport every joining player to the arena spawn, regardless of their previous logout location.
- Clear player death drops and dropped experience so PvP deaths do not create item/XP entities.

## [0.13.0] - 2026-12-19

### Changed
- Expand the central safezone from 5x5 to 7x7 blocks (coordinates -3 through 3 on X and Z).
- Update safezone size shown by /ohxi info and /ohxi setup.

## [0.12.0] - 2026-12-19

### Added
- Apply a configurable 10-second combat tag after successful arena PvP damage.
- Prevent combat-tagged players from entering the safezone until their tag expires, with a brief remaining-time warning.
- Clear combat tags when players die or disconnect.

# Changelog

## [0.11.0] - 2026-12-19

### Fixed
- Keep the 5x5 safezone permanently excluded from scheduled and manual arena block resets, even while safezone protection is disabled with /unset.
- Log how many safezone blocks were skipped during a reset.


## [0.10.0] - 2026-12-19

### Added
- Add /tag grant <player> <tag> for admins to permanently unlock cosmetic tags without changing kill totals.
- Add /mapreset for admins to immediately restore tracked arena block changes.

### Fixed
- Route /ohxi explicitly so /ohxi info, /ohxi setup, and /ohxi unset use their own handler.
- Make /unset and /ohxi unset share the same safezone-disable logic.
- Make /arena load the configured arena world when it is not currently loaded and report teleport failures clearly.


## [0.9.0] - 2026-12-19

### Added
- Restore arena blocks changed by players and explosions on a configurable 10-minute schedule.
- Preserve each block's original state, including block data and container contents, during the reset interval.
- Keep player statistics and saved kits untouched by arena resets.


## [0.8.0] - 2026-12-19

### Added
- Add /arena for players to teleport to the configured arena world's spawn.
- Add `/unset` as a standalone admin command; `/ohxi unset` remains supported.
- Prevent TNT and other entity/block explosions from destroying blocks in the protected safezone.
- Register /arena with the default player command permission.

## [0.7.0] - 2026-12-19

### Security
- Validate player-created kits before saving and again before equipping them.
- Strip custom attribute modifiers, over-level or incompatible enchantments, and forbidden utility items.
- Sanitize existing saved kits on first load and write the cleaned kit back to SQLite.
- Validate inventory section sizes before restoring a saved kit.

### Added
- `/ohxi unset` temporarily disables safezone protection so admins can build in the center.
- `/ohxi setup` re-enables safezone protection.
- Safezone protection state is saved in `config.yml` and persists across restarts.
- `/ohxi info` reports whether safezone protection is enabled.

### Changed
- Release workflow now publishes only when a version tag (`v*`) is pushed, avoiding repeated releases on every commit to `main`.
- Version bumped to 0.7.0.

## [0.6.0] - 2026-12-19

### Changed
- Kit names entered in the save prompt now preserve capitalization and may contain spaces (up to 24 characters).
- Kit create, load, and delete commands accept names containing spaces.
- Return to Arena teleports players to the configured arena world's actual spawn location rather than hardcoded coordinates.
- Confirmed private workshops use the flat world generator (superflat).
- Version bumped to 0.6.0.

## [0.5.0] - 2026-12-19

### Added
- Each player receives a separate temporary Kit Workshop world.
- Players can freely place and break blocks and use the full Creative inventory, including crafting and workstation blocks.
- Private workshop worlds are deleted when players return to the arena or disconnect.
- Abandoned temporary workshop worlds are cleaned up on server startup.
- Kit GUI now has enough slots to display all 10 saved kits.

### Changed
- Workshop entry, exit, and cleanup are isolated per player; one player's building cannot affect another player's workshop.
- Workshop worlds are temporary and reset after each visit; saved kits remain in SQLite.
- Version bumped to 0.5.0.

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
