package com.ohxi.pvp;

import org.bukkit.plugin.java.JavaPlugin;

public final class OhxiPvP extends JavaPlugin {

    @Override
    public void onEnable() {
        getLogger().info("OhxiPvP has been enabled.");
        getLogger().info("Next milestone: persistent player data and arena configuration.");
    }

    @Override
    public void onDisable() {
        getLogger().info("OhxiPvP has been disabled.");
    }
}
