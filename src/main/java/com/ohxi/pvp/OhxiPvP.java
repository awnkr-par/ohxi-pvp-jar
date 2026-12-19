package com.ohxi.pvp;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class OhxiPvP extends JavaPlugin implements Listener {

    private static final int SAFEZONE_RADIUS = 2; // 5x5 blocks: -2..2 on X and Z
    private static final double ARENA_SIZE = 100.0;
    private String arenaWorldName;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        arenaWorldName = getConfig().getString("arena.world", "");
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("OhxiPvP " + getPluginMeta().getVersion() + " enabled.");
        if (arenaWorldName.isBlank()) {
            getLogger().info("Run /ohxi setup in the world you want to use as the arena.");
        } else if (Bukkit.getWorld(arenaWorldName) == null) {
            getLogger().warning("Configured arena world '" + arenaWorldName + "' is not loaded.");
        }
    }

    @Override
    public void onDisable() {
        getLogger().info("OhxiPvP disabled.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("info")) {
            sender.sendMessage("§6§lOhxi PvP §7- §f" + getPluginMeta().getVersion());
            sender.sendMessage("§7Arena: §f" + (arenaWorldName.isBlank() ? "not configured" : arenaWorldName));
            sender.sendMessage("§7Arena size: §f100x100 blocks");
            sender.sendMessage("§7Safezone: §f5x5 blocks at the center");
            if (sender.hasPermission("ohxipvp.admin")) {
                sender.sendMessage("§e/ohxi setup §7- configure this world as the arena");
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("setup")) {
            if (!sender.hasPermission("ohxipvp.admin")) {
                sender.sendMessage("§cYou don't have permission to do that.");
                return true;
            }
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Run this command in-game while standing in the arena world.");
                return true;
            }

            World world = player.getWorld();
            arenaWorldName = world.getName();
            getConfig().set("arena.world", arenaWorldName);
            getConfig().set("arena.center-x", 0.5);
            getConfig().set("arena.center-z", 0.5);
            saveConfig();

            world.getWorldBorder().setCenter(0.5, 0.5);
            world.getWorldBorder().setSize(ARENA_SIZE);
            world.getWorldBorder().setWarningDistance(5);

            int spawnY = world.getHighestBlockYAt(0, 0) + 1;
            Location centerSpawn = new Location(world, 0.5, spawnY, 0.5);
            world.setSpawnLocation(centerSpawn);

            player.sendMessage("§aOhxi PvP arena configured in §f" + world.getName() + "§a.");
            player.sendMessage("§7World border: §f100x100 §7| Safezone: §f5x5 §7(centered at block 0,0)");
            player.sendMessage("§7World spawn moved to the center safezone.");
            return true;
        }

        sender.sendMessage("§eUsage: /ohxi [info|setup]");
        return true;
    }

    private boolean isArenaWorld(World world) {
        return arenaWorldName != null && !arenaWorldName.isBlank()
                && world.getName().equals(arenaWorldName);
    }

    private boolean isInSafezone(Location location) {
        if (location == null || !isArenaWorld(location.getWorld())) {
            return false;
        }
        int x = location.getBlockX();
        int z = location.getBlockZ();
        return Math.abs(x) <= SAFEZONE_RADIUS && Math.abs(z) <= SAFEZONE_RADIUS;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim && isInSafezone(victim.getLocation())) {
            event.setCancelled(true);
            return;
        }
        if (event.getDamager() instanceof Player attacker && isInSafezone(attacker.getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (isInSafezone(event.getBlock().getLocation())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cYou cannot break blocks in the safezone.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (isInSafezone(event.getBlock().getLocation())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cYou cannot place blocks in the safezone.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Block clicked = event.getClickedBlock();
        if (isInSafezone(event.getPlayer().getLocation())
                || (clicked != null && isInSafezone(clicked.getLocation()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        if (!isArenaWorld(event.getPlayer().getWorld())) {
            return;
        }
        World world = event.getPlayer().getWorld();
        int spawnY = world.getHighestBlockYAt(0, 0) + 1;
        event.setRespawnLocation(new Location(world, 0.5, spawnY, 0.5));
    }
}
