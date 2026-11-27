package de.themoep.entitydetection.menu;

import de.themoep.entitydetection.ChunkLocation;
import de.themoep.entitydetection.EntityDetection;
import de.themoep.entitydetection.commands.SearchSubCommand;
import de.themoep.entitydetection.searcher.SearchResult;
import de.themoep.entitydetection.searcher.SearchResultEntry;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Read-only views of completed search results. Inventory work stays on the player's scheduler. */
public final class ResultMenu implements Listener {
    public static final int PAGE_SIZE = 28;
    private final EntityDetection plugin;
    private static final int[] CONTENT = new int[PAGE_SIZE];
    static {
        int index = 0;
        for (int row = 1; row <= 4; row++) {
            for (int col = 1; col <= 7; col++) CONTENT[index++] = row * 9 + col;
        }
    }

    public ResultMenu(EntityDetection plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void openHome(Player player) {
        plugin.getScheduler().runAtEntity(player, task -> { if (permission(player, "list")) home(player); });
    }

    public void open(Player player, SearchResult<?> result, int page) {
        plugin.getScheduler().runAtEntity(player, task -> { if (permission(player, "list")) results(player, result, page); });
    }

    private Component text(Player player, String key, String... replacements) {
        return plugin.getMessage(player, "menu." + key, replacements).decoration(TextDecoration.ITALIC, false);
    }

    private ItemStack item(Player player, Material material, String title, List<Component> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(text(player, title));
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private void button(View view, Player player, int slot, Material material, String key, Runnable action) {
        view.inventory.setItem(slot, item(player, material, key, Collections.emptyList()));
        view.actions.put(slot, right -> action.run());
    }

    private View create(Player player, String title, SearchResult<?> result, int page) {
        View view = new View(player.getUniqueId(), result, page);
        view.inventory = Bukkit.createInventory(view, 54, title);
        ItemStack border = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = border.getItemMeta();
        meta.displayName(Component.text(" "));
        border.setItemMeta(meta);
        for (int slot = 0; slot < 54; slot++) view.inventory.setItem(slot, border);
        for (int slot : CONTENT) view.inventory.setItem(slot, null);
        return view;
    }

    private void home(Player player) {
        View view = create(player, plugin.getRawMessage(player, "menu.home-title"), null, 0);
        String[][] presets = {
                {"monster", "ZOMBIE_HEAD"}, {"passive", "WHEAT"}, {"item", "DIAMOND"},
                {"experience_orb", "EXPERIENCE_BOTTLE"}, {"hopper", "HOPPER"}, {"tile", "CHEST"},
                {"entity", "SPYGLASS"}, {"all", "COMPASS"}
        };
        int[] slots = {11, 13, 15, 20, 22, 24, 30, 32};
        for (int i = 0; i < presets.length; i++) {
            String type = presets[i][0];
            ItemStack stack = item(player, Material.valueOf(presets[i][1]), "scan." + type,
                    Collections.singletonList(text(player, "scan-hint")));
            view.inventory.setItem(slots[i], stack);
            view.actions.put(slots[i], right -> scan(player, new String[]{type}));
        }
        button(view, player, 45, Material.BOOK, "last-result", () -> {
            SearchResult<?> result = plugin.getResult(player);
            if (result == null) player.sendMessage(plugin.getMessage(player, "error.no-result", "name", player.getName()));
            else results(player, result, 0);
        });
        button(view, player, 49, Material.PAPER, "help", () -> {
            player.closeInventory();
            plugin.getCommand("entitydetection").execute(player, "detect", new String[]{"help"});
        });
        button(view, player, 53, Material.BARRIER, "close", player::closeInventory);
        player.openInventory(view.inventory);
    }

    private void scan(Player player, String[] types) {
        if (!permission(player, "search")) return;
        if (types.length == 1 && types[0].equals("item")) {
            try { org.bukkit.entity.EntityType.valueOf("ITEM"); }
            catch (IllegalArgumentException legacy) { types = new String[]{"dropped_item"}; }
        }
        player.closeInventory();
        new SearchSubCommand(plugin).execute(player, types);
    }

    private void results(Player player, SearchResult<?> result, int requestedPage) {
        List<? extends SearchResultEntry<?>> entries = result.getSortedEntries();
        int pages = Math.max(1, (int) (((long) entries.size() + PAGE_SIZE - 1) / PAGE_SIZE));
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        View view = create(player, plugin.getRawMessage(player, "menu.results-title",
                "page", String.valueOf(page + 1), "pages", String.valueOf(pages)), result, page);
        for (int offset = 0; offset < PAGE_SIZE && page * PAGE_SIZE + offset < entries.size(); offset++) {
            int index = page * PAGE_SIZE + offset;
            SearchResultEntry<?> entry = entries.get(index);
            List<Component> lore = new ArrayList<>();
            location(player, entry, lore);
            lore.add(text(player, "count", "count", String.valueOf(entry.getSize())));
            lore.add(Component.empty());
            int shown = 0;
            for (Map.Entry<String, Integer> count : entry.getEntryCount()) {
                if (shown++ == 8) break;
                lore.add(text(player, "type-count", "type", plugin.getTypeName(player, count.getKey()), "count", String.valueOf(count.getValue())));
            }
            if (entry.getEntryCount().size() > 8) lore.add(text(player, "more-types-left-click", "count", String.valueOf(entry.getEntryCount().size() - 8)));
            lore.add(Component.empty());
            lore.add(text(player, "left-click-details"));
            lore.add(text(player, "right-click-teleport"));
            ItemStack stack = item(player, icon(entry), "entry", lore);
            ItemMeta meta = stack.getItemMeta();
            meta.displayName(text(player, "entry", "rank", String.valueOf(index + 1), "count", String.valueOf(entry.getSize())));
            stack.setItemMeta(meta);
            view.inventory.setItem(CONTENT[offset], stack);
            view.actions.put(CONTENT[offset], right -> {
                if (!right) details(player, result, index, page, 0);
                else if (permission(player, "tp")) {
                    player.closeInventory();
                    teleport(player, result, index);
                }
            });
        }
        if (entries.isEmpty()) view.inventory.setItem(22, item(player, Material.GLASS_BOTTLE, "empty",
                Collections.singletonList(text(player, "loaded-only"))));
        navigation(view, player, page, pages, p -> results(player, result, p));
        button(view, player, 46, Material.OAK_DOOR, "home", () -> home(player));
        long total = entries.stream().mapToLong(SearchResultEntry::getSize).sum();
        button(view, player, 47, Material.CLOCK, "rescan", () -> {
            List<String> filters = new ArrayList<>(result.getSearched());
            if (result instanceof de.themoep.entitydetection.searcher.WGSearchResult) filters.add("--regions");
            scan(player, filters.toArray(new String[0]));
        });
        String date = new SimpleDateFormat(plugin.getRawMessage(player, "result.time-format")).format(new Date(result.getEndTime()));
        view.inventory.setItem(49, item(player, Material.BOOK, "summary", java.util.Arrays.asList(
                text(player, "summary-count", "entries", String.valueOf(entries.size()), "total", String.valueOf(total)),
                text(player, "snapshot", "time", date), text(player, "loaded-only"))));
        button(view, player, 50, Material.PAPER, "chat", () -> {
            player.closeInventory();
            plugin.sendChat(player, result, "", (int) (((long) page * PAGE_SIZE) / 10));
        });
        button(view, player, 51, Material.BARRIER, "close", player::closeInventory);
        player.openInventory(view.inventory);
    }

    private void details(Player player, SearchResult<?> result, int index, int returnPage, int requestedPage) {
        SearchResultEntry<?> entry = result.getSortedEntries().get(index);
        List<Map.Entry<String, Integer>> types = entry.getEntryCount();
        int pages = Math.max(1, (int) (((long) types.size() + PAGE_SIZE - 1) / PAGE_SIZE));
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        View view = create(player, plugin.getRawMessage(player, "menu.details-title", "rank", String.valueOf(index + 1),
                "page", String.valueOf(page + 1), "pages", String.valueOf(pages)), result, returnPage);
        for (int offset = 0; offset < PAGE_SIZE && page * PAGE_SIZE + offset < types.size(); offset++) {
            Map.Entry<String, Integer> type = types.get(page * PAGE_SIZE + offset);
            ItemStack stack = new ItemStack(material(type.getKey(), Material.NAME_TAG));
            ItemMeta meta = stack.getItemMeta();
            meta.displayName(text(player, "type-count", "type", plugin.getTypeName(player, type.getKey()), "count", String.valueOf(type.getValue())));
            meta.lore(Collections.singletonList(text(player, "type-id", "id", type.getKey())));
            stack.setItemMeta(meta);
            view.inventory.setItem(CONTENT[offset], stack);
        }
        navigation(view, player, page, pages, p -> details(player, result, index, returnPage, p));
        button(view, player, 46, Material.OAK_DOOR, "back", () -> results(player, result, returnPage));
        button(view, player, 49, Material.ENDER_PEARL, "teleport", () -> {
            if (permission(player, "tp")) {
                player.closeInventory();
                teleport(player, result, index);
            }
        });
        button(view, player, 51, Material.BARRIER, "close", player::closeInventory);
        player.openInventory(view.inventory);
    }

    private void navigation(View view, Player player, int page, int pages, java.util.function.IntConsumer open) {
        if (page > 0) button(view, player, 45, Material.ARROW, "previous", () -> open.accept(page - 1));
        if (page + 1 < pages) button(view, player, 53, Material.ARROW, "next", () -> open.accept(page + 1));
    }

    private void location(Player player, SearchResultEntry<?> entry, List<Component> lore) {
        if (entry.getLocation() instanceof ChunkLocation) {
            ChunkLocation chunk = (ChunkLocation) entry.getLocation();
            lore.add(text(player, "world", "world", chunk.getWorld()));
            lore.add(text(player, "chunk", "x", String.valueOf(chunk.getX()), "z", String.valueOf(chunk.getZ())));
            lore.add(text(player, "block", "x", String.valueOf(((long) chunk.getX() << 4) + 8), "z", String.valueOf(((long) chunk.getZ() << 4) + 8)));
        } else lore.add(text(player, "location", "location", entry.getLocation().toString()));
    }

    private Material icon(SearchResultEntry<?> entry) {
        return entry.getEntryCount().isEmpty() ? Material.MAP : material(entry.getEntryCount().get(0).getKey(), Material.MAP);
    }

    private Material material(String type, Material fallback) {
        if (type.equals("ITEM") || type.equals("DROPPED_ITEM")) return Material.CHEST;
        if (type.equals("EXPERIENCE_ORB")) return Material.EXPERIENCE_BOTTLE;
        Material material = Material.matchMaterial(type);
        if (material == null || !material.isItem() || material.isAir()) material = Material.matchMaterial(type + "_SPAWN_EGG");
        return material == null || !material.isItem() || material.isAir() ? fallback : material;
    }

    private boolean permission(Player player, String action) {
        if (player.hasPermission("entitydetection.command") && player.hasPermission("entitydetection.command." + action)) return true;
        player.sendMessage(plugin.getMessage(player, "error.no-permission", "action", action,
                "permission", "entitydetection.command." + action));
        return false;
    }

    private <T> void teleport(Player player, SearchResult<T> result, int index) {
        result.teleport(player, result.getSortedEntries().get(index), index + 1);
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof View)) return;
        event.setCancelled(true);
        View view = (View) top.getHolder();
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        if (!view.owner.equals(player.getUniqueId()) || event.getRawSlot() < 0 || event.getRawSlot() >= top.getSize()) return;
        if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.RIGHT) return;
        java.util.function.Consumer<Boolean> action = view.actions.get(event.getRawSlot());
        if (action == null || view.pending) return;
        view.pending = true;
        plugin.getScheduler().runAtEntity(player, task -> {
            view.pending = false;
            if (player.getOpenInventory().getTopInventory().getHolder() != view) return;
            if (!permission(player, "list")) return;
            action.accept(event.getClick() == ClickType.RIGHT);
        });
    }

    @EventHandler
    public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof View) event.setCancelled(true);
    }

    private static final class View implements InventoryHolder {
        private final UUID owner;
        private final SearchResult<?> result;
        private final int page;
        private final Map<Integer, java.util.function.Consumer<Boolean>> actions = new HashMap<>();
        private Inventory inventory;
        private boolean pending;
        private View(UUID owner, SearchResult<?> result, int page) { this.owner = owner; this.result = result; this.page = page; }
        @Override public Inventory getInventory() { return inventory; }
    }
}
