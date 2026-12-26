# BetterTablistPaper

A native Paper implementation of the Better Tablist feature set, targeting **Paper 26.3** and **Java 25**. It is server-side; players do not need a client mod.

## Feature checklist

- Animated header and footer with any number of frames.
- Legacy ampersand colors, six-digit hex colors, gradient text, and #N line breaks.
- Player name formatting with name, rank, prefix, suffix, primary group, dimension, health, world, ping, gamemode, and display-name tokens.
- AFK detection based on movement, look direction, chat, commands, interactions, and animation; configurable idle threshold, label, and grey styling.
- Player sorting modes: NONE, ALPHABETICAL, and RANK.
- LuckPerms prefixes, suffixes, primary groups, and group-weight sorting.
- Optional FTB-style name format and rank-power sorting through a PlaceholderAPI bridge with configurable placeholder names.
- Live TPS, MSPT, CPU, heap memory, and uptime.
- Optional spark rolling one-minute/five-minute TPS and MSPT 95th-percentile values, including color-coded variants. These are blank if spark is absent rather than displaying invented values.
- Online/max player count, player-specific ping, world/dimension, health, gamemode, date, and time placeholders.
- Configurable balance, formatted-balance, level, star, title, and badge tokens through PlaceholderAPI mappings.
- /tablist reload reloads configuration without restarting.

## Optional integrations and Paper compatibility

- LuckPerms: integrated directly using its runtime API; not a hard dependency.
- spark: reads the spark API service at runtime; not a hard dependency.
- PlaceholderAPI: optional bridge for third-party placeholders and configurable economy/level tokens.
- FTB Ranks, SimpleEconomy, and Better Leveling are Minecraft mods, not Paper plugins, so their mod APIs cannot be loaded into a Paper server. A compatible bridge/expansion must expose their values through PlaceholderAPI; configure the mapping fields in config.yml. FTB name-format and rank-power placeholders are configurable there.

## Install

1. Download the BetterTablistPaper artifact from the repository's GitHub Actions run.
2. Put the JAR in the server's plugins folder.
3. Start Paper once; edit plugins/BetterTablistPaper/config.yml.
4. Run /tablist reload after changing settings.

Permission: bettertablist.admin (operators by default).

## Build

Requires Java 25 and Gradle 9.2.1 or newer:

    gradle clean build

The JAR is created in build/libs/.
