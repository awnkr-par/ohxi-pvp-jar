package com.ohxi.pvp.bot;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Comparator;

public final class BotCombatAI {
    private final BotManager manager;

    public BotCombatAI(BotManager manager) {
        this.manager = manager;
    }

    public void tick(Bot bot) {
        if (!bot.getNpc().isSpawned() || !(bot.getNpc().getEntity() instanceof Player fighter)) return;
        Player target = findTarget(fighter);
        if (target == null) {
            bot.getNpc().getNavigator().cancelNavigation();
            return;
        }

        double distanceSquared = fighter.getLocation().distanceSquared(target.getLocation());
        if (distanceSquared > 12.25) {
            if (!bot.getNpc().getNavigator().isNavigating()
                    || (bot.getNpc().getNavigator().getEntityTarget() == null
                    || !bot.getNpc().getNavigator().getEntityTarget().getTarget().equals(target))) {
                bot.getNpc().getNavigator().setTarget(target, true);
            }
            return;
        }

        bot.getNpc().getNavigator().cancelNavigation();
        selectWeapon(fighter, target);
        long now = System.currentTimeMillis();
        if (now < bot.getNextAttackAt()) return;

        ItemStack weapon = fighter.getInventory().getItemInMainHand();
        double damage = damageFor(weapon);
        fighter.swingMainHand();
        target.damage(damage, fighter);
        bot.setNextAttackAt(now + 850L);
    }

    private Player findTarget(Player fighter) {
        World world = fighter.getWorld();
        return world.getPlayers().stream()
                .filter(player -> player.isOnline() && !player.isDead())
                .filter(player -> !player.getUniqueId().equals(fighter.getUniqueId()))
                .filter(player -> !manager.isBotEntity(player))
                .filter(player -> !manager.isInSafezone(player.getLocation()))
                .filter(player -> player.getGameMode() != org.bukkit.GameMode.SPECTATOR)
                .filter(player -> player.getLocation().distanceSquared(fighter.getLocation()) <= 48 * 48)
                .min(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(fighter.getLocation())))
                .orElse(null);
    }

    private void selectWeapon(Player fighter, Player target) {
        ItemStack[] contents = fighter.getInventory().getStorageContents();
        int bestSlot = fighter.getInventory().getHeldItemSlot();
        int bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (item == null || item.getType().isAir()) continue;
            String type = item.getType().name();
            int score = weaponScore(type, fighter.getLocation().distance(target.getLocation()));
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }
        fighter.getInventory().setHeldItemSlot(bestSlot);
    }

    private int weaponScore(String type, double distance) {
        if (type.contains("MACE")) return distance < 3.5 ? 100 : 75;
        if (type.contains("SPEAR")) return distance < 4.0 ? 90 : 80;
        if (type.contains("TRIDENT")) return 65;
        if (type.endsWith("_SWORD")) return 60;
        if (type.endsWith("_AXE")) return 55;
        return -10;
    }

    private double damageFor(ItemStack weapon) {
        if (weapon == null) return 2.0;
        String type = weapon.getType().name();
        if (type.contains("MACE")) return 7.0;
        if (type.contains("SPEAR")) return 5.5;
        if (type.contains("TRIDENT")) return 5.0;
        if (type.endsWith("_SWORD")) return 5.0;
        if (type.endsWith("_AXE")) return 5.5;
        return 2.0;
    }
}
