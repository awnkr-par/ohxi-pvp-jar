package com.ohxi.pvp.bot;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class BotLoadout {
    private final ItemStack[] storage;
    private final ItemStack[] armor;
    private final ItemStack offhand;

    private BotLoadout(PlayerInventory inventory) {
        this.storage = cloneItems(inventory.getStorageContents());
        this.armor = cloneItems(inventory.getArmorContents());
        this.offhand = cloneItem(inventory.getItemInOffHand());
    }

    public static BotLoadout capture(PlayerInventory inventory) {
        return new BotLoadout(inventory);
    }

    public void apply(PlayerInventory inventory) {
        inventory.clear();
        inventory.setStorageContents(cloneItems(storage));
        inventory.setArmorContents(cloneItems(armor));
        inventory.setItemInOffHand(cloneItem(offhand));
        inventory.setHeldItemSlot(0);
    }

    private static ItemStack[] cloneItems(ItemStack[] items) {
        ItemStack[] copy = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) copy[i] = cloneItem(items[i]);
        return copy;
    }

    private static ItemStack cloneItem(ItemStack item) {
        return item == null ? null : item.clone();
    }
}
