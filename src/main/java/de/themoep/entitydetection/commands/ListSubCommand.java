package de.themoep.entitydetection.commands;

import de.themoep.entitydetection.EntityDetection;
import de.themoep.entitydetection.searcher.SearchResult;
import de.themoep.entitydetection.searcher.SearchType;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;

/**
 * Copyright 2016 Max Lee (https://github.com/Phoenix616/)
 * <p/>
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the Mozilla Public License as published by
 * the Mozilla Foundation, version 2.
 * <p/>
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * Mozilla Public License v2.0 for more details.
 * <p/>
 * You should have received a copy of the Mozilla Public License v2.0
 * along with this program. If not, see <http://mozilla.org/MPL/2.0/>.
 */
public class ListSubCommand extends SubCommand {
    public ListSubCommand(EntityDetection plugin) {
        this(plugin, "list");
    }

    public ListSubCommand(EntityDetection plugin, String path) {
        super(plugin, plugin.getName().toLowerCase(), path,
                "[<page> [monster|passive|misc|block|tile|all|<type>]]", "list");
    }

    @Override
    public boolean execute(CommandSender sender, String[] args) {
        SearchResult<?> result = getPlugin().getResult(sender);
        int page = 1;
        String lastName = sender.getName();
        String resultType = "";
        if(args.length > 0) {
            try {
                page = Integer.parseInt(args[0]);
            } catch(NumberFormatException e) {
                sender.sendMessage(getPlugin().getMessage(sender, "error.invalid-number", "input", args[0]));
                return false;
            }
            if(args.length > 1) {
                lastName = args[1];

                String arg = args[1];

                if(arg.endsWith("s")) {
                    arg = arg.substring(0, arg.length() - 1);
                }

                boolean found = false;
                if (!found) {
                    try {
                        result = getPlugin().getResult(EntityType.valueOf(arg.toUpperCase()).toString());
                        found = true;
                    } catch (IllegalArgumentException ignored) {}
                }
                if (!found) {
                    try {
                        result = getPlugin().getResult(Class.forName("org.bukkit.block." + arg, false, getPlugin().getServer().getClass().getClassLoader()).getSimpleName()); //TODO: This is case sensitive :(
                        found = true;
                    } catch (ClassNotFoundException ignored) {}
                }
                if (!found) {
                    try {
                        result = getPlugin().getResult(SearchType.valueOf(arg.toUpperCase()));
                        found = true;
                    } catch (IllegalArgumentException ignored) {}
                }
                if (!found) {
                    try {
                        result = getPlugin().getResult(SearchType.getByAlias(arg.toUpperCase()));
                        found = true;
                    } catch(IllegalArgumentException ignored) {}
                }
                if (!found) {
                    try {
                        result = getPlugin().getResult(Material.valueOf(arg.toUpperCase()).toString()); //TODO: This doesn't check for tile entities
                        found = true;
                    } catch (IllegalArgumentException ignored) {}
                }
                if (!found) {
                    sender.sendMessage(getPlugin().getMessage(sender, "error.invalid-type", "input", arg));
                    return false;
                }
                resultType = lastName;
            }
        }

        if(result == null) {
            sender.sendMessage(getPlugin().getMessage(sender, "error.no-result", "name", lastName));
            return true;
        }

        int pageSize = getPath().equals("chat") ? 10 : getPlugin().resultPageSize(sender);
        if (page < 1 || (page > 1 && (long) (page - 1) * pageSize >= result.getSortedEntries().size())) {
            sender.sendMessage(getPlugin().getMessage(sender, "error.no-page", "page", String.valueOf(page), "name", lastName));
            return true;
        }

        if (getPath().equals("chat")) getPlugin().sendChat(sender, result, resultType, page - 1);
        else getPlugin().send(sender, result, resultType, page - 1);
        return true;
    }
}
