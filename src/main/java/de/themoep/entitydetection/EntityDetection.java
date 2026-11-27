package de.themoep.entitydetection;

import com.tcoded.folialib.FoliaLib;
import com.tcoded.folialib.impl.PlatformScheduler;
import de.themoep.entitydetection.commands.ListSubCommand;
import de.themoep.entitydetection.commands.PluginCommandExecutor;
import de.themoep.entitydetection.commands.SearchSubCommand;
import de.themoep.entitydetection.commands.StopSubCommand;
import de.themoep.entitydetection.commands.TpSubCommand;
import de.themoep.entitydetection.commands.MenuSubCommand;
import de.themoep.entitydetection.menu.ResultMenu;
import org.bukkit.entity.Player;
import de.themoep.entitydetection.searcher.EntitySearch;
import de.themoep.entitydetection.searcher.SearchResult;
import de.themoep.entitydetection.searcher.SearchResultEntry;
import de.themoep.entitydetection.searcher.SearchType;
import de.themoep.minedown.adventure.MineDown;
import de.themoep.minedown.adventure.Replacer;
import de.themoep.utils.lang.bukkit.LanguageManager;
import de.themoep.utils.lang.LanguageConfig;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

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
public class EntityDetection extends JavaPlugin {
    private PlatformScheduler scheduler;

    private LanguageManager lang;
    private ResultMenu menu;

    private EntitySearch currentSearch;

    private Map<SearchType, SearchResult<?>> results = new ConcurrentHashMap<>();
    private Map<String, SearchResult<?>> customResults = new ConcurrentHashMap<>();
    private Map<String, SearchResult<?>> lastResultViewed = new ConcurrentHashMap<>();

    public PlatformScheduler getScheduler() {
        return scheduler;
    }

    public void onEnable() {
        FoliaLib foliaLib = new FoliaLib(this);
        scheduler = foliaLib.getScheduler();
        saveDefaultConfig();
        String language = System.getProperty("de.themoep.entitydetection.default-language",
                getConfig().getString("language", "zh_cn"));
        lang = new LanguageManager(this, language.toLowerCase(Locale.ROOT));
        if (!getConfig().getBoolean("use-player-locale", false)) {
            lang.setProvider(sender -> null);
        }
        menu = new ResultMenu(this);
        PluginCommandExecutor cmdEx = new PluginCommandExecutor(this);
        cmdEx.register(new SearchSubCommand(this));
        cmdEx.register(new TpSubCommand(this));
        cmdEx.register(new ListSubCommand(this));
        cmdEx.register(new StopSubCommand(this));
        cmdEx.register(new MenuSubCommand(this));
        cmdEx.register(new ListSubCommand(this, "chat"));
    }

    public ResultMenu getMenu() { return menu; }

    public boolean usesMenu(CommandSender sender) {
        return sender instanceof Player && getConfig().getBoolean("menu.enabled", true);
    }

    public int resultPageSize(CommandSender sender) {
        return usesMenu(sender) ? ResultMenu.PAGE_SIZE : 10;
    }

    public String getTypeName(CommandSender sender, String type) {
        String normalized = type.replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT);
        LanguageConfig<?> language = lang.getConfig(sender);
        String key = "types." + normalized;
        return language.contains(key) ? language.get(key) : Utils.enumToHumanName(type);
    }

    public String getTypeName(CommandSender sender, SearchType type) {
        return getTypeName(sender, type.name());
    }

    public String getRawMessage(CommandSender sender, String key, String... replacements) {
        String message = lang.getConfig(sender).get(key, replacements);
        // Keep text pagination in chat even when upgrading an existing language file.
        return key.startsWith("result.footer.") ? message.replace("/detect list ", "/detect chat ") : message;
    }

    public Component getMessage(CommandSender sender, String key, String... replacements) {
        return MineDown.parse(getRawMessage(sender, key, replacements));
    }

    public boolean startSearch(EntitySearch search) {
        if (currentSearch != null && currentSearch.isRunning()) {
            return false;
        }
        currentSearch = search;
        search.start();
        return true;
    }

    public boolean stopSearch(String stopper) {
        if (currentSearch == null || !currentSearch.isRunning()) {
            return false;
        }
        currentSearch.stop(stopper);
        clearCurrentSearch();
        return true;
    }

    public void addResult(SearchResult<?> result) {
        if (result.getType() == SearchType.CUSTOM && result.getSearched().size() == 1) {
            Set<String> searchedEntities = result.getSearched();
            customResults.put(searchedEntities.toArray(new String[searchedEntities.size()])[0], result);
        } else {
            results.put(result.getType(), result);
        }
    }

    public void clearCurrentSearch() {
        currentSearch = null;
    }

    public EntitySearch getCurrentSearch() {
        return currentSearch;
    }

    public void send(CommandSender sender, SearchResult<?> result) {
        send(sender, result, "", 0);
    }

    public void send(CommandSender sender, SearchResult<?> result, String resultType, int page) {
        if (usesMenu(sender)) {
            lastResultViewed.put(sender.getName(), result);
            menu.open((Player) sender, result, page);
        } else sendChat(sender, result, resultType, page);
    }

    public void sendChat(CommandSender sender, SearchResult<?> result, String resultType, int page) {
        lastResultViewed.put(sender.getName(), result);

        String dateStr = new SimpleDateFormat(getRawMessage(sender, "result.time-format")).format(new Date(result.getEndTime()));

        int start = page * 10;
        Component searchedTypes = getMessage(sender, "result.searched-types.head");
        Iterator<String> typeIter = result.getSearched().iterator();
        while (typeIter.hasNext()) {
            searchedTypes = searchedTypes.append(Component.newline())
                    .append(getMessage(sender, "result.searched-types.entry", "type", getTypeName(sender, typeIter.next())));
        }

        Component message = getMessage(sender, "result.head", "type", getTypeName(sender, result.getType()), "timestamp", dateStr, "duration", String.valueOf(result.getDuration()));
        message = Replacer.replaceIn(message, "searchedtypes", searchedTypes);

        List<? extends SearchResultEntry<?>> results = result.getSortedEntries();
        if (results.size() > 0) {
            for (int line = start; line < start + 10 && line < results.size(); line++) {
                SearchResultEntry<?> entry = results.get(line);

                Component resultLine = getMessage(sender, "result.entry",
                        "line", String.valueOf(line + 1),
                        "location", String.valueOf(entry.getLocation()),
                        "size", String.valueOf(entry.getSize())
                );

                Component entityCounts = Component.empty();
                int entitiesListed = 0;
                for(Entry<String, Integer> entityEntry : entry.getEntryCount()) {
                    entityCounts = entityCounts.append(getMessage(sender, "result.entity-count",
                            "type", getTypeName(sender, entityEntry.getKey()),
                            "count", String.valueOf(entityEntry.getValue())
                    ));

                    entitiesListed++;
                    if(entitiesListed >= 3)
                        break;
                }

                resultLine = Replacer.replaceIn(resultLine, "entitycounts", entityCounts);

                message = message.append(Component.newline()).append(resultLine);
            }

            if (results.size() > start + 10) {
                if (page == 0) {
                    message = message.append(Component.newline()).append(getMessage(sender, "result.footer.next-page-only",
                            "page", String.valueOf(page + 1),
                            "nextpage", String.valueOf(page + 2),
                            "resulttype", resultType
                    ));
                } else {
                    message = message.append(Component.newline()).append(getMessage(sender, "result.footer.pagination",
                            "page", String.valueOf(page + 1),
                            "previouspage", String.valueOf(page),
                            "nextpage", String.valueOf(page + 2),
                            "resulttype", resultType
                    ));
                }
            } else if (page > 0) {
                message = message.append(Component.newline()).append(getMessage(sender, "result.footer.previous-page-only",
                        "page", String.valueOf(page + 1),
                        "previouspage", String.valueOf(page),
                        "resulttype", resultType
                ));
            } else {
                message = message.append(Component.newline()).append(getMessage(sender, "result.footer.no-pages",
                        "page", String.valueOf(page + 1)
                ));
            }
        } else {
            message = message.append(Component.newline()).append(getMessage(sender, "result.no-entries"));
        }

        sender.sendMessage(message);
    }

    public SearchResult<?> getResult(CommandSender sender) {
        return lastResultViewed.get(sender.getName());
    }

    public SearchResult<?> getResult(String type) {
        return customResults.get(type);
    }

    public SearchResult<?> getResult(SearchType type) {
        return results.get(type);
    }
}
