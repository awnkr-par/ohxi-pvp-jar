package com.ohxi.pvp.bot;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class BotCommand implements CommandExecutor {
    private final BotManager manager;

    public BotCommand(BotManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("ohxipvp.admin")) {
            sender.sendMessage("§cYou do not have permission to manage bots.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sender.sendMessage("§6§lOhxiPvP Bots");
            sender.sendMessage("§e/bot spawn [name] §7- spawn a bot using your current inventory");
            sender.sendMessage("§e/bot list §7- list active bots");
            sender.sendMessage("§e/bot remove <id|name|all> §7- remove bots");
            sender.sendMessage("§e/bot info §7- show bot AI details");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "spawn" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cOnly a player can spawn a bot because its loadout is copied from your inventory.");
                    return true;
                }
                if (args.length > 2) {
                    sender.sendMessage("§cUsage: /bot spawn [name]");
                    return true;
                }
                String name = args.length == 2 ? args[1] : null;
                var spawned = manager.spawn(player, name);
                if (spawned.isEmpty()) sender.sendMessage("§cCould not spawn a bot. The limit is 10 active bots.");
                else sender.sendMessage("§aSpawned bot §f" + spawned.get().getNpc().getName()
                        + " §7(ID " + spawned.get().getId() + ") §awith your current inventory.");
                return true;
            }
            case "list" -> {
                if (manager.getBots().isEmpty()) {
                    sender.sendMessage("§eNo active bots.");
                    return true;
                }
                sender.sendMessage("§6§lActive bots §7(" + manager.getBots().size() + "/10)");
                for (Bot bot : manager.getBots())
                    sender.sendMessage("§e#" + bot.getId() + " §f" + bot.getNpc().getName()
                            + " §7(loadout: " + bot.getOwnerName() + ")");
                return true;
            }
            case "remove" -> {
                if (args.length != 2) {
                    sender.sendMessage("§cUsage: /bot remove <id|name|all>");
                    return true;
                }
                if (args[1].equalsIgnoreCase("all")) {
                    int removed = manager.removeAll();
                    sender.sendMessage("§aRemoved " + removed + " bot(s).");
                    return true;
                }
                var bot = manager.find(args[1]);
                if (bot.isEmpty()) sender.sendMessage("§cNo bot found with that ID or name.");
                else {
                    manager.remove(bot.get().getId());
                    sender.sendMessage("§aRemoved bot §f" + bot.get().getNpc().getName() + "§a.");
                }
                return true;
            }
            case "info" -> {
                sender.sendMessage("§6§lOhxiPvP Combat AI");
                sender.sendMessage("§7Citizens player NPCs with copied inventory, armor, and offhand.");
                sender.sendMessage("§7AI: nearest-player targeting, navigation, weapon selection, melee attacks, respawn.");
                sender.sendMessage("§7Mace and spear items are recognized by material name; advanced elytra flight/dive logic is not enabled yet.");
                return true;
            }
            default -> {
                sender.sendMessage("§eUsage: /bot [spawn|list|remove|info]");
                return true;
            }
        }
    }
}
