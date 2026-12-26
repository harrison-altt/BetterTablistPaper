package com.harrisonaltt.bettertablist;

import net.kyori.adventure.text.Component;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.event.inventory.InventoryClickEvent;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.lang.management.ManagementFactory;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BetterTablistPlugin extends JavaPlugin implements Listener {
    private static final Pattern HEX = Pattern.compile("&#([A-Fa-f0-9]{6})");
    private static final Pattern HEX_TAG = Pattern.compile("<#([A-Fa-f0-9]{6})>");
    private static final Pattern GRADIENT = Pattern.compile("<gradient:((?:#[A-Fa-f0-9]{6}:)+#[A-Fa-f0-9]{6})>(.*?)</gradient>", Pattern.DOTALL);
    private static final Pattern TAG_GRADIENT = Pattern.compile("<#([A-Fa-f0-9]{6})>(.*?)</#([A-Fa-f0-9]{6})>", Pattern.DOTALL);
    private static final DecimalFormat DECIMAL = new DecimalFormat("0.0");
    private final Map<UUID, Long> activity = new ConcurrentHashMap<>();
    private final Map<UUID, String> pendingEdits = new ConcurrentHashMap<>();
    private static final String EDITOR_TITLE = "Better Tablist Editor";
    private BukkitTask updater;
    private long started;
    private int headerFrame, footerFrame, tipFrame, animationCounter;
    private long tipElapsedTicks;

    @Override public void onEnable() {
        saveDefaultConfig();
        started = System.currentTimeMillis();
        Bukkit.getPluginManager().registerEvents(this, this);
        startUpdater();
        getLogger().info("BetterTablistPaper enabled.");
    }

    @Override public void onDisable() {
        if (updater != null) updater.cancel();
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
            p.playerListName(Component.text(p.getName()));
        }
    }

    private void startUpdater() {
        if (updater != null) updater.cancel();
        long period = Math.max(1, getConfig().getLong("appearance.update-interval-ticks", 20));
        updater = Bukkit.getScheduler().runTaskTimer(this, this::updateAll, 1L, period);
    }

    private void updateAll() {
        List<String> headers = getConfig().getStringList("appearance.header");
        List<String> footers = getConfig().getStringList("appearance.footer");
        List<String> tips = getConfig().getStringList("appearance.footer-tips");
        long updateTicks = Math.max(1, getConfig().getLong("appearance.update-interval-ticks", 20));
        if (!tips.isEmpty()) {
            tipElapsedTicks += updateTicks;
            long tipInterval = Math.max(1, getConfig().getLong("appearance.tip-interval-seconds", 15)) * 20L;
            if (tipElapsedTicks >= tipInterval) {
                tipElapsedTicks %= tipInterval;
                tipFrame = (tipFrame + 1) % tips.size();
            }
        }
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        String sort = getConfig().getString("sorting.sort-mode", "RANK").toUpperCase(Locale.ROOT);
        if (sort.equals("ALPHABETICAL")) {
            players.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        } else if (sort.equals("RANK")) {
            players.sort(Comparator.comparingInt(this::rankWeight).reversed()
                    .thenComparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        }
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            String h = headers.isEmpty() ? "" : headers.get(headerFrame % headers.size());
            String f = footers.isEmpty() ? "" : footers.get(footerFrame % footers.size());
            if (!tips.isEmpty()) f += "#N" + tips.get(tipFrame % tips.size());
            p.sendPlayerListHeaderAndFooter(render(h, p), render(f, p));
            p.playerListName(LegacyComponentSerializer.legacySection().deserialize(color(playerName(p))));
            p.setPlayerListOrder(i + 1);
        }
        int animationInterval = Math.max(1, getConfig().getInt("appearance.animation-interval", 1));
        if (++animationCounter >= animationInterval) {
            animationCounter = 0;
            if (!headers.isEmpty()) headerFrame = (headerFrame + 1) % headers.size();
            if (!footers.isEmpty()) footerFrame = (footerFrame + 1) % footers.size();
        }
    }

    private int rankWeight(Player p) {
        if (getConfig().getString("appearance.name-formatting-provider", "LP").equalsIgnoreCase("FTB")) {
            try {
                String value = papi(p, getConfig().getString("integrations.ftb.rank-power-placeholder", "%ftbranks_rank_power%"));
                return Integer.parseInt(value.replaceAll("[^0-9-]", ""));
            } catch (NumberFormatException ignored) { return 0; }
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) return 0;
        try {
            Class<?> provider = Class.forName("net.luckperms.api.LuckPermsProvider");
            Object api = provider.getMethod("get").invoke(null);
            Object users = api.getClass().getMethod("getUserManager").invoke(api);
            Object user = users.getClass().getMethod("getUser", UUID.class).invoke(users, p.getUniqueId());
            if (user == null) return 0;
            String groupName = String.valueOf(user.getClass().getMethod("getPrimaryGroup").invoke(user));
            Object groups = api.getClass().getMethod("getGroupManager").invoke(api);
            Object group = groups.getClass().getMethod("getGroup", String.class).invoke(groups, groupName);
            if (group == null) return 0;
            Object weight = group.getClass().getMethod("getWeight").invoke(group);
            return ((Number) weight.getClass().getMethod("orElse", int.class).invoke(weight, 0)).intValue();
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return 0;
        }
    }

    private String playerName(Player p) {
        String format = getConfig().getString("appearance.display-name-format", "{name}");
        String prefix = "", suffix = "";
        if (Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            try {
                Class<?> provider = Class.forName("net.luckperms.api.LuckPermsProvider");
                Object api = provider.getMethod("get").invoke(null);
                Object manager = api.getClass().getMethod("getUserManager").invoke(api);
                Object user = manager.getClass().getMethod("getUser", UUID.class).invoke(manager, p.getUniqueId());
                if (user != null) {
                    Object cached = user.getClass().getMethod("getCachedData").invoke(user);
                    Object meta = cached.getClass().getMethod("getMetaData").invoke(cached);
                    Object pre = meta.getClass().getMethod("getPrefix").invoke(meta);
                    Object suf = meta.getClass().getMethod("getSuffix").invoke(meta);
                    prefix = pre == null ? "" : pre.toString();
                    suffix = suf == null ? "" : suf.toString();
                }
            } catch (ReflectiveOperationException ignored) { }
        }
        String primaryGroup = "";
        if (Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            try {
                Class<?> provider = Class.forName("net.luckperms.api.LuckPermsProvider");
                Object api = provider.getMethod("get").invoke(null);
                Object users = api.getClass().getMethod("getUserManager").invoke(api);
                Object user = users.getClass().getMethod("getUser", UUID.class).invoke(users, p.getUniqueId());
                if (user != null) primaryGroup = String.valueOf(user.getClass().getMethod("getPrimaryGroup").invoke(user));
            } catch (ReflectiveOperationException ignored) { }
        }
        String rank = primaryGroup.isBlank() ? ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&', prefix)) : primaryGroup;
        String ftbRankPrefix = papi(p, getConfig().getString("integrations.ftb.rank-prefix-placeholder", "%ftbranks_rank_prefix%"));
        if (ftbRankPrefix.equals("%ftbranks_rank_prefix%")) ftbRankPrefix = "";
        String rankPrefix = prefix.isBlank() ? ftbRankPrefix : prefix;
        String result = format.replace("{name}", p.getName()).replace("{prefix}", prefix)
                .replace("{rank_prefix}", rankPrefix).replace("{suffix}", suffix).replace("{rank}", rank)
                .replace("{primary_group}", primaryGroup).replace("{display_name}", p.getDisplayName())
                .replace("{world}", p.getWorld().getName()).replace("{dimension}", dimension(p.getWorld()))
                .replace("{health}", DECIMAL.format(p.getHealth())).replace("{ping}", String.valueOf(p.getPing()))
                .replace("{gamemode}", p.getGameMode().name())
                .replace("{playtime}", (p.getStatistic(org.bukkit.Statistic.PLAY_ONE_MINUTE) / 72000) + "h");
        String providerMode = getConfig().getString("appearance.name-formatting-provider", "LP").toUpperCase(Locale.ROOT);
        if (providerMode.equals("FTB")) {
            String ftbFormat = papi(p, getConfig().getString("integrations.ftb.name-format-placeholder", "%ftbranks_name_format%"));
            if (!ftbFormat.isBlank() && !ftbFormat.equals("%ftbranks_name_format%")) {
                result = ftbFormat.replace("{display_name}", p.getDisplayName())
                        .replace("{name}", p.getName()).replace("{world}", p.getWorld().getName())
                        .replace("{dimension}", dimension(p.getWorld())).replace("{health}", DECIMAL.format(p.getHealth()))
                        .replace("{ping}", String.valueOf(p.getPing())).replace("{gamemode}", p.getGameMode().name())
                        .replace("{rank}", rankName(p)).replace("{rank_prefix}", ftbRankPrefix)
                        .replace("{prefix}", "").replace("{suffix}", "").replace("{primary_group}", "")
                        .replace("{playtime}", (p.getStatistic(org.bukkit.Statistic.PLAY_ONE_MINUTE) / 72000) + "h");
            }
        } else if (providerMode.equals("NONE")) {
            result = format.replace("{name}", p.getName()).replace("{display_name}", p.getDisplayName())
                    .replace("{prefix}", "").replace("{rank_prefix}", "").replace("{suffix}", "").replace("{rank}", "").replace("{primary_group}", "")
                    .replace("{world}", p.getWorld().getName()).replace("{dimension}", dimension(p.getWorld()))
                    .replace("{health}", DECIMAL.format(p.getHealth())).replace("{ping}", String.valueOf(p.getPing()))
                    .replace("{gamemode}", p.getGameMode().name())
                    .replace("{playtime}", (p.getStatistic(org.bukkit.Statistic.PLAY_ONE_MINUTE) / 72000) + "h");
        }
        boolean afk = isAfk(p);
        result = result.replace("#AFK", afk ? getConfig().getString("players.afk.label", "[AFK]") : "");
        if (afk && getConfig().getBoolean("players.afk.grey-out", true)) result = "&7" + result;
        return papi(p, applyRankGradient(p, result, prefix));
    }

    private String applyRankGradient(Player player, String formattedName, String prefix) {
        String rankId = primaryGroup(player);
        if (getConfig().getString("appearance.name-formatting-provider", "LP").equalsIgnoreCase("FTB")) {
            rankId = rankName(player);
        }
        if (rankId == null || rankId.isBlank()) return formattedName;
        List<String> stops = getConfig().getStringList("rank-gradients." + rankId.toLowerCase(Locale.ROOT));
        if (stops.size() < 2) return formattedName;
        String label = prefix == null || prefix.isBlank() ? rankId : prefix;
        if (!formattedName.contains(label)) return formattedName;
        String gradient = "<gradient:" + stops.get(0) + ":" + stops.get(1) + ">" + label + "</gradient>";
        return formattedName.replace(label, gradient);
    }

    private Component render(String input, Player p) {
        String s = input.replace("#SERVERNAME", getConfig().getString("appearance.server-name", "Server"))
                .replace("#PLAYERCOUNT", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("#MAXPLAYERS", String.valueOf(Bukkit.getMaxPlayers()))
                .replace("#UPTIME", uptime()).replace("#DATE", new SimpleDateFormat(getConfig().getString("format.date-pattern", "MM/dd/yyyy")).format(new Date()))
                .replace("#TIME", new SimpleDateFormat(getConfig().getString("format.time-pattern", "hh:mm a")).format(new Date()));
        if (p != null) s = s.replace("#PLAYERNAME", p.getName()).replace("#PING", String.valueOf(p.getPing()))
                .replace("#WORLD", p.getWorld().getName()).replace("#DIMENSION", dimensionSymbol(p.getWorld()))
                .replace("#HEALTH", DECIMAL.format(p.getHealth())).replace("#GAMEMODE", p.getGameMode().name())
                .replace("#RANK", rankName(p)).replace("#AFK", isAfk(p) ? getConfig().getString("players.afk.label", "[AFK]") : "");
        double tps = 20, mspt = 0, tps1m = 20, tps5m = 20, mspt95 = 0;
        try { tps = Math.min(20, Bukkit.getTPS()[0]); mspt = Bukkit.getAverageTickTime(); } catch (Throwable ignored) { }
        tps1m = tps;
        tps5m = tps;
        double[] spark = sparkStats();
        String sparkTps1m = "", sparkTps5m = "", sparkMspt95 = "";
        if (spark != null) {
            tps1m = spark[0]; tps5m = spark[1]; mspt95 = spark[2];
            sparkTps1m = DECIMAL.format(tps1m); sparkTps5m = DECIMAL.format(tps5m);
            sparkMspt95 = DECIMAL.format(mspt95);
        }
        Runtime rt = Runtime.getRuntime();
        double cpu = 0;
        try {
            var bean = ManagementFactory.getOperatingSystemMXBean();
            if (bean instanceof com.sun.management.OperatingSystemMXBean ext) cpu = Math.max(0, ext.getCpuLoad() * 100);
        } catch (Throwable ignored) { }
        long used = rt.totalMemory() - rt.freeMemory();
        s = s.replace("#TPS_1M", sparkTps1m).replace("#TPS_5M", sparkTps5m)
                .replace("#CTPS_1M", spark == null ? "" : (tps1m >= 18 ? "&a" : tps1m >= 15 ? "&e" : "&c") + sparkTps1m)
                .replace("#CTPS_5M", spark == null ? "" : (tps5m >= 18 ? "&a" : tps5m >= 15 ? "&e" : "&c") + sparkTps5m)
                .replace("#MSPT_P95", sparkMspt95)
                .replace("#CMSPT_P95", spark == null ? "" : (mspt95 <= 40 ? "&a" : mspt95 <= 50 ? "&e" : "&c") + sparkMspt95)
                .replace("#TPS", DECIMAL.format(tps)).replace("#CTPS", (tps >= 18 ? "&a" : tps >= 15 ? "&e" : "&c") + DECIMAL.format(tps))
                .replace("#MSPT", DECIMAL.format(mspt)).replace("#CMSPT", (mspt <= 40 ? "&a" : mspt <= 50 ? "&e" : "&c") + DECIMAL.format(mspt))
                .replace("#CPU", DECIMAL.format(cpu)).replace("#CCPU", (cpu < 75 ? "&a" : cpu < 90 ? "&e" : "&c") + DECIMAL.format(cpu))
                .replace("#MEMORY", String.format(Locale.US, "%.0f MB", used / 1048576.0))
                .replace("#N", "\\n");
        s = s.replace("{balance}", getConfig().getString("integrations.placeholders.balance", ""))
                .replace("{balance_formatted}", getConfig().getString("integrations.placeholders.balance-formatted", ""))
                .replace("{level}", getConfig().getString("integrations.placeholders.level", ""))
                .replace("{star}", getConfig().getString("integrations.placeholders.star", ""))
                .replace("{title}", getConfig().getString("integrations.placeholders.title", ""))
                .replace("{badge}", getConfig().getString("integrations.placeholders.badge", ""))
                .replace("{xp}", getConfig().getString("integrations.placeholders.xp", ""));
        return LegacyComponentSerializer.legacySection().deserialize(color(papi(p, s)));
    }


    private double[] sparkStats() {
        if (!getConfig().getBoolean("performance.use-spark-if-installed", true)
                || !Bukkit.getPluginManager().isPluginEnabled("spark")) return null;
        try {
            Class<?> sparkClass = Class.forName("me.lucko.spark.api.Spark");
            Object registration = Bukkit.getServicesManager().getRegistration(sparkClass);
            if (registration == null) return null;
            Object spark = registration.getClass().getMethod("getProvider").invoke(registration);
            Class<?> tpsWindow = Class.forName("me.lucko.spark.api.statistic.StatisticWindow$TicksPerSecond");
            Object oneMinute = tpsWindow.getField("MINUTES_1").get(null);
            Object fiveMinutes = tpsWindow.getField("MINUTES_5").get(null);
            Class<?> windowBase = Class.forName("me.lucko.spark.api.statistic.StatisticWindow");
            Class<?> doubleStatistic = Class.forName("me.lucko.spark.api.statistic.types.DoubleStatistic");
            Class<?> genericStatistic = Class.forName("me.lucko.spark.api.statistic.types.GenericStatistic");
            Class<?> averageInfo = Class.forName("me.lucko.spark.api.statistic.misc.DoubleAverageInfo");
            Object tpsStatistic = sparkClass.getMethod("tps").invoke(spark);
            double one = 20, five = 20, p95 = 0;
            if (tpsStatistic != null) {
                one = ((Number) doubleStatistic.getMethod("poll", windowBase).invoke(tpsStatistic, oneMinute)).doubleValue();
                five = ((Number) doubleStatistic.getMethod("poll", windowBase).invoke(tpsStatistic, fiveMinutes)).doubleValue();
            }
            Class<?> msptWindow = Class.forName("me.lucko.spark.api.statistic.StatisticWindow$MillisPerTick");
            Object minute = msptWindow.getField("MINUTES_1").get(null);
            Object msptStatistic = sparkClass.getMethod("mspt").invoke(spark);
            if (msptStatistic != null) {
                Object average = genericStatistic.getMethod("poll", windowBase).invoke(msptStatistic, minute);
                p95 = ((Number) averageInfo.getMethod("percentile95th").invoke(average)).doubleValue();
            }
            return new double[]{one, five, p95};
        } catch (Throwable ignored) {
            return null;
        }
    }

    private String rankName(Player player) {
        String mode = getConfig().getString("appearance.name-formatting-provider", "LP");
        if (mode.equalsIgnoreCase("FTB")) {
            String configured = getConfig().getString("integrations.ftb.rank-name-placeholder", "%ftbranks_rank%");
            String value = papi(player, configured);
            return value.equals(configured) ? "" : value;
        }
        return primaryGroup(player);
    }

    private String primaryGroup(Player player) {
        if (!Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) return "";
        try {
            Class<?> provider = Class.forName("net.luckperms.api.LuckPermsProvider");
            Object api = provider.getMethod("get").invoke(null);
            Object users = api.getClass().getMethod("getUserManager").invoke(api);
            Object user = users.getClass().getMethod("getUser", UUID.class).invoke(users, player.getUniqueId());
            return user == null ? "" : String.valueOf(user.getClass().getMethod("getPrimaryGroup").invoke(user));
        } catch (ReflectiveOperationException ignored) { return ""; }
    }

    private void markActive(Player player) { activity.put(player.getUniqueId(), System.currentTimeMillis()); }
    @EventHandler public void onChat(AsyncChatEvent e) {
        Player player = e.getPlayer();
        markActive(player);
        String path = pendingEdits.remove(player.getUniqueId());
        if (path == null) return;
        e.setCancelled(true);
        String value = PlainTextComponentSerializer.plainText().serialize(e.message());
        Bukkit.getScheduler().runTask(this, () -> {
            if (path.equals("appearance.header") || path.equals("appearance.footer")) {
                List<String> frames = value.isBlank() ? new ArrayList<>() : Arrays.asList(value.split("\\\\|", -1));
                getConfig().set(path, frames);
            } else if (path.equals("sorting.sort-mode")) {
                String mode = value.trim().toUpperCase(Locale.ROOT);
                if (!List.of("NONE", "ALPHABETICAL", "RANK").contains(mode)) {
                    player.sendMessage(color("&cInvalid sorting mode. Use NONE, ALPHABETICAL, or RANK."));
                    return;
                }
                getConfig().set(path, mode);
            } else {
                getConfig().set(path, value);
            }
            saveConfig();
            startUpdater();
            updateAll();
            player.sendMessage(color("&aSaved " + path + " and refreshed the tab list."));
        });
    }

    @EventHandler public void onEditorClick(InventoryClickEvent event) {
        if (!PlainTextComponentSerializer.plainText().serialize(event.getView().title()).equals(EDITOR_TITLE)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String path = switch (event.getRawSlot()) {
            case 10 -> "appearance.header";
            case 12 -> "appearance.footer";
            case 14 -> "appearance.display-name-format";
            case 16 -> "sorting.sort-mode";
            default -> null;
        };
        if (event.getRawSlot() == 22) {
            reloadConfig();
            startUpdater();
            updateAll();
            player.closeInventory();
            player.sendMessage(color("&aTab list configuration reloaded."));
            return;
        }
        if (path == null || event.getRawSlot() >= event.getView().getTopInventory().getSize()) return;
        pendingEdits.put(player.getUniqueId(), path);
        player.closeInventory();
        player.sendMessage(color("&eEnter the new value for &f" + path + "&e in chat."));
        if (path.equals("appearance.header") || path.equals("appearance.footer")) {
            player.sendMessage(color("&7Use | between animation frames. Use #N for a new line. Current value: &f"
                    + String.join(" | ", getConfig().getStringList(path))));
        } else if (path.equals("sorting.sort-mode")) {
            player.sendMessage(color("&7Allowed values: NONE, ALPHABETICAL, RANK. Current: &f" + getConfig().getString(path)));
        } else {
            player.sendMessage(color("&7Use {name}, {prefix}, {suffix}, {rank}, {rank_prefix}, {world}, {ping}, {health}, {playtime}. Current: &f"
                    + getConfig().getString(path, "")));
        }
    }

    private void openEditor(Player player) {
        Inventory inventory = Bukkit.createInventory(null, 27, Component.text(EDITOR_TITLE));
        editorItem(inventory, 10, Material.WRITABLE_BOOK, "&bEdit Header Frames", "&7Change animated tab header");
        editorItem(inventory, 12, Material.WRITABLE_BOOK, "&bEdit Footer Frames", "&7Change animated tab footer");
        editorItem(inventory, 14, Material.NAME_TAG, "&ePlayer Name Format", "&7Change prefixes, suffixes and placeholders");
        editorItem(inventory, 16, Material.HOPPER, "&ePlayer Sorting", "&7Choose NONE, ALPHABETICAL or RANK");
        editorItem(inventory, 22, Material.LIME_DYE, "&aSave / Reload", "&7Reload config and refresh every player");
        player.openInventory(inventory);
    }

    private void editorItem(Inventory inventory, int slot, Material material, String name, String lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(LegacyComponentSerializer.legacySection().deserialize(color(name)));
        meta.lore(List.of(LegacyComponentSerializer.legacySection().deserialize(color(lore))));
        item.setItemMeta(meta);
        inventory.setItem(slot, item);
    }
    @EventHandler public void onCommand(PlayerCommandPreprocessEvent e) { markActive(e.getPlayer()); }
    @EventHandler public void onInteract(PlayerInteractEvent e) { markActive(e.getPlayer()); }
    @EventHandler public void onAnimation(PlayerAnimationEvent e) { markActive(e.getPlayer()); }
    @EventHandler public void onQuit(PlayerQuitEvent e) { activity.remove(e.getPlayer().getUniqueId()); }

    private String papi(Player player, String input) {
        if (input == null || input.isEmpty() || player == null
                || !getConfig().getBoolean("integrations.placeholderapi.enabled", true)
                || !Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) return input == null ? "" : input;
        try {
            Class<?> papi = Class.forName("me.clip.placeholderapi.PlaceholderAPI");
            return String.valueOf(papi.getMethod("setPlaceholders", Player.class, String.class).invoke(null, player, input));
        } catch (ReflectiveOperationException ignored) {
            return input;
        }
    }

    private String color(String input) {
        Matcher tagGradients = TAG_GRADIENT.matcher(input);
        StringBuffer normalized = new StringBuffer();
        while (tagGradients.find()) {
            String replacement = "<gradient:#" + tagGradients.group(1) + ":#" + tagGradients.group(3)
                    + ">" + tagGradients.group(2) + "</gradient>";
            tagGradients.appendReplacement(normalized, Matcher.quoteReplacement(replacement));
        }
        tagGradients.appendTail(normalized);

        Matcher tags = HEX_TAG.matcher(normalized.toString());
        StringBuffer tagged = new StringBuffer();
        while (tags.find()) tags.appendReplacement(tagged, Matcher.quoteReplacement("&#" + tags.group(1)));
        tags.appendTail(tagged);

        Matcher gm = GRADIENT.matcher(tagged.toString());
        StringBuffer gradientText = new StringBuffer();
        while (gm.find()) gm.appendReplacement(gradientText,
                Matcher.quoteReplacement(makeGradient(gm.group(2), gm.group(1))));
        gm.appendTail(gradientText);

        Matcher hm = HEX.matcher(gradientText.toString());
        StringBuffer out = new StringBuffer();
        while (hm.find()) {
            StringBuilder code = new StringBuilder("§x");
            for (char c : hm.group(1).toCharArray()) code.append('§').append(c);
            hm.appendReplacement(out, Matcher.quoteReplacement(code.toString()));
        }
        hm.appendTail(out);
        return ChatColor.translateAlternateColorCodes('&', out.toString());
    }

    private String makeGradient(String text, String colorList) {
        List<String> tokens = new ArrayList<>();
        int visibleCount = 0;
        for (int i = 0; i < text.length();) {
            if (i + 8 <= text.length() && text.startsWith("&#", i)
                    && text.substring(i + 2, i + 8).matches("[A-Fa-f0-9]{6}")) {
                tokens.add(text.substring(i, i + 8));
                i += 8;
            } else if (i + 1 < text.length()
                    && (text.charAt(i) == '&' || text.charAt(i) == '§')
                    && "0123456789abcdefklmnorABCDEFKLMNOR".indexOf(text.charAt(i + 1)) >= 0) {
                tokens.add(text.substring(i, i + 2));
                i += 2;
            } else {
                int cp = text.codePointAt(i);
                tokens.add(new String(Character.toChars(cp)));
                i += Character.charCount(cp);
                visibleCount++;
            }
        }

        String[] colorTokens = colorList.split(":");
        int[][] stops = new int[colorTokens.length][];
        for (int i = 0; i < colorTokens.length; i++) stops[i] = rgb(colorTokens[i].substring(1));
        StringBuilder out = new StringBuilder();
        int visibleIndex = 0;
        for (String token : tokens) {
            if (token.startsWith("&#") || (token.length() == 2
                    && (token.charAt(0) == '&' || token.charAt(0) == '§'))) {
                out.append(token);
                continue;
            }
            double progress = visibleCount <= 1 ? 0 : (double) visibleIndex / (visibleCount - 1);
            double scaled = progress * (stops.length - 1);
            int segment = Math.min((int) Math.floor(scaled), stops.length - 2);
            double local = progress >= 1 ? 1 : scaled - segment;
            int[] start = stops[segment], end = stops[segment + 1];
            String hex = String.format("%02X%02X%02X",
                    (int) Math.round(start[0] + (end[0] - start[0]) * local),
                    (int) Math.round(start[1] + (end[1] - start[1]) * local),
                    (int) Math.round(start[2] + (end[2] - start[2]) * local));
            out.append("&#").append(hex).append(token);
            visibleIndex++;
        }
        return out.toString();
    }

    private int[] rgb(String h) { return new int[]{Integer.parseInt(h.substring(0,2),16), Integer.parseInt(h.substring(2,4),16), Integer.parseInt(h.substring(4,6),16)}; }
    private boolean isAfk(Player p) {
        if (!getConfig().getBoolean("players.afk.enabled", true)) return false;
        long last = activity.getOrDefault(p.getUniqueId(), System.currentTimeMillis());
        return System.currentTimeMillis() - last >= Math.max(1, getConfig().getLong("players.afk.idle-seconds", 300)) * 1000L;
    }
    @EventHandler public void onMove(PlayerMoveEvent e) {
        if (e.getTo() == null) return;
        if (e.getFrom().getX()!=e.getTo().getX() || e.getFrom().getY()!=e.getTo().getY() || e.getFrom().getZ()!=e.getTo().getZ()
                || e.getFrom().getYaw()!=e.getTo().getYaw() || e.getFrom().getPitch()!=e.getTo().getPitch())
            markActive(e.getPlayer());
    }
    @EventHandler public void onJoin(PlayerJoinEvent e) {
        activity.put(e.getPlayer().getUniqueId(), System.currentTimeMillis());
        Bukkit.getScheduler().runTask(this, this::updateAll);
    }
    private String dimension(World w) {
        return switch (w.getEnvironment()) { case NETHER -> "Nether"; case THE_END -> "End"; default -> "Overworld"; };
    }
    private String dimensionSymbol(World w) {
        String key = switch (w.getEnvironment()) { case NETHER -> "nether"; case THE_END -> "end"; default -> "overworld"; };
        return getConfig().getString("appearance.dimension-symbols." + key,
                switch (key) { case "nether" -> "♨"; case "end" -> "✦"; default -> "☀"; });
    }
    private String uptime() {
        long sec=(System.currentTimeMillis()-started)/1000, h=sec/3600, m=(sec%3600)/60;
        return h>0 ? h+"h "+m+"m" : m+"m "+(sec%60)+"s";
    }
    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("tablist")) return false;
        if (!sender.hasPermission("bettertablist.admin")) { sender.sendMessage(color("&cYou don't have permission.")); return true; }
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig(); startUpdater(); updateAll();
            sender.sendMessage(color("&aBetterTablistPaper configuration reloaded.")); return true;
        }
        if (args.length == 1 && (args[0].equalsIgnoreCase("editor") || args[0].equalsIgnoreCase("edit"))) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(color("&cOnly players can open the in-game editor.")); return true;
            }
            openEditor(player); return true;
        }
        sender.sendMessage(color("&eUsage: /tablist <editor|reload>")); return true;
    }
}
