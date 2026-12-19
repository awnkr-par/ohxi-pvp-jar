# OhxiPvP

A custom free-for-all PvP plugin for Paper 26.2.

## Current version: 0.7.0

### Implemented
- `/ohxi info` displays the arena configuration.
- `/ohxi setup` configures the world where the command is run.
- Sets a 100x100 world border centered on block (0, 0).
- Sets the world spawn in the center safezone.
- Protects the central 5x5 square (X and Z coordinates -2 through 2) from PvP damage, block placement, block breaking, and interaction.
- Cancels player melee and player-fired projectile damage when either player is in the safezone.
- Sends players who respawn in the arena world back to the center safezone.
- Persistent kills and deaths stored in SQLite (arena world only).
- `/stats [player]` displays kills, deaths, and the highest unlocked kill rank (online players only).
- Eight cosmetic kill tags: Rookie, Fighter, Slayer, Elite, Veteran, Champion, Legend, and Godlike.
- `/tag list`, `/tag use <name>`, and `/tag off` manage tags. Equipped tags appear in the player list.
- `/kit` opens the interactive kit manager GUI.
- Enter a private, temporary Kit Workshop from the GUI. Each player gets an isolated flat world, Creative inventory, and can freely place/break blocks and use crafting stations; PvP and mob spawning are disabled.
- The Save Current Kit GUI button prompts for a custom kit name (including spaces) and saves the current inventory, armor, and offhand. Up to 10 kits are shown in the GUI.
- Kit contents are validated on save and load: unsafe utility items, incompatible/over-level enchantments, and custom attribute modifiers are removed. Older saved kits are cleaned when loaded.
- Return to Arena restores the inventory held before entering the workshop, teleports to the configured arena spawn, and deletes that temporary world. Disconnecting also schedules cleanup; abandoned workshop worlds are removed on next startup.
- `/kit list`, `/kit load <name>`, `/kit create <name>`, and `/kit delete <name>` remain available; create/delete require the workshop.
- Maximum of 10 saved kits per player. Re-saving an existing name replaces it.
- Player stats, selected tags, and kits persist across restarts.

## Commands

| Command | Description |
|---|---|
| `/ohxi info` | Show arena configuration |
| `/ohxi setup` | Configure the current world (admin) |
| `/stats [player]` | Show kills, deaths, and kill rank |
| `/tag list` | Show unlocked and locked tags |
| `/tag use <name>` | Equip an unlocked tag |
| `/tag off` | Hide your tag |
| `/kit create <name>` | Save your current inventory in your private workshop |
| `/kit load <name>` | Equip a saved kit |
| `/kit list` | List your saved kits |
| `/kit delete <name>` | Delete a saved kit in your private workshop |

## Kill tag unlocks

| Tag | Total kills |
|---|---:|
| Rookie | 0 |
| Fighter | 10 |
| Slayer | 25 |
| Elite | 50 |
| Veteran | 100 |
| Champion | 250 |
| Legend | 500 |
| Godlike | 1,000 |

Tags are cosmetic only. They do not grant gameplay advantages.

## Build

Requires JDK 25 and Gradle 9.1 or newer.

```bash
gradle clean build
```

The plugin JAR is generated at `build/libs/OhxiPvP-0.7.0.jar`.

## Planned next milestones
- Timed arena restoration every 10 minutes.
- Staff roles and permissions separate from cosmetic kill ranks.
- More complete arena generation and reset tooling.

## Data and safety notes
- Player statistics and saved kits are stored in `plugins/OhxiPvP/players.db`.
- Back up that database before replacing or removing the plugin.
- Kit creation and deletion commands are restricted to the private Kit Workshop. Kit names may contain spaces.
- Loading a kit replaces the player's current inventory.
