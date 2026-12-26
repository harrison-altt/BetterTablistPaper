# BetterTablistPaper

Native Paper plugin inspired by Better Tablist. Target: Paper 26.3 and Java 25. No client mod required.

## Included
- Animated multi-frame tab header and footer.
- Legacy colors, hex colors, gradients, and #N line breaks.
- Player names with optional LuckPerms prefixes and suffixes.
- Player placeholders: name, rank, world, dimension, health, ping, game mode.
- AFK detection and configurable AFK label.
- Alphabetical player-list ordering.
- Live TPS, MSPT, CPU, memory, online count, uptime, date, and time.
- /tablist reload.

## Install
1. Download the BetterTablistPaper artifact from the repository's Actions build.
2. Put the JAR in the server plugins folder.
3. Start the server and edit plugins/BetterTablistPaper/config.yml.
4. Run /tablist reload.

## Build
Use Java 25 and Gradle: gradle build

Permission: bettertablist.admin (operators by default).
LuckPerms is optional and detected at runtime.
