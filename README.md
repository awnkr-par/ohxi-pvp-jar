# OhxiPvP

A custom free-for-all PvP plugin for Paper 26.2.

## Current version: 0.2.0

### Implemented
- `/ohxi info` displays the arena configuration.
- `/ohxi setup` configures the world where the command is run.
- Sets a 100x100 world border centered on block (0, 0).
- Sets the world spawn in the center safezone.
- Protects the central 5x5 square (X and Z coordinates -2 through 2) from PvP damage, block placement, block breaking, and interaction.
- Sends players who respawn in the arena world back to the center safezone.

## Build

Requires JDK 25 and Gradle 9.1 or newer.

```bash
gradle clean build
```

The plugin JAR is generated in `build/libs/OhxiPvP-0.2.0.jar`.

## Planned next milestones
- Persistent kills and deaths (SQLite)
- Cosmetic kill-based ranks and chat tags
- Player-created kits, up to 10 per player
- Kit editing restricted to the safezone
- Timed arena restoration every 10 minutes
- Staff permissions separate from cosmetic kill ranks

## Design rules
- Kill ranks are cosmetic only and never grant combat advantages.
- Player statistics and saved kits persist across restarts.
- Arena restoration must not reset player statistics or saved kits.
