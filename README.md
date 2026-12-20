# OhxiPvP

A custom free-for-all PvP plugin for Paper 26.2.

## Current version: 0.18.0

### Features
- Arena setup, world border, and a central 15x15 safezone centered at (0, 0).
- Safezone protection for PvP, block placement/breaking, interaction, and explosions.
- Players always join, respawn, and return to the arena at the origin in Survival mode.
- Combat tagging prevents players from entering the safezone while tagged.
- Arena block changes are tracked and restored every 10 minutes; admins can run `/mapreset`.
- SQLite-backed kills, deaths, cosmetic kill tags, and player-created kits.
- Private temporary Creative kit workshops; up to 10 saved kits per player.
- No built-in bot/NPC feature is included.

## Commands

| Command | Description |
|---|---|
| `/ohxi info` | Show arena configuration |
| `/ohxi setup` | Configure the current world (admin) |
| `/ohxi unset` or `/unset` | Temporarily disable safezone protection (admin) |
| `/arena` | Return to arena spawn |
| `/stats [player]` | Show kills and deaths |
| `/tag list`, `/tag use <name>`, `/tag off` | Manage cosmetic kill tags |
| `/tag grant <player> <tag>` | Unlock a tag (admin) |
| `/kit` | Open the kit manager |
| `/mapreset` | Restore tracked arena block changes (admin) |

## Build

Requires JDK 25 and Gradle 9.1 or newer.

```bash
gradle clean build
```

The plugin JAR is generated at `build/libs/OhxiPvP-0.18.0.jar`.

## Data

Player statistics and saved kits are stored in `plugins/OhxiPvP/players.db`. Back up this database before removing the plugin or changing server installations.
