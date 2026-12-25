# OhxiPvP

A custom free-for-all PvP plugin for Paper 26.2.

## Current version: 0.27.0

### Features
- 150x150 arena world border with a central 15x15 safezone.
- Safezone protection for PvP, block placement/breaking, interactions, explosions, and incoming fluid flow.
- Players join and respawn at the arena spawn in Survival mode.
- Combat tagging prevents players from entering the safezone while tagged, including server-side NPC players.
- Arena reset tracks block changes and scans actual non-air blocks above the saved ground baseline every 10 minutes, including fluids and cobwebs that heightmaps may omit.
- Admin controls for automatic resets, manual resets, and recapturing the arena surface baseline.
- SQLite-backed kills, deaths, cosmetic kill tags, and player-created kits.
- Private temporary Creative kit workshops; up to 10 saved kits per player.
- Workshop inventory backups survive normal plugin restarts and reconnects.

## Commands

| Command | Description |
|---|---|
| `/tutorial` | Explain gameplay, safezone rules, kits, stats, and cosmetic tags. |
| `/ohxi info` | Show arena configuration |
| `/ohxi setup` | Configure the current world (admin) |
| `/ohxi unset` or `/unset` | Temporarily disable safezone protection (admin) |
| `/arena` | Return to arena spawn |
| `/stats [player]` | Show kills and deaths |
| `/tag list`, `/tag use <name>`, `/tag off` | Manage cosmetic kill tags |
| `/tag grant <player> <tag>` | Unlock a tag (admin) |
| `/kit` | Open the kit manager |
| `/kit list` | List saved kits |
| `/kit create <name>`, `/kit load <name>`, `/kit delete <name>` | Manage kits; create/delete in the Kit Workshop |
| `/mapreset` | Manually reset the arena (admin) |
| `/mapreset on` / `/mapreset off` | Enable or disable automatic resets (admin) |
| `/mapreset baseline` | Capture the current arena ground as the reset baseline (admin) |

## Build

Requires JDK 25 and Gradle 9.1 or newer.

```bash
gradle clean build
```

The plugin JAR is generated at `build/libs/OhxiPvP-0.27.0.jar`.

## Data

Player statistics, saved kits, and workshop recovery backups are stored in `plugins/OhxiPvP/players.db`. Back up this database before removing the plugin or changing server installations.
