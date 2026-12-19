# OhxiPvP

A custom free-for-all PvP plugin for the Paper Minecraft server.

## Project

- **Minecraft:** Paper 26.2
- **Language:** Java 25
- **Build system:** Gradle
- **Persistence:** SQLite
- **Package:** `com.ohxi.pvp`

## Build

Requires JDK 25 and Gradle 9.1 or newer for Java 25 toolchain support.

```bash
gradle clean build
```

The plugin JAR is generated in `build/libs/`.

## Planned features

- FFA combat and arena rules
- Protected central safezone
- Persistent kills and deaths
- Cosmetic kill-based ranks and chat tags
- Player-created kits, with up to 10 saved kits per player
- Kit editing restricted to the safezone
- Arena restoration every 10 minutes without restarting the server
- Staff permissions separate from cosmetic kill ranks

## Design rules

- Kill ranks are cosmetic only and never grant combat advantages.
- Player statistics and saved kits persist across restarts.
- Arena restoration must not reset player statistics or saved kits.
- The arena is restored to its configured baseline; the safezone remains protected.
