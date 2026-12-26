# BetterTablistPaper

A native Paper plugin remake of Better Tablist 1.8 for Minecraft 26.3. Target runtime: Paper 26.3 and Java 25. Players do not need a client mod.

## Included feature set

- Animated multi-frame header and footer, with separate animation timing.
- Legacy ampersand formatting, six-digit hex colors, two-or-more-stop gradients, alternate hex-gradient tags, and #N line breaks. Hex and formatting codes inside gradients are handled as formatting tokens.
- Optional rotating footer tips with their own interval.
- Player list name formatting for name, rank, rank prefix, LuckPerms prefix/suffix, primary group, dimension, health, world, ping, gamemode, display name, and playtime.
- Configurable dimension symbols and dimension-name placeholders.
- AFK detection from movement, rotation, chat, commands, interactions, and animation, with idle timeout, label, and grey styling.
- Sorting by original order, alphabetical name, LuckPerms group weight, or FTB rank power through a configured bridge placeholder.
- Optional LuckPerms rank/prefix integration, FTB-style name-format integration, and rank-label gradients.
- Server TPS, MSPT, CPU, heap memory, and uptime; spark-backed 1m/5m TPS and MSPT 95th-percentile metrics when spark is installed.
- Online/max player count, per-viewer player name/ping/world/dimension/health/gamemode, date, and time placeholders.
- Optional balance, formatted balance, level, star, title, badge, and XP tokens through configured PlaceholderAPI mappings.
- `/tablist editor` opens an in-game inventory editor. Select Header, Footer, Player Name Format, or Sorting; enter the new value in chat and it is saved immediately. Use `|` between animated header/footer frames and `#N` for line breaks.
- `/tablist reload` reloads the config without restarting.

## Optional integrations on Paper

- LuckPerms: direct runtime integration for prefixes, suffixes, primary groups, and group-weight sorting.
- spark: optional runtime API integration for rolling statistics.
- PlaceholderAPI: optional bridge for FTB Ranks name/rank values and economy/leveling placeholders.
- SimpleEconomy, Better Leveling, and FTB Ranks in the original project are NeoForge/Fabric mods, not Paper plugins. Paper cannot load those mod APIs. To expose their values on Paper, use a compatible bridge/expansion and map its PlaceholderAPI placeholders in config.yml. Without a bridge, those optional values remain empty and the core tab list still works.

## Config

On first startup, edit plugins/BetterTablistPaper/config.yml. Important settings:

- appearance.header / appearance.footer: one entry per animation frame.
- appearance.update-interval-ticks: how often placeholders refresh.
- appearance.animation-interval: number of refresh cycles between animation frames.
- appearance.footer-tips / appearance.tip-interval-seconds: rotating tips beneath the footer.
- appearance.name-formatting-provider: NONE, LP, or FTB.
- sorting.sort-mode: NONE, ALPHABETICAL, or RANK.
- players.afk: AFK detection options.
- rank-gradients: map lowercase group/rank IDs to two gradient color stops.
- integrations.ftb and integrations.placeholders: bridge placeholder mappings.

## Placeholders

Header/footer tokens: #SERVERNAME, #PLAYERNAME, #PLAYERCOUNT, #MAXPLAYERS, #PING, #RANK, #AFK, #WORLD, #DIMENSION, #HEALTH, #GAMEMODE, #TPS, #CTPS, #MSPT, #CMSPT, #CPU, #CCPU, #MEMORY, #UPTIME, #DATE, #TIME, #TPS_1M, #TPS_5M, #CTPS_1M, #CTPS_5M, #MSPT_P95, and #CMSPT_P95.

Player-name tokens: {name}, {rank}, {rank_prefix}, {prefix}, {suffix}, {primary_group}, {dimension}, {health}, {world}, {ping}, {gamemode}, {display_name}, and {playtime}.

Optional integration tokens: {balance}, {balance_formatted}, {level}, {star}, {title}, {badge}, and {xp}. Map these in config.yml to placeholders from an installed PlaceholderAPI expansion.

## Install

1. Build the project or download the BetterTablistPaper artifact from a successful GitHub Actions build.
2. Put the JAR in the server plugins folder.
3. Start Paper once and edit plugins/BetterTablistPaper/config.yml.
4. Run `/tablist editor` in-game to edit the header, footer, player-name format, and sorting without touching files. Or edit `config.yml` and run `/tablist reload`.

Commands: `/tablist editor` and `/tablist reload`.

Permission: `bettertablist.admin` (operators by default).

## Build

Requires Java 25 and Gradle 9.2.1 or newer. Run:

    gradle clean build

The plugin JAR is written to build/libs/.
