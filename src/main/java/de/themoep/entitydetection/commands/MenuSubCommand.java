package de.themoep.entitydetection.commands;

import de.themoep.entitydetection.EntityDetection;
import de.themoep.entitydetection.searcher.SearchResult;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class MenuSubCommand extends SubCommand {
    public MenuSubCommand(EntityDetection plugin) {
        super(plugin, plugin.getName().toLowerCase(), "menu", "", "list");
    }

    @Override
    public boolean execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(getPlugin().getMessage(sender, "error.player-only"));
            return true;
        }
        if (!sender.hasPermission("entitydetection.command.list")) {
            sender.sendMessage(getPlugin().getMessage(sender, "error.no-permission", "action", "menu",
                    "permission", "entitydetection.command.list"));
            return true;
        }
        SearchResult<?> result = getPlugin().getResult(sender);
        if (result == null) getPlugin().getMenu().openHome((Player) sender);
        else getPlugin().getMenu().open((Player) sender, result, 0);
        return true;
    }
}
