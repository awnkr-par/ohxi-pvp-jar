package com.ohxi.pvp;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class OhxiPvP extends JavaPlugin implements Listener {
    private static final double ARENA_SIZE = 150.0;
    private static final int SAFEZONE_RADIUS = 7;
    private static final int MAX_KITS = 10;
    private static final Set<String> FORBIDDEN_KIT_MATERIALS = Set.of(
            "BEDROCK", "BARRIER", "COMMAND_BLOCK", "CHAIN_COMMAND_BLOCK",
            "REPEATING_COMMAND_BLOCK", "COMMAND_BLOCK_MINECART", "STRUCTURE_BLOCK",
            "STRUCTURE_VOID", "JIGSAW", "END_PORTAL_FRAME", "SPAWNER",
            "DEBUG_STICK", "KNOWLEDGE_BOOK", "LIGHT"
    );
    private static final List<KillTag> TAGS = List.of(
            new KillTag("rookie", "Rookie", 0, "§7"),
            new KillTag("fighter", "Fighter", 10, "§f"),
            new KillTag("slayer", "Slayer", 25, "§a"),
            new KillTag("elite", "Elite", 50, "§b"),
            new KillTag("veteran", "Veteran", 100, "§e"),
            new KillTag("champion", "Champion", 250, "§6"),
            new KillTag("legend", "Legend", 500, "§d"),
            new KillTag("godlike", "Godlike", 1000, "§c")
    );

    private String arenaWorldName;
    private Connection database;
    private static final String WORKSHOP_WORLD_PREFIX = "ohxi-kitroom-";
    private final Map<UUID, byte[]> workshopBackups = new HashMap<>();
    private final Map<Location, BlockState> arenaOriginalBlocks = new HashMap<>();
    private final Map<Long, Integer> arenaSurfaceHeights = new HashMap<>();
    private YamlConfiguration surfaceData;
    private String surfaceWorldName;
    private final Map<UUID, Location> lastOutsideSafezone = new HashMap<>();
    private final Set<UUID> awaitingKitName = new HashSet<>();
    private final Map<UUID, Long> combatTaggedUntil = new HashMap<>();
    private final Map<UUID, Long> lastCombatWarning = new HashMap<>();
    private record KillTag(String id, String displayName, int kills, String color) { }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        cleanupAbandonedWorkshopWorlds();
        arenaWorldName = getConfig().getString("arena.world", "");
        getConfig().addDefault("safezone.enabled", true);
        getConfig().addDefault("combat-tag.duration-seconds", 10);
        getConfig().addDefault("arena-reset.interval-seconds", 600);
        getConfig().addDefault("arena-reset.enabled", true);
        getConfig().options().copyDefaults(true);
        saveConfig();
        if (!openDatabase()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getServer().getPluginManager().registerEvents(this, this);
        long resetIntervalTicks = Math.max(1L, getConfig().getLong("arena-reset.interval-seconds", 600L)) * 20L;
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (getConfig().getBoolean("arena-reset.enabled", true)) resetArenaChanges();
        }, resetIntervalTicks, resetIntervalTicks);
        // FightBot's server-side fake players may not consistently emit PlayerMoveEvent.
        // Poll online players so combat-tagged bots cannot path into the safezone.
        Bukkit.getScheduler().runTaskTimer(this, this::enforceCombatSafezone, 1L, 1L);
        World configuredArena = getArenaWorld(true);
        if (configuredArena != null) {
            configuredArena.setSpawnLocation(getArenaSpawn(configuredArena));
            loadOrCaptureArenaSurface(configuredArena);
        }
        for (Player player : Bukkit.getOnlinePlayers()) refreshPlayerListName(player);
        getLogger().info("OhxiPvP " + getPluginMeta().getVersion() + " enabled.");
        if (arenaWorldName.isBlank()) getLogger().info("Run /ohxi setup in the arena world.");
        else if (Bukkit.getWorld(arenaWorldName) == null)
            getLogger().warning("Configured arena world '" + arenaWorldName + "' is not loaded.");
    }

    @Override
    public void onDisable() {
        // Preserve pre-v0.25 in-memory workshop backups across plugin reloads.
        if (database != null) {
            for (Map.Entry<UUID, byte[]> entry : workshopBackups.entrySet()) {
                try (PreparedStatement statement = database.prepareStatement(
                        "INSERT INTO workshop_backups(uuid, inventory) VALUES (?, ?) ON CONFLICT(uuid) DO UPDATE SET inventory = excluded.inventory")) {
                    statement.setString(1, entry.getKey().toString());
                    statement.setBytes(2, entry.getValue());
                    statement.executeUpdate();
                } catch (SQLException exception) {
                    getLogger().severe("Could not persist workshop backup for " + entry.getKey() + ": " + exception.getMessage());
                }
            }
            try { database.close(); }
            catch (SQLException exception) { getLogger().severe("Could not close database: " + exception.getMessage()); }
        }
        getLogger().info("OhxiPvP disabled.");
    }

    private boolean openDatabase() {        try {
            if (!getDataFolder().exists() && !getDataFolder().mkdirs())
                throw new SQLException("Could not create plugin data folder.");
            database = DriverManager.getConnection("jdbc:sqlite:" + getDataFolder() + "/players.db");
            try (Statement statement = database.createStatement()) {
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS player_stats (uuid TEXT PRIMARY KEY, kills INTEGER NOT NULL DEFAULT 0, deaths INTEGER NOT NULL DEFAULT 0, selected_tag TEXT)");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS player_kits (uuid TEXT NOT NULL, name TEXT NOT NULL, inventory BLOB NOT NULL, PRIMARY KEY (uuid, name))");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS player_tag_unlocks (uuid TEXT NOT NULL, tag_id TEXT NOT NULL, PRIMARY KEY (uuid, tag_id))");
                statement.executeUpdate("CREATE TABLE IF NOT EXISTS workshop_backups (uuid TEXT PRIMARY KEY, inventory BLOB NOT NULL)");
            }
            return true;
        } catch (SQLException exception) {
            getLogger().severe("Could not initialize SQLite: " + exception.getMessage());
            return false;
        }
    }

    private void ensurePlayer(UUID uuid) throws SQLException {
        try (PreparedStatement statement = database.prepareStatement("INSERT OR IGNORE INTO player_stats(uuid) VALUES (?)")) {
            statement.setString(1, uuid.toString());
            statement.executeUpdate();
        }
    }

    private int getStat(UUID uuid, String column) throws SQLException {
        if (!column.equals("kills") && !column.equals("deaths")) throw new IllegalArgumentException("Invalid stat");
        ensurePlayer(uuid);
        try (PreparedStatement statement = database.prepareStatement("SELECT " + column + " FROM player_stats WHERE uuid = ?")) {
            statement.setString(1, uuid.toString());
            try (ResultSet result = statement.executeQuery()) { return result.next() ? result.getInt(1) : 0; }
        }
    }

    private String getSelectedTag(UUID uuid) throws SQLException {
        ensurePlayer(uuid);
        try (PreparedStatement statement = database.prepareStatement("SELECT selected_tag FROM player_stats WHERE uuid = ?")) {
            statement.setString(1, uuid.toString());
            try (ResultSet result = statement.executeQuery()) { return result.next() ? result.getString(1) : null; }
        }
    }

    private void setSelectedTag(UUID uuid, String tagId) throws SQLException {
        ensurePlayer(uuid);
        try (PreparedStatement statement = database.prepareStatement("UPDATE player_stats SET selected_tag = ? WHERE uuid = ?")) {
            statement.setString(1, tagId);
            statement.setString(2, uuid.toString());
            statement.executeUpdate();
        }
    }

    private KillTag getTag(String id) {
        return TAGS.stream().filter(tag -> tag.id().equalsIgnoreCase(id) || tag.displayName().equalsIgnoreCase(id))
                .findFirst().orElse(null);
    }

    private KillTag highestUnlockedTag(int kills) {
        return TAGS.stream().filter(tag -> kills >= tag.kills())
                .max(Comparator.comparingInt(KillTag::kills)).orElse(TAGS.get(0));
    }

    private boolean isTagUnlocked(UUID uuid, KillTag tag) throws SQLException {
        if (getStat(uuid, "kills") >= tag.kills()) return true;
        try (PreparedStatement statement = database.prepareStatement("SELECT 1 FROM player_tag_unlocks WHERE uuid = ? AND tag_id = ?")) {
            statement.setString(1, uuid.toString());
            statement.setString(2, tag.id());
            try (ResultSet result = statement.executeQuery()) { return result.next(); }
        }
    }

    private void refreshPlayerListName(Player player) {
        try {
            String selected = getSelectedTag(player.getUniqueId());
            if (selected == null) { player.setPlayerListName(player.getName()); return; }
            KillTag tag = getTag(selected);
            if (tag == null || !isTagUnlocked(player.getUniqueId(), tag)) {
                setSelectedTag(player.getUniqueId(), null);
                player.setPlayerListName(player.getName());
                return;
            }
            player.setPlayerListName(tag.color() + "[" + tag.displayName() + "] §f" + player.getName());
        } catch (SQLException exception) {
            getLogger().warning("Could not refresh tag for " + player.getName() + ": " + exception.getMessage());
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "stats" -> {
                if (args.length == 0 && sender instanceof Player player)
                    showStats(sender, player.getUniqueId(), player.getName());
                else if (args.length == 1) {
                    Player target = Bukkit.getPlayerExact(args[0]);
                    if (target == null) sender.sendMessage("§cThat player must be online.");
                    else showStats(sender, target.getUniqueId(), target.getName());
                } else sender.sendMessage("§eUsage: /stats [player]");
                return true;
            }
            case "tag" -> {
                if (args.length > 0 && args[0].equalsIgnoreCase("grant")) { handleTagGrant(sender, args); return true; }
                if (!(sender instanceof Player player)) { sender.sendMessage("In-game only."); return true; }
                handleTagCommand(player, args);
                return true;
            }
            case "ohxi" -> { handleOhxiCommand(sender, args); return true; }
            case "tutorial" -> { showTutorial(sender); return true; }
            case "kit" -> {
                if (!(sender instanceof Player player)) { sender.sendMessage("In-game only."); return true; }
                handleKitCommand(player, args);
                return true;
            }
            case "arena" -> {
                if (!(sender instanceof Player player)) { sender.sendMessage("§cRun /arena in-game."); return true; }
                World arena = getArenaWorld(true);
                if (arena == null) { player.sendMessage("§cNo arena world is configured. An admin must run /ohxi setup first."); return true; }
                player.setGameMode(GameMode.SURVIVAL);
                if (player.teleport(arena.getSpawnLocation())) player.sendMessage("§aTeleported to the arena spawn in §f" + arena.getName() + "§a.");
                else player.sendMessage("§cTeleport failed. Check the server console for errors.");
                return true;
            }
            case "mapreset" -> {
                if (!sender.hasPermission("ohxipvp.admin")) { sender.sendMessage("§cNo permission."); return true; }
                if (args.length == 1 && (args[0].equalsIgnoreCase("on") || args[0].equalsIgnoreCase("off"))) {
                    boolean enabled = args[0].equalsIgnoreCase("on");
                    getConfig().set("arena-reset.enabled", enabled);
                    saveConfig();
                    sender.sendMessage(enabled
                            ? "§aAutomatic arena resets enabled. The next scheduled reset will run normally."
                            : "§eAutomatic arena resets disabled. Manual /mapreset still works.");
                    return true;
                }
                if (args.length == 1 && args[0].equalsIgnoreCase("baseline")) {
                    arenaOriginalBlocks.clear();
                    World arena = getArenaWorld(false);
                    if (arena == null) sender.sendMessage("§cCannot update surface baseline: arena world is not loaded.");
                    else {
                        captureArenaSurface(arena);
                        sender.sendMessage("§aArena reset baseline updated.");
                        sender.sendMessage("§7The current solid ground height is now protected; blocks and fluids above it will be cleared on reset.");
                    }
                    return true;
                }
                if (args.length != 0) {
                    sender.sendMessage("§eUsage: /mapreset [on|off|baseline]");
                    return true;
                }
                int restored = resetArenaChanges();
                if (restored < 0) sender.sendMessage("§cCannot reset: the configured arena world is not loaded.");
                else if (restored == 0) sender.sendMessage("§eNo tracked arena block changes to reset.");
                else sender.sendMessage("§aArena reset complete. Restored §f" + restored + " §ablocks.");
                return true;
            }
            case "unset" -> { disableSafezone(sender); return true; }
            default -> { return true; }
        }
    }

    private void showTutorial(CommandSender sender) {
        sender.sendMessage("§6§l========== Ohxi PvP Tutorial ==========");
        sender.sendMessage("§e§lTHE BASICS");
        sender.sendMessage("§7This is a free-for-all PvP arena: fight other players and build your total kills.");
        sender.sendMessage("§7You join and respawn at the arena center in §fSurvival§7. The arena border is §f150x150§7.");
        sender.sendMessage("§e§lSAFEZONE");
        sender.sendMessage("§7The center safezone is §f15x15§7 (X/Z from -7 to +7). Players cannot damage each other there.");
        sender.sendMessage("§7Block placing, breaking, and interactions are blocked in the safezone. Explosions and incoming fluids are blocked too.");
        sender.sendMessage("§7After arena PvP damage, you are combat-tagged for §f10 seconds§7 by default. You cannot enter the safezone until it expires.");
        sender.sendMessage("§e§lKITS");
        sender.sendMessage("§7Use §f/kit §7to open your kit manager. Enter your private temporary Creative workshop to build loadouts.");
        sender.sendMessage("§7Save kits from the menu or with §f/kit create <name>§7. You can keep up to §f10 kits§7; names allow letters, numbers, spaces, _ and -.");
        sender.sendMessage("§7Use §f/kit list§7, §f/kit load <name>§7, and §f/kit delete <name>§7 to manage them.");
        sender.sendMessage("§7Your normal inventory is backed up when entering the workshop and restored when you return to the arena.");
        sender.sendMessage("§e§lKILLS, STATS & TAGS");
        sender.sendMessage("§7Arena kills and deaths are saved. Check yours with §f/stats§7, or another online player's with §f/stats <player>§7.");
        sender.sendMessage("§7Kill tags are cosmetic tab-list titles. Use §f/tag list§7, §f/tag use <name>§7, or §f/tag off§7. Tags unlock through kills or staff grants.");
        sender.sendMessage("§e§lUSEFUL COMMANDS");
        sender.sendMessage("§f/arena §7- return to the arena spawn.");
        sender.sendMessage("§f/ohxi info §7- view arena and safezone status.");
        sender.sendMessage("§f/tutorial §7- show this guide again.");
        if (sender.hasPermission("ohxipvp.admin")) {
            sender.sendMessage("§e§lADMIN TERRAIN & RESET COMMANDS");
            sender.sendMessage("§f/mapreset §7- manually restore tracked arena changes and clear blocks above the saved ground-height baseline.");
            sender.sendMessage("§f/mapreset on|off §7- enable or disable automatic resets (10-minute interval by default).");
            sender.sendMessage("§f/mapreset baseline §7- capture the current arena ground heights as the new surface baseline; do this only after preparing the terrain you want to preserve.");
            sender.sendMessage("§f/ohxi setup §7- configure the current world as the arena and re-enable safezone protection.");
            sender.sendMessage("§f/unset §7- temporarily disable safezone protection while building; use /ohxi setup to turn it back on.");
        }
        sender.sendMessage("§6§l====================================");
    }

    private void handleOhxiCommand(CommandSender sender, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("info")) {
            String configuredWorld = arenaWorldName == null || arenaWorldName.isBlank() ? "not configured" : arenaWorldName;
            sender.sendMessage("§6§lOhxi PvP §7- §f" + getPluginMeta().getVersion());
            sender.sendMessage("§7Arena: §f" + configuredWorld);
            sender.sendMessage("§7Arena size: §f150x150 blocks");
            sender.sendMessage("§7Safezone: §f15x15 blocks (7 blocks from center in each direction) §8(" + (isSafezoneEnabled() ? "§aenabled" : "§cdisabled") + "§8)");
            if (sender.hasPermission("ohxipvp.admin")) {
                sender.sendMessage("§e/ohxi setup §7- configure this world and re-enable protection");
                sender.sendMessage("§e/ohxi unset §7- temporarily disable safezone protection");
            }
            return;
        }
        if (args[0].equalsIgnoreCase("setup")) {
            if (!sender.hasPermission("ohxipvp.admin")) { sender.sendMessage("§cNo permission."); return; }
            if (!(sender instanceof Player player)) { sender.sendMessage("§cRun /ohxi setup in-game."); return; }
            World world = player.getWorld();
            arenaWorldName = world.getName();
            getConfig().set("arena.world", arenaWorldName);
            getConfig().set("arena.center-x", 0.5);
            getConfig().set("arena.center-z", 0.5);
            getConfig().set("safezone.enabled", true);
            saveConfig();
            if (!hasArenaSurfaceBaseline(world)) captureArenaSurface(world);
            world.getWorldBorder().setCenter(0.5, 0.5);
            world.getWorldBorder().setSize(ARENA_SIZE);
            world.getWorldBorder().setWarningDistance(5);
            int spawnY = world.getHighestBlockYAt(0, 0) + 1;
            world.setSpawnLocation(new Location(world, 0.5, spawnY, 0.5));
            player.sendMessage("§aArena configured in §f" + world.getName() + "§a.");
            player.sendMessage("§7World border: §f150x150 §7| Safezone: §a15x15 enabled");
            return;
        }
        if (args[0].equalsIgnoreCase("unset")) { disableSafezone(sender); return; }
        sender.sendMessage("§eUsage: /ohxi [info|setup|unset]");
    }

    private void disableSafezone(CommandSender sender) {
        if (!sender.hasPermission("ohxipvp.admin")) { sender.sendMessage("§cNo permission."); return; }
        getConfig().set("safezone.enabled", false);
        saveConfig();
        sender.sendMessage("§aSafezone protection disabled. You can now build in the center.");
        sender.sendMessage("§7World border and arena spawn were not changed. Run /ohxi setup to re-enable protection.");
    }

    private World getArenaWorld(boolean loadIfNeeded) {
        if (arenaWorldName == null || arenaWorldName.isBlank()) arenaWorldName = getConfig().getString("arena.world", "");
        if (arenaWorldName == null || arenaWorldName.isBlank()) return null;
        World world = Bukkit.getWorld(arenaWorldName);
        if (world == null && loadIfNeeded) {
            try { world = new WorldCreator(arenaWorldName).createWorld(); }
            catch (RuntimeException exception) { getLogger().warning("Could not load arena world '" + arenaWorldName + "': " + exception.getMessage()); }
        }
        return world;
    }

    private void showStats(CommandSender sender, UUID uuid, String playerName) {
        try {
            int kills = getStat(uuid, "kills");
            int deaths = getStat(uuid, "deaths");
            KillTag rank = highestUnlockedTag(kills);
            sender.sendMessage("§6§l" + playerName + "'s stats");
            sender.sendMessage("§7Kills: §f" + kills + " §8| §7Deaths: §f" + deaths);
            sender.sendMessage("§7Kill rank: " + rank.color() + rank.displayName());
        } catch (SQLException exception) {
            sender.sendMessage("§cCould not load player stats.");
            getLogger().warning("Stats query failed: " + exception.getMessage());
        }
    }

    private void handleTagCommand(Player player, String[] args) {
        try {
            if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
                int kills = getStat(player.getUniqueId(), "kills");
                String selected = getSelectedTag(player.getUniqueId());
                player.sendMessage("§6§lYour tags §7(Kills: " + kills + ")");
                for (KillTag tag : TAGS) {
                    boolean unlocked = isTagUnlocked(player.getUniqueId(), tag);
                    String marker = tag.id().equals(selected) ? " §a[Equipped]" : "";
                    String source = kills >= tag.kills() ? tag.kills() + " kills" : "admin grant";
                    player.sendMessage((unlocked ? "§a✓ " : "§c✗ ") + tag.color() + tag.displayName()
                            + " §7- " + tag.kills() + " kills §8(" + (unlocked ? source : "locked") + ")" + marker);
                }
                player.sendMessage("§7Use /tag use <name> or /tag off.");
                return;
            }
            if (args[0].equalsIgnoreCase("off")) {
                setSelectedTag(player.getUniqueId(), null);
                refreshPlayerListName(player);
                player.sendMessage("§aYour tag has been hidden.");
                return;
            }
            if (args[0].equalsIgnoreCase("use") && args.length == 2) {
                KillTag tag = getTag(args[1]);
                if (tag == null) { player.sendMessage("§cUnknown tag. Use /tag list."); return; }
                if (!isTagUnlocked(player.getUniqueId(), tag)) {
                    player.sendMessage("§cYou need " + tag.kills() + " kills to unlock that tag.");
                    return;
                }
                setSelectedTag(player.getUniqueId(), tag.id());
                refreshPlayerListName(player);
                player.sendMessage("§aEquipped the " + tag.color() + tag.displayName() + " §atag.");
                return;
            }
            player.sendMessage("§eUsage: /tag [list|use <name>|off]");
        } catch (SQLException exception) {
            player.sendMessage("§cCould not update your tag.");
            getLogger().warning("Tag operation failed: " + exception.getMessage());
        }
    }


    private void handleTagGrant(CommandSender sender, String[] args) {
        if (!sender.hasPermission("ohxipvp.admin")) { sender.sendMessage("§cNo permission."); return; }
        if (args.length != 3) { sender.sendMessage("§eUsage: /tag grant <online-player> <tag>"); return; }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) { sender.sendMessage("§cThat player must be online."); return; }
        KillTag tag = getTag(args[2]);
        if (tag == null) {
            sender.sendMessage("§cUnknown tag. Valid tags: " + String.join(", ", TAGS.stream().map(KillTag::id).toList()));
            return;
        }
        try (PreparedStatement statement = database.prepareStatement("INSERT OR IGNORE INTO player_tag_unlocks(uuid, tag_id) VALUES (?, ?)")) {
            statement.setString(1, target.getUniqueId().toString());
            statement.setString(2, tag.id());
            statement.executeUpdate();
            refreshPlayerListName(target);
            sender.sendMessage("§aGranted " + tag.color() + tag.displayName() + " §ato §f" + target.getName() + "§a.");
            target.sendMessage("§aAn admin unlocked " + tag.color() + tag.displayName() + " §afor you. Use /tag use " + tag.id() + ".");
        } catch (SQLException exception) {            sender.sendMessage("§cCould not grant that tag.");
            getLogger().warning("Admin tag grant failed: " + exception.getMessage());
        }
    }

    private boolean isInWorkshop(Player player) {
        return player.getWorld().getName().startsWith(WORKSHOP_WORLD_PREFIX);
    }

    private String workshopWorldName(UUID playerId) {
        return WORKSHOP_WORLD_PREFIX + playerId.toString().replace("-", "");
    }

    private void deleteWorkshopWorld(String worldName) {
        World world = Bukkit.getWorld(worldName);
        if (world != null && !Bukkit.unloadWorld(world, false)) {
            getLogger().warning("Could not unload temporary kit workshop " + worldName + "; it will be cleaned up on next startup.");
            return;
        }
        Path folder = Bukkit.getWorldContainer().toPath().resolve(worldName);
        if (!Files.exists(folder)) return;
        try (var paths = Files.walk(folder)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try { Files.deleteIfExists(path); }
                catch (IOException exception) {
                    throw new java.io.UncheckedIOException(exception);
                }
            });
        } catch (IOException | java.io.UncheckedIOException exception) {
            getLogger().warning("Could not delete temporary kit workshop " + worldName + ": " + exception.getMessage());
        }
    }

    private void cleanupAbandonedWorkshopWorlds() {
        Path container = Bukkit.getWorldContainer().toPath();
        if (!Files.isDirectory(container)) return;
        try (var entries = Files.list(container)) {
            entries.filter(Files::isDirectory)
                    .filter(path -> path.getFileName().toString().startsWith(WORKSHOP_WORLD_PREFIX))
                    .forEach(path -> {
                        String name = path.getFileName().toString();
                        if (Bukkit.getWorld(name) == null) {
                            try (var files = Files.walk(path)) {
                                files.sorted(Comparator.reverseOrder()).forEach(file -> {
                                    try { Files.deleteIfExists(file); }
                                    catch (IOException exception) { throw new java.io.UncheckedIOException(exception); }
                                });
                            } catch (IOException | java.io.UncheckedIOException exception) {
                                getLogger().warning("Could not clean abandoned workshop " + name + ": " + exception.getMessage());
                            }
                        }
                    });
        } catch (IOException exception) {
            getLogger().warning("Could not scan for abandoned kit workshops: " + exception.getMessage());
        }
    }

    private ItemStack menuItem(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        if (lore.length > 0) meta.setLore(List.of(lore));
        item.setItemMeta(meta);
        return item;
    }

    private void openKitMenu(Player player) {
        Inventory menu = Bukkit.createInventory(null, 45, "§8Ohxi Kit Manager");
        if (isInWorkshop(player)) {
            menu.setItem(11, menuItem(Material.EMERALD, "§aSave Current Kit", "§7Save your current inventory", "§7as a named kit."));
            menu.setItem(15, menuItem(Material.ENDER_PEARL, "§cReturn to Arena", "§7Restore your previous inventory."));
        } else {
            menu.setItem(11, menuItem(Material.CRAFTING_TABLE, "§aEnter Kit Workshop", "§7Creative mode and infinite items", "§7for building your loadout."));
            menu.setItem(15, menuItem(Material.BOOK, "§bYour Saved Kits", "§7Click a kit below to equip it."));
        }
        try (PreparedStatement statement = database.prepareStatement("SELECT name FROM player_kits WHERE uuid = ? ORDER BY name")) {
            statement.setString(1, player.getUniqueId().toString());
            try (ResultSet result = statement.executeQuery()) {
                int slot = 27;
                while (result.next() && slot < 37) {
                    String kitName = result.getString("name");
                    menu.setItem(slot++, menuItem(Material.CHEST, "§bKit: " + kitName, "§7Click to load this kit."));
                }
            }
        } catch (SQLException exception) {
            getLogger().warning("Could not populate kit menu: " + exception.getMessage());
        }
        player.openInventory(menu);
    }

    private void enterWorkshop(Player player) {
        if (isInWorkshop(player)) {
            player.sendMessage("§eYou are already in your private Kit Workshop.");
            return;
        }
        String worldName = workshopWorldName(player.getUniqueId());
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            WorldCreator creator = new WorldCreator(worldName);
            creator.type(WorldType.FLAT);
            creator.generateStructures(false);
            world = creator.createWorld();
        }
        if (world == null) {
            player.sendMessage("§cCould not create the Kit Workshop world.");
            return;
        }
        world.setPVP(false);
        world.setDifficulty(org.bukkit.Difficulty.PEACEFUL);
        world.setSpawnFlags(false, false);
        world.setGameRule(org.bukkit.GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(org.bukkit.GameRule.KEEP_INVENTORY, true);
        world.getWorldBorder().setCenter(0, 0);
        world.getWorldBorder().setSize(64);
        int y = world.getHighestBlockYAt(0, 0) + 1;
        world.setSpawnLocation(0, y, 0);
        try {
            UUID uuid = player.getUniqueId();
            byte[] backup = serializeInventory(player.getInventory());
            try (PreparedStatement statement = database.prepareStatement(
                    "INSERT INTO workshop_backups(uuid, inventory) VALUES (?, ?) ON CONFLICT(uuid) DO UPDATE SET inventory = excluded.inventory")) {
                statement.setString(1, uuid.toString());
                statement.setBytes(2, backup);
                statement.executeUpdate();
            }
            workshopBackups.put(uuid, backup);
        } catch (IOException | SQLException exception) {
            player.sendMessage("§cCould not safely store your current inventory. Workshop entry cancelled.");
            getLogger().warning("Workshop backup failed: " + exception.getMessage());
            return;
        }
        player.closeInventory();
        player.getInventory().clear();
        player.setGameMode(GameMode.CREATIVE);
        player.teleport(new Location(world, 0.5, y, 0.5));
        player.sendMessage("§aWelcome to your private Kit Workshop!");
        player.sendMessage("§7Use Creative inventory for blocks, crafting stations, and items.");
        player.sendMessage("§7You can place and break blocks freely in this temporary world.");        player.sendMessage("§7Save your loadout with §f/kit §7→ §aSave Current Kit§7.");
    }

    private void leaveWorkshop(Player player) {
        if (!isInWorkshop(player)) return;
        player.closeInventory();
        if (!restoreWorkshopBackup(player)) {
            player.sendMessage("§cYour saved inventory backup could not be restored. You have not been removed from the workshop.");
            return;
        }
        player.setGameMode(GameMode.SURVIVAL);
        World arena = arenaWorldName == null ? null : Bukkit.getWorld(arenaWorldName);
        if (arena != null) {
            Location arenaSpawn = arena.getSpawnLocation();
            player.teleport(arenaSpawn);
        } else {
            player.sendMessage("§cThe configured arena world is not loaded. Contact staff.");
        }
        String temporaryWorld = workshopWorldName(player.getUniqueId());
        Bukkit.getScheduler().runTask(this, () -> deleteWorkshopWorld(temporaryWorld));
        player.sendMessage("§aReturned to the arena. Your private workshop has been reset.");
    }

    @EventHandler
    public void onKitMenuClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !"§8Ohxi Kit Manager".equals(event.getView().getTitle())) return;
        event.setCancelled(true);
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) return;
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta() || !clicked.getItemMeta().hasDisplayName()) return;
        String name = clicked.getItemMeta().getDisplayName();
        if (name.equals("§aEnter Kit Workshop")) {
            enterWorkshop(player);
        } else if (name.equals("§aSave Current Kit")) {
            if (!isInWorkshop(player)) return;
            player.closeInventory();
            awaitingKitName.add(player.getUniqueId());
            player.sendMessage("§eType your kit name in chat (1-24 characters; letters, numbers, spaces, _ or -). Type §fcancel §eto stop.");
        } else if (name.equals("§cReturn to Arena")) {
            leaveWorkshop(player);
        } else if (name.startsWith("§bKit: ")) {
            loadKit(player, normalizeKitName(name.substring("§bKit: ".length())));
            player.closeInventory();
        }
    }

    @EventHandler
    public void onKitNameChat(AsyncPlayerChatEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        if (!awaitingKitName.remove(uuid)) return;
        event.setCancelled(true);
        String typed = event.getMessage().trim();
        Bukkit.getScheduler().runTask(this, () -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) return;
            if (typed.equalsIgnoreCase("cancel")) player.sendMessage("§7Kit save cancelled.");
            else if (!isInWorkshop(player)) player.sendMessage("§cYou left the Kit Workshop; no kit was saved.");
            else saveKit(player, normalizeKitName(typed));
        });
    }

    @EventHandler
    public void onWorkshopQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        combatTaggedUntil.remove(player.getUniqueId());
        lastCombatWarning.remove(player.getUniqueId());
        awaitingKitName.remove(player.getUniqueId());
        if (!isInWorkshop(player)) return;
        restoreWorkshopBackup(player);
        String temporaryWorld = workshopWorldName(player.getUniqueId());
        Bukkit.getScheduler().runTask(this, () -> deleteWorkshopWorld(temporaryWorld));
    }

    private boolean restoreWorkshopBackup(Player player) {
        UUID uuid = player.getUniqueId();
        byte[] backup = workshopBackups.get(uuid);
        try {
            if (backup == null) {
                try (PreparedStatement statement = database.prepareStatement(
                        "SELECT inventory FROM workshop_backups WHERE uuid = ?")) {
                    statement.setString(1, uuid.toString());
                    try (ResultSet result = statement.executeQuery()) {
                        if (result.next()) backup = result.getBytes("inventory");
                    }
                }
            }
            if (backup == null) return false;
            restoreInventory(player.getInventory(), deserializeInventory(backup));
            try (PreparedStatement statement = database.prepareStatement(
                    "DELETE FROM workshop_backups WHERE uuid = ?")) {
                statement.setString(1, uuid.toString());
                statement.executeUpdate();
            }
            workshopBackups.remove(uuid);
            return true;
        } catch (SQLException | IOException | ClassNotFoundException | RuntimeException exception) {
            getLogger().severe("Could not restore workshop inventory for " + player.getName()
                    + ": " + exception.getMessage());
            return false;
        }
    }

    private void handleKitCommand(Player player, String[] args) {
        if (args.length == 0) { openKitMenu(player); return; }
        if (args[0].equalsIgnoreCase("list")) { listKits(player); return; }
        if (args[0].equalsIgnoreCase("create") && args.length >= 2) {
            if (!isInWorkshop(player)) { player.sendMessage("§cUse /kit and enter the Kit Workshop first."); return; }
            saveKit(player, normalizeKitName(String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length))));
            return;
        }
        if (args[0].equalsIgnoreCase("delete") && args.length >= 2) {
            if (!isInWorkshop(player)) { player.sendMessage("§cDelete kits in the Kit Workshop."); return; }
            deleteKit(player, normalizeKitName(String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length))));
            return;
        }
        if (args[0].equalsIgnoreCase("load") && args.length >= 2) {
            loadKit(player, normalizeKitName(String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length))));
            return;
        }
        player.sendMessage("§eUsage: /kit [list|create <name>|load <name>|delete <name>] (names can contain spaces)");
    }

    private String normalizeKitName(String name) {
        return name != null && name.trim().matches("[A-Za-z0-9 _-]{1,24}") ? name.trim() : null;
    }

    private void listKits(Player player) {
        try (PreparedStatement statement = database.prepareStatement("SELECT name FROM player_kits WHERE uuid = ? ORDER BY name")) {
            statement.setString(1, player.getUniqueId().toString());
            try (ResultSet result = statement.executeQuery()) {
                List<String> names = new ArrayList<>();
                while (result.next()) names.add(result.getString("name"));
                player.sendMessage("§6§lYour kits §7(" + names.size() + "/" + MAX_KITS + ")");
                player.sendMessage(names.isEmpty() ? "§7No saved kits. Use /kit create <name> in your workshop."
                        : "§f" + String.join("§7, §f", names));
            }
        } catch (SQLException exception) {
            player.sendMessage("§cCould not list kits.");
            getLogger().warning("Kit list failed: " + exception.getMessage());
        }
    }

    private void saveKit(Player player, String kitName) {
        if (kitName == null) { player.sendMessage("§cInvalid kit name (1-24 letters, numbers, spaces, _ or -)."); return; }
        try {            boolean exists;
            try (PreparedStatement check = database.prepareStatement("SELECT 1 FROM player_kits WHERE uuid = ? AND name = ?")) {
                check.setString(1, player.getUniqueId().toString());
                check.setString(2, kitName);
                try (ResultSet result = check.executeQuery()) { exists = result.next(); }
            }
            if (!exists) {
                try (PreparedStatement count = database.prepareStatement("SELECT COUNT(*) FROM player_kits WHERE uuid = ?")) {
                    count.setString(1, player.getUniqueId().toString());
                    try (ResultSet result = count.executeQuery()) {
                        if (result.next() && result.getInt(1) >= MAX_KITS) {
                            player.sendMessage("§cYou already have the maximum of " + MAX_KITS + " kits.");
                            return;
                        }
                    }
                }
            }
            ItemStack[][] snapshot = {
                    player.getInventory().getStorageContents(),
                    player.getInventory().getArmorContents(),
                    new ItemStack[]{player.getInventory().getItemInOffHand()}
            };
            int sanitized = sanitizeKitSnapshot(snapshot);
            byte[] contents = serializeSnapshot(snapshot);
            try (PreparedStatement statement = database.prepareStatement(
                    "INSERT INTO player_kits(uuid, name, inventory) VALUES (?, ?, ?) ON CONFLICT(uuid, name) DO UPDATE SET inventory = excluded.inventory")) {
                statement.setString(1, player.getUniqueId().toString());
                statement.setString(2, kitName);
                statement.setBytes(3, contents);
                statement.executeUpdate();
            }
            player.sendMessage("§aSaved kit §f" + kitName + "§a. Use /kit load " + kitName + ".");
            if (sanitized > 0)
                player.sendMessage("§eSecurity check: sanitized " + sanitized + " item(s) with forbidden items, enchantments, or attribute modifiers.");
        } catch (SQLException | IOException exception) {
            player.sendMessage("§cCould not save kit.");
            getLogger().warning("Kit save failed: " + exception.getMessage());
        }
    }

    private void deleteKit(Player player, String kitName) {
        if (kitName == null) { player.sendMessage("§cInvalid kit name."); return; }
        try (PreparedStatement statement = database.prepareStatement("DELETE FROM player_kits WHERE uuid = ? AND name = ?")) {
            statement.setString(1, player.getUniqueId().toString());
            statement.setString(2, kitName);
            if (statement.executeUpdate() == 0) player.sendMessage("§cYou do not have a kit named " + kitName + ".");
            else player.sendMessage("§aDeleted kit §f" + kitName + "§a.");
        } catch (SQLException exception) {
            player.sendMessage("§cCould not delete kit.");
            getLogger().warning("Kit delete failed: " + exception.getMessage());
        }
    }

    private void loadKit(Player player, String kitName) {
        if (kitName == null) { player.sendMessage("§cInvalid kit name."); return; }
        try (PreparedStatement statement = database.prepareStatement("SELECT inventory FROM player_kits WHERE uuid = ? AND name = ?")) {
            statement.setString(1, player.getUniqueId().toString());
            statement.setString(2, kitName);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) { player.sendMessage("§cYou do not have a kit named " + kitName + "."); return; }
                ItemStack[][] snapshot = deserializeInventory(result.getBytes("inventory"));
                int sanitized = sanitizeKitSnapshot(snapshot);
                restoreInventory(player.getInventory(), snapshot);
                if (sanitized > 0) {
                    try (PreparedStatement update = database.prepareStatement(
                            "UPDATE player_kits SET inventory = ? WHERE uuid = ? AND name = ?")) {
                        update.setBytes(1, serializeSnapshot(snapshot));
                        update.setString(2, player.getUniqueId().toString());
                        update.setString(3, kitName);
                        update.executeUpdate();
                    }
                }
                player.updateInventory();
                player.sendMessage("§aLoaded kit §f" + kitName + "§a.");
                if (sanitized > 0)
                    player.sendMessage("§eSecurity check: removed or repaired " + sanitized + " unsafe item(s) from this saved kit.");
            }
        } catch (SQLException | IOException | ClassNotFoundException | RuntimeException exception) {
            player.sendMessage("§cCould not load kit.");
            getLogger().warning("Kit load failed: " + exception.getMessage());
        }
    }

    private byte[] serializeInventory(PlayerInventory inventory) throws IOException {
        ItemStack[][] snapshot = { inventory.getStorageContents(), inventory.getArmorContents(),
                new ItemStack[]{inventory.getItemInOffHand()} };
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (BukkitObjectOutputStream output = new BukkitObjectOutputStream(bytes)) { output.writeObject(snapshot); }
        return bytes.toByteArray();
    }

    private byte[] serializeSnapshot(ItemStack[][] snapshot) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (BukkitObjectOutputStream output = new BukkitObjectOutputStream(bytes)) { output.writeObject(snapshot); }
        return bytes.toByteArray();
    }

    // Kit data is untrusted: Creative hotbar imports and old database entries can contain
    // unsafe materials, over-level/incompatible enchantments, or custom attribute modifiers.
    private int sanitizeKitSnapshot(ItemStack[][] snapshot) {
        if (snapshot == null || snapshot.length != 3 || snapshot[0] == null
                || snapshot[1] == null || snapshot[2] == null
                || snapshot[0].length != 36 || snapshot[1].length != 4 || snapshot[2].length != 1)
            throw new IllegalArgumentException("Invalid kit inventory layout");

        int sanitized = 0;
        for (int section = 0; section < snapshot.length; section++) {
            for (int slot = 0; slot < snapshot[section].length; slot++) {
                ItemStack original = snapshot[section][slot];
                if (original == null || original.getType().isAir()) continue;
                ItemStack safe = sanitizeKitItem(original);
                if (safe == null || !safe.equals(original)) sanitized++;
                snapshot[section][slot] = safe;
            }
        }
        return sanitized;
    }

    private ItemStack sanitizeKitItem(ItemStack original) {
        Material material = original.getType();
        String materialName = material.name();
        if (!material.isItem() || FORBIDDEN_KIT_MATERIALS.contains(materialName)
                || materialName.endsWith("_SPAWN_EGG")) return null;

        ItemStack item = original.clone();
        if (item.getAmount() > item.getMaxStackSize()) item.setAmount(item.getMaxStackSize());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;

        for (Map.Entry<Enchantment, Integer> entry : new HashMap<>(meta.getEnchants()).entrySet()) {            Enchantment enchantment = entry.getKey();
            int level = entry.getValue();
            if (level < 1 || level > enchantment.getMaxLevel() || !enchantment.canEnchantItem(item))
                meta.removeEnchant(enchantment);
        }

        if (meta instanceof EnchantmentStorageMeta storageMeta) {
            for (Map.Entry<Enchantment, Integer> entry : new HashMap<>(storageMeta.getStoredEnchants()).entrySet()) {
                if (entry.getValue() < 1 || entry.getValue() > entry.getKey().getMaxLevel())
                    storageMeta.removeStoredEnchant(entry.getKey());
            }
        }

        if (meta.getAttributeModifiers() != null) {
            for (Attribute attribute : new HashSet<>(meta.getAttributeModifiers().keySet()))
                meta.removeAttributeModifier(attribute);
        }

        item.setItemMeta(meta);
        return item;
    }

    private ItemStack[][] deserializeInventory(byte[] bytes) throws IOException, ClassNotFoundException {
        try (BukkitObjectInputStream input = new BukkitObjectInputStream(new ByteArrayInputStream(bytes))) {
            return (ItemStack[][]) input.readObject();
        }
    }

    private void restoreInventory(PlayerInventory inventory, ItemStack[][] snapshot) {
        if (snapshot.length != 3) throw new IllegalArgumentException("Invalid kit data");
        inventory.clear();
        inventory.setStorageContents(snapshot[0]);
        inventory.setArmorContents(snapshot[1]);
        inventory.setItemInOffHand(snapshot[2].length == 0 ? null : snapshot[2][0]);
    }

    private void rememberOriginalBlock(BlockState state) {
        if (state == null || !isArenaWorld(state.getWorld())) return;
        arenaOriginalBlocks.putIfAbsent(state.getLocation().clone(), state);
    }

    private int resetArenaChanges() {
        World arena = getArenaWorld(false);
        if (arena == null) { getLogger().warning("Skipped arena reset because the configured arena world is not loaded."); return -1; }
        if (!hasArenaSurfaceBaseline(arena)) captureArenaSurface(arena);
        int restored = 0;
        int safezoneSkipped = 0;
        for (BlockState original : new ArrayList<>(arenaOriginalBlocks.values())) {
            Location location = original.getLocation();
            // The safezone is a permanent protected build area: never roll it back,
            // even when protection is temporarily disabled with /unset.
            if (isArenaWorld(location.getWorld())
                    && Math.abs(location.getBlockX()) <= SAFEZONE_RADIUS
                    && Math.abs(location.getBlockZ()) <= SAFEZONE_RADIUS) {
                safezoneSkipped++;
                continue;
            }
            try {
                if (original.update(true, false)) restored++;
            } catch (RuntimeException exception) {
                getLogger().warning("Could not restore arena block at " + location + ": " + exception.getMessage());
            }
        }
        arenaOriginalBlocks.clear();

        // Clear the entire playable column above the saved natural-ground height.
        // This catches old cobwebs, flowing/source water, fire, and blocks missed by events.
        int clearedAboveSurface = clearBlocksAboveArenaSurface(arena);
        arena.getPlayers().forEach(player -> player.sendMessage("§aThe arena map has been reset."));
        getLogger().info("Arena reset restored " + restored + " tracked blocks and cleared "
                + clearedAboveSurface + " blocks above the saved surface; skipped " + safezoneSkipped + " safezone blocks.");
        return restored + clearedAboveSurface;
    }

    private long surfaceKey(int x, int z) {
        return (((long) x) << 32) ^ (z & 0xffffffffL);
    }

    private boolean hasArenaSurfaceBaseline(World world) {
        return surfaceWorldName != null && surfaceWorldName.equals(world.getName()) && !arenaSurfaceHeights.isEmpty();
    }

    private void loadOrCaptureArenaSurface(World world) {
        Path file = getDataFolder().toPath().resolve("arena-surface.yml");
        surfaceData = YamlConfiguration.loadConfiguration(file.toFile());
        String savedWorld = surfaceData.getString("world", "");
        if (world.getName().equals(savedWorld)) {
            for (String key : surfaceData.getKeys(false)) {
                if (key.equals("world")) continue;
                try {
                    String[] coordinates = key.split(",", 2);
                    int x = Integer.parseInt(coordinates[0]);
                    int z = Integer.parseInt(coordinates[1]);
                    arenaSurfaceHeights.put(surfaceKey(x, z), surfaceData.getInt(key));
                } catch (RuntimeException ignored) {
                    getLogger().warning("Ignoring invalid arena surface entry: " + key);
                }
            }
            surfaceWorldName = world.getName();
        }
        if (!hasArenaSurfaceBaseline(world)) captureArenaSurface(world);
    }

    private void captureArenaSurface(World world) {
        arenaSurfaceHeights.clear();
        surfaceWorldName = world.getName();
        int min = -((int) ARENA_SIZE / 2);
        int max = (int) ARENA_SIZE / 2 - 1;
        for (int x = min; x <= max; x++) {
            for (int z = min; z <= max; z++) {
                int surfaceY = world.getMinHeight();
                int topY = world.getHighestBlockYAt(x, z);
                for (int y = topY; y >= world.getMinHeight(); y--) {
                    Material type = world.getBlockAt(x, y, z).getType();
                    String name = type.name();
                    if (type.isSolid() && !name.endsWith("_LEAVES")
                            && !name.endsWith("_LOG") && !name.endsWith("_WOOD")
                            && !name.equals("BARRIER")) {
                        surfaceY = y;
                        break;
                    }
                }
                arenaSurfaceHeights.put(surfaceKey(x, z), surfaceY);
            }
        }
        surfaceData = new YamlConfiguration();
        surfaceData.set("world", world.getName());
        for (int x = min; x <= max; x++)
            for (int z = min; z <= max; z++)
                surfaceData.set(x + "," + z, arenaSurfaceHeights.get(surfaceKey(x, z)));
        try {
            if (!getDataFolder().exists()) getDataFolder().mkdirs();
            surfaceData.save(getDataFolder().toPath().resolve("arena-surface.yml").toFile());
            getLogger().info("Saved natural-ground surface baseline for " + world.getName() + ".");
        } catch (IOException exception) {
            getLogger().severe("Could not save arena surface baseline: " + exception.getMessage());
        }
    }

    private int clearBlocksAboveArenaSurface(World world) {
        if (!hasArenaSurfaceBaseline(world)) return 0;
        int cleared = 0;
        int min = -((int) ARENA_SIZE / 2);
        int max = (int) ARENA_SIZE / 2 - 1;
        for (int x = min; x <= max; x++) {
            for (int z = min; z <= max; z++) {
                if (Math.abs(x) <= SAFEZONE_RADIUS && Math.abs(z) <= SAFEZONE_RADIUS) continue;
                Integer surfaceY = arenaSurfaceHeights.get(surfaceKey(x, z));
                if (surfaceY == null) continue;
                int topY = world.getHighestBlockYAt(x, z);
                for (int y = surfaceY + 1; y <= topY; y++) {
                    Block block = world.getBlockAt(x, y, z);
                    if (!block.getType().isAir()) {
                        block.setType(Material.AIR, false);
                        cleared++;
                    }
                }
            }
        }
        return cleared;
    }

    private boolean isArenaWorld(World world) {
        return arenaWorldName != null && !arenaWorldName.isBlank() && world.getName().equals(arenaWorldName);
    }

    private boolean isSafezoneEnabled() {
        return getConfig().getBoolean("safezone.enabled", true);
    }

    private boolean isInSafezone(Location location) {
        if (!isSafezoneEnabled() || location == null || !isArenaWorld(location.getWorld())) return false;
        return Math.abs(location.getBlockX()) <= SAFEZONE_RADIUS && Math.abs(location.getBlockZ()) <= SAFEZONE_RADIUS;
    }

    private Player getPlayerDamager(Entity damager) {
        if (damager instanceof Player player) return player;
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player player) return player;
        return null;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        Player attacker = getPlayerDamager(event.getDamager());
        if (event.getEntity() instanceof Player workshopVictim && isInWorkshop(workshopVictim)) { event.setCancelled(true); return; }
        if (attacker != null && isInWorkshop(attacker)) { event.setCancelled(true); return; }
        if (event.getEntity() instanceof Player victim && isInSafezone(victim.getLocation())) {
            event.setCancelled(true);
            return;
        }
        if (attacker != null && isInSafezone(attacker.getLocation())) {
            event.setCancelled(true);
            return;
        }
        if (attacker != null && event.getEntity() instanceof Player victim
                && attacker.getWorld().equals(victim.getWorld())
                && isArenaWorld(attacker.getWorld()) && event.getFinalDamage() > 0) {
            tagInCombat(attacker);
            tagInCombat(victim);
        }
    }

    private void enforceCombatSafezone() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            Location current = player.getLocation();
            if (!isArenaWorld(current.getWorld())) {
                lastOutsideSafezone.remove(uuid);
                continue;
            }
            if (!isInSafezone(current)) {
                lastOutsideSafezone.put(uuid, current.clone());
                continue;
            }
            if (!isCombatTagged(player)) continue;

            Location safeReturn = lastOutsideSafezone.get(uuid);
            if (safeReturn == null || !isArenaWorld(safeReturn.getWorld()) || isInSafezone(safeReturn)) {
                safeReturn = getArenaSpawn(current.getWorld());
                // If the arena spawn itself is inside the safezone, return to the nearest edge.
                safeReturn.setX(SAFEZONE_RADIUS + 1.5);
                safeReturn.setZ(0.5);
            }
            player.teleport(safeReturn);
            long now = System.currentTimeMillis();
            long lastWarning = lastCombatWarning.getOrDefault(uuid, 0L);
            if (now - lastWarning >= 1500L) {
                Long until = combatTaggedUntil.get(uuid);
                long secondsLeft = until == null ? 1L : Math.max(1L, (until - now + 999L) / 1000L);
                player.sendMessage("§cYou cannot enter the safezone while in combat! §7(" + secondsLeft + "s)");
                lastCombatWarning.put(uuid, now);
            }
        }
    }

    private void tagInCombat(Player player) {
        long durationMillis = Math.max(1L, getConfig().getLong("combat-tag.duration-seconds", 10L)) * 1000L;
        combatTaggedUntil.put(player.getUniqueId(), System.currentTimeMillis() + durationMillis);
        if (!isInSafezone(player.getLocation())) lastOutsideSafezone.put(player.getUniqueId(), player.getLocation().clone());
    }

    private boolean isCombatTagged(Player player) {
        Long until = combatTaggedUntil.get(player.getUniqueId());
        if (until == null) return false;
        if (until <= System.currentTimeMillis()) {
            combatTaggedUntil.remove(player.getUniqueId());
            lastCombatWarning.remove(player.getUniqueId());
            return false;
        }
        return true;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (event.getTo() == null || !isInSafezone(event.getTo())
                || isInSafezone(event.getFrom()) || !isCombatTagged(event.getPlayer())) return;
        event.setTo(event.getFrom());
        long now = System.currentTimeMillis();
        UUID uuid = event.getPlayer().getUniqueId();
        long lastWarning = lastCombatWarning.getOrDefault(uuid, 0L);
        if (now - lastWarning >= 1500L) {
            long secondsLeft = Math.max(1L, (combatTaggedUntil.get(uuid) - now + 999L) / 1000L);
            event.getPlayer().sendMessage("§cYou cannot enter the safezone while in combat! §7(" + secondsLeft + "s)");
            lastCombatWarning.put(uuid, now);
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        combatTaggedUntil.remove(victim.getUniqueId());
        lastCombatWarning.remove(victim.getUniqueId());
        lastOutsideSafezone.remove(victim.getUniqueId());
        if (!isArenaWorld(victim.getWorld())) return;
        // Keep arena PvP deaths from creating item/experience entities; other worlds retain normal drops.
        event.getDrops().clear();
        event.setDroppedExp(0);
        try {
            ensurePlayer(victim.getUniqueId());
            try (PreparedStatement statement = database.prepareStatement("UPDATE player_stats SET deaths = deaths + 1 WHERE uuid = ?")) {
                statement.setString(1, victim.getUniqueId().toString());
                statement.executeUpdate();
            }
            Player killer = victim.getKiller();
            if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
                ensurePlayer(killer.getUniqueId());
                try (PreparedStatement statement = database.prepareStatement("UPDATE player_stats SET kills = kills + 1 WHERE uuid = ?")) {
                    statement.setString(1, killer.getUniqueId().toString());
                    statement.executeUpdate();
                }
                int kills = getStat(killer.getUniqueId(), "kills");
                KillTag unlocked = TAGS.stream().filter(tag -> tag.kills() == kills).findFirst().orElse(null);
                if (unlocked != null && unlocked.kills() > 0)
                    killer.sendMessage("§6§lTAG UNLOCKED! §eYou unlocked " + unlocked.color() + unlocked.displayName() + "§e!");
                killer.sendMessage("§a+1 kill §7(Total: " + kills + ")");
            }
        } catch (SQLException exception) {
            getLogger().warning("Could not record kill/death: " + exception.getMessage());
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        refreshPlayerListName(player);
        // Run one tick later so other join handlers cannot leave the player at an old location.
        Bukkit.getScheduler().runTask(this, () -> {
            if (!player.isOnline()) return;
            boolean wasInWorkshop = isInWorkshop(player);
            boolean backupRestored = restoreWorkshopBackup(player);
            if (backupRestored) {
                player.setGameMode(GameMode.SURVIVAL);
                player.sendMessage("§aYour saved inventory was restored after reconnecting.");
            } else if (wasInWorkshop) {
                // Never let temporary Creative items escape if a backup was lost or unreadable.
                player.getInventory().clear();
                player.setGameMode(GameMode.SURVIVAL);
                player.sendMessage("§cYour workshop inventory backup was unavailable; temporary items were cleared for safety.");
            }
            World arena = getArenaWorld(true);
            if (arena == null) {
                getLogger().warning("Could not send joining player to arena spawn: no arena world is configured.");
                return;
            }
            Location spawn = getArenaSpawn(arena);
            arena.setSpawnLocation(spawn);
            player.setGameMode(GameMode.SURVIVAL);
            if (!player.teleport(spawn))
                getLogger().warning("Could not teleport joining player " + player.getName() + " to arena spawn.");
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (!isArenaWorld(event.getLocation().getWorld())) return;
        if (isSafezoneEnabled()) event.blockList().removeIf(block -> isInSafezone(block.getLocation()));
        for (Block block : event.blockList()) rememberOriginalBlock(block.getState());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (!isArenaWorld(event.getBlock().getWorld())) return;
        if (isSafezoneEnabled()) event.blockList().removeIf(block -> isInSafezone(block.getLocation()));
        for (Block block : event.blockList()) rememberOriginalBlock(block.getState());
    }

    // Track non-player block changes too (fluids, fire, growth, physics and falling blocks)
    // so the timed reset restores changes above and below the surface.
    @EventHandler(ignoreCancelled = true)
    public void onBlockPhysics(BlockPhysicsEvent event) {
        if (isArenaWorld(event.getBlock().getWorld())) rememberOriginalBlock(event.getBlock().getState());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockFromTo(BlockFromToEvent event) {
        if (!isArenaWorld(event.getBlock().getWorld())) return;
        Block destination = event.getToBlock();
        // Fluids are not player interactions: explicitly stop them crossing into the safezone.
        if (isSafezoneEnabled() && isInSafezone(destination.getLocation())) {
            event.setCancelled(true);
            return;
        }
        rememberOriginalBlock(event.getBlock().getState());
        rememberOriginalBlock(destination.getState());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        if (isArenaWorld(event.getBlock().getWorld())) rememberOriginalBlock(event.getBlock().getState());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockFade(BlockFadeEvent event) {
        if (isArenaWorld(event.getBlock().getWorld())) rememberOriginalBlock(event.getBlock().getState());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockGrow(BlockGrowEvent event) {
        if (isArenaWorld(event.getBlock().getWorld())) rememberOriginalBlock(event.getBlock().getState());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockSpread(BlockSpreadEvent event) {
        if (isArenaWorld(event.getBlock().getWorld())) {
            rememberOriginalBlock(event.getBlock().getState());
            rememberOriginalBlock(event.getSource().getState());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockForm(BlockFormEvent event) {
        if (isArenaWorld(event.getBlock().getWorld())) rememberOriginalBlock(event.getBlock().getState());
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        if (isArenaWorld(event.getBlock().getWorld())) rememberOriginalBlock(event.getBlock().getState());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (isInWorkshop(event.getPlayer())) return;
        if (isInSafezone(event.getBlock().getLocation())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cYou cannot break blocks in the safezone.");
            return;
        }
        rememberOriginalBlock(event.getBlock().getState());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (isInWorkshop(event.getPlayer())) return;
        if (isInSafezone(event.getBlock().getLocation())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cYou cannot place blocks in the safezone.");
            return;
        }
        rememberOriginalBlock(event.getBlockReplacedState());
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Block clicked = event.getClickedBlock();
        if (isInWorkshop(event.getPlayer())) return;
        if (isInSafezone(event.getPlayer().getLocation()) || (clicked != null && isInSafezone(clicked.getLocation())))
            event.setCancelled(true);
    }

    private Location getArenaSpawn(World world) {
        int spawnY = Math.max(world.getMinHeight(), world.getHighestBlockYAt(0, 0) + 1);
        return new Location(world, 0.5, spawnY, 0.5);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        if (!isArenaWorld(event.getPlayer().getWorld())) return;
        World world = event.getPlayer().getWorld();
        Location spawn = getArenaSpawn(world);
        world.setSpawnLocation(spawn);
        event.getPlayer().setGameMode(GameMode.SURVIVAL);
        event.setRespawnLocation(spawn);
    }
}