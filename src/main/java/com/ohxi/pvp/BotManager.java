package com.ohxi.pvp;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

final class BotManager implements Listener {
    private static final int MAX_BOTS = 10;
    private final JavaPlugin plugin;
    private final NamespacedKey botKey;
    private final Map<String, Location> bots = new LinkedHashMap<>();
    private final Map<UUID, String> liveBots = new LinkedHashMap<>();
    private BukkitTask aiTask;

    BotManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.botKey = new NamespacedKey(plugin, "ohxi_bot");
    }

    void start() {
        aiTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateTargets, 10L, 10L);
    }

    void shutdown() {
        if (aiTask != null) aiTask.cancel();
        for (UUID id : liveBots.keySet()) {
            Entity entity = Bukkit.getEntity(id);
            if (entity != null) entity.remove();
        }
        liveBots.clear();
    }

    void handleCommand(org.bukkit.command.CommandSender sender, String[] args) {
        if (!sender.hasPermission("ohxipvp.admin")) {
            sender.sendMessage("§cNo permission.");
            return;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
            sender.sendMessage("§6§lOhxi bots §7(" + bots.size() + "/" + MAX_BOTS + ")");
            if (bots.isEmpty()) sender.sendMessage("§7No bots spawned. Use /bot spawn [name].");
            else bots.keySet().forEach(name -> sender.sendMessage("§e- §f" + name));
            return;
        }
        if (args[0].equalsIgnoreCase("spawn")) {
            String name = args.length > 1 ? String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)) : "OhxiBot" + (bots.size() + 1);
            if (!name.matches("[A-Za-z0-9_]{1,16}")) {
                sender.sendMessage("§cBot names must be 1-16 letters, numbers, or underscores.");
                return;
            }
            if (bots.size() >= MAX_BOTS) { sender.sendMessage("§cBot limit reached (" + MAX_BOTS + ")."); return; }
            String key = name.toLowerCase(Locale.ROOT);
            if (bots.containsKey(key)) { sender.sendMessage("§cA bot with that name already exists."); return; }
            World arena = Bukkit.getWorld(plugin.getConfig().getString("arena.world", ""));
            if (arena == null) { sender.sendMessage("§cConfigure the arena first with /ohxi setup."); return; }
            Location base = sender instanceof Player player && player.getWorld().equals(arena)
                    ? player.getLocation().clone() : arena.getSpawnLocation().clone();
            Location spawn = findSpawn(base);
            if (spawn == null) { sender.sendMessage("§cCould not find a safe bot spawn location."); return; }
            bots.put(key, spawn.clone());
            spawnBot(name, spawn);
            sender.sendMessage("§aSpawned bot §f" + name + "§a. It will hunt players in the arena.");
            return;
        }
        if (args[0].equalsIgnoreCase("remove")) {
            if (args.length != 2) { sender.sendMessage("§eUsage: /bot remove <name|all>"); return; }
            if (args[1].equalsIgnoreCase("all")) {
                int count = bots.size();
                for (UUID id : liveBots.keySet()) {
                    Entity entity = Bukkit.getEntity(id);
                    if (entity != null) entity.remove();
                }
                liveBots.clear();
                bots.clear();
                sender.sendMessage("§aRemoved " + count + " bot(s).");
                return;
            }
            String key = args[1].toLowerCase(Locale.ROOT);
            if (!bots.containsKey(key)) { sender.sendMessage("§cNo bot named " + args[1] + "."); return; }
            bots.remove(key);
            liveBots.entrySet().removeIf(entry -> {
                if (!entry.getValue().equals(key)) return false;
                Entity entity = Bukkit.getEntity(entry.getKey());
                if (entity != null) entity.remove();
                return true;
            });
            sender.sendMessage("§aRemoved bot §f" + args[1] + "§a.");
            return;
        }
        sender.sendMessage("§eUsage: /bot [list|spawn [name]|remove <name|all>]");
    }

    private Location findSpawn(Location base) {
        World world = base.getWorld();
        for (int radius = 12; radius <= 24; radius += 4) {
            Location candidate = base.clone().add(radius, 0, 0);
            candidate.setY(world.getHighestBlockYAt(candidate) + 1);
            if (candidate.getBlock().isPassable() && candidate.clone().add(0, 1, 0).getBlock().isPassable()
                    && (!plugin.getConfig().getBoolean("safezone.enabled", true)
                    || Math.abs(candidate.getBlockX()) > 7 || Math.abs(candidate.getBlockZ()) > 7))
                return candidate;
        }
        return null;
    }

    private void spawnBot(String displayName, Location location) {
        Zombie zombie = (Zombie) location.getWorld().spawnEntity(location, EntityType.ZOMBIE);
        zombie.getPersistentDataContainer().set(botKey, PersistentDataType.STRING, displayName.toLowerCase(Locale.ROOT));
        zombie.setCustomName("§c" + displayName);
        zombie.setCustomNameVisible(true);
        zombie.setAdult();
        zombie.setCanPickupItems(false);
        zombie.setRemoveWhenFarAway(false);
        zombie.setPersistent(true);
        zombie.setFireTicks(0);
        if (zombie.getAttribute(Attribute.MAX_HEALTH) != null) {
            zombie.getAttribute(Attribute.MAX_HEALTH).setBaseValue(30.0);
            zombie.setHealth(30.0);
        }
        if (zombie.getAttribute(Attribute.MOVEMENT_SPEED) != null)
            zombie.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(0.32);
        if (zombie.getAttribute(Attribute.ATTACK_DAMAGE) != null)
            zombie.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(5.0);
        EntityEquipment equipment = zombie.getEquipment();
        if (equipment != null) {
            equipment.setHelmet(new ItemStack(Material.IRON_HELMET));
            equipment.setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
            equipment.setLeggings(new ItemStack(Material.IRON_LEGGINGS));
            equipment.setBoots(new ItemStack(Material.IRON_BOOTS));
            equipment.setItemInMainHand(new ItemStack(Material.IRON_SWORD));
            equipment.setHelmetDropChance(0f);
            equipment.setChestplateDropChance(0f);
            equipment.setLeggingsDropChance(0f);
            equipment.setBootsDropChance(0f);
            equipment.setItemInMainHandDropChance(0f);
        }
        liveBots.put(zombie.getUniqueId(), displayName.toLowerCase(Locale.ROOT));
    }

    private void updateTargets() {
        for (Map.Entry<UUID, String> entry : liveBots.entrySet()) {
            Entity entity = Bukkit.getEntity(entry.getKey());
            if (!(entity instanceof Zombie zombie) || zombie.isDead()) continue;
            Player target = zombie.getWorld().getPlayers().stream()
                    .filter(Player::isOnline)
                    .filter(player -> player.getGameMode() != org.bukkit.GameMode.SPECTATOR)
                    .filter(player -> !isSafezone(player.getLocation()) && !isSafezone(zombie.getLocation()))
                    .filter(player -> player.getLocation().distanceSquared(zombie.getLocation()) <= 1600)
                    .min((a, b) -> Double.compare(a.getLocation().distanceSquared(zombie.getLocation()),
                            b.getLocation().distanceSquared(zombie.getLocation())))
                    .orElse(null);
            zombie.setTarget(target);
            if (zombie.getFireTicks() > 0) zombie.setFireTicks(0);
        }
    }

    private boolean isSafezone(Location location) {
        if (!plugin.getConfig().getBoolean("safezone.enabled", true)) return false;
        String arena = plugin.getConfig().getString("arena.world", "");
        return location.getWorld() != null && location.getWorld().getName().equals(arena)
                && Math.abs(location.getBlockX()) <= 7 && Math.abs(location.getBlockZ()) <= 7;
    }

    private String botId(Entity entity) {
        return entity.getPersistentDataContainer().get(botKey, PersistentDataType.STRING);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBotTarget(EntityTargetLivingEntityEvent event) {
        if (botId(event.getEntity()) == null) return;
        if (!(event.getTarget() instanceof Player player) || isSafezone(player.getLocation())
                || isSafezone(event.getEntity().getLocation())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBotDamage(EntityDamageByEntityEvent event) {
        if (botId(event.getDamager()) != null && event.getEntity() instanceof Player player
                && isSafezone(player.getLocation())) event.setCancelled(true);
        if (botId(event.getEntity()) != null && event.getDamager() instanceof Player player
                && isSafezone(player.getLocation())) event.setCancelled(true);
    }

    @EventHandler
    public void onBotDeath(EntityDeathEvent event) {
        String name = botId(event.getEntity());
        if (name == null || !bots.containsKey(name)) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
        liveBots.remove(event.getEntity().getUniqueId());
        Location respawn = bots.get(name).clone();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (bots.containsKey(name)) spawnBot(name, respawn);
        }, 100L);
    }
}
