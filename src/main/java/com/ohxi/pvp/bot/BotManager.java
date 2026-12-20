package com.ohxi.pvp.bot;

import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.event.NPCDeathEvent;
import net.citizensnpcs.api.npc.NPC;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class BotManager implements Listener {
    private static final int MAX_BOTS = 10;
    private final JavaPlugin plugin;
    private final Map<Integer, Bot> bots = new LinkedHashMap<>();
    private final BotCombatAI combatAI = new BotCombatAI(this);
    private int nextId = 1;

    public BotManager(JavaPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> bots.values().forEach(combatAI::tick), 10L, 10L);
    }

    public Optional<Bot> spawn(Player owner, String requestedName) {
        if (bots.size() >= MAX_BOTS) return Optional.empty();
        String name = sanitizeName(requestedName == null || requestedName.isBlank()
                ? "OhxiBot" + nextId : requestedName);
        Location location = owner.getLocation().clone();
        location.add(owner.getLocation().getDirection().normalize().multiply(2.0));
        location.setPitch(0);

        PlayerInventory inventory = owner.getInventory();
        BotLoadout loadout = BotLoadout.capture(inventory);
        NPC npc = CitizensAPI.getNPCRegistry().createNPC(EntityType.PLAYER, name);
        npc.setProtected(false);
        npc.data().set(NPC.Metadata.DROPS_ITEMS, false);
        if (!npc.spawn(location)) {
            npc.destroy();
            return Optional.empty();
        }
        Bot bot = new Bot(nextId++, npc, owner.getName(), loadout, location);
        applyLoadout(bot);
        bots.put(bot.getId(), bot);
        return Optional.of(bot);
    }

    private String sanitizeName(String requested) {
        String clean = requested.replaceAll("[^A-Za-z0-9_]", "");
        if (clean.isBlank()) clean = "OhxiBot" + nextId;
        return clean.substring(0, Math.min(16, clean.length()));
    }

    private void applyLoadout(Bot bot) {
        if (bot.getNpc().getEntity() instanceof Player player) {
            bot.getLoadout().apply(player.getInventory());
            bot.setEntityUuid(player.getUniqueId());
            player.setHealth(player.getMaxHealth());
            player.setFoodLevel(20);
            player.setSaturation(20);
        }
    }

    public boolean remove(int id) {
        Bot bot = bots.remove(id);
        if (bot == null) return false;
        bot.getNpc().destroy();
        return true;
    }

    public int removeAll() {
        int count = bots.size();
        for (Bot bot : new ArrayList<>(bots.values())) bot.getNpc().destroy();
        bots.clear();
        return count;
    }

    public Collection<Bot> getBots() {
        return java.util.List.copyOf(bots.values());
    }

    public Optional<Bot> find(String query) {
        try {
            int id = Integer.parseInt(query);
            return Optional.ofNullable(bots.get(id));
        } catch (NumberFormatException ignored) {
            return bots.values().stream()
                    .filter(bot -> bot.getNpc().getName().equalsIgnoreCase(query))
                    .findFirst();
        }
    }

    public boolean isBotEntity(Player player) {
        return bots.values().stream().anyMatch(bot -> bot.getEntityUuid() != null
                && bot.getEntityUuid().equals(player.getUniqueId()));
    }

    public boolean isInSafezone(Location location) {
        if (location == null || location.getWorld() == null) return true;
        if (!plugin.getConfig().getBoolean("safezone.enabled", true)) return false;
        String arenaWorld = plugin.getConfig().getString("arena.world", "");
        return location.getWorld().getName().equals(arenaWorld)
                && Math.abs(location.getBlockX()) <= 7
                && Math.abs(location.getBlockZ()) <= 7;
    }

    @EventHandler
    public void onNpcDeath(NPCDeathEvent event) {
        Bot bot = bots.values().stream()
                .filter(candidate -> candidate.getNpc().equals(event.getNPC()))
                .findFirst().orElse(null);
        if (bot == null) return;
        event.getDrops().clear();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!bots.containsKey(bot.getId())) return;
            if (bot.getNpc().spawn(bot.getSpawnLocation())) applyLoadout(bot);
        }, 60L);
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        if (bots.values().stream().noneMatch(bot -> bot.getEntityUuid() != null
                && bot.getEntityUuid().equals(event.getEntity().getUniqueId()))) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
    }

    public void shutdown() {
        removeAll();
    }
}
