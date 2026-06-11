package me.linkcommands;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class LinkCommands extends JavaPlugin implements Listener {

    private final Map<Integer, String> slotMap = new HashMap<>();

    private static final Material PANE_A = Material.CYAN_STAINED_GLASS_PANE;
    private static final Material PANE_B = Material.LIGHT_BLUE_STAINED_GLASS_PANE;

    private static final Map<String, String> TITLE_COLORS = Map.of(
        "discord", "\u00a73",
        "vote",    "\u00a7a",
        "rules",   "\u00a7b",
        "store",   "\u00a76"
    );

    @Override
    public void onEnable() {
        saveDefaultConfig();
        registerCommands();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("LinkCommands enabled! GUI + " +
            getConfig().getConfigurationSection("commands").getKeys(false).size() + " commands loaded.");
    }

    private void registerCommands() {
        FileConfiguration cfg = getConfig();
        if (!cfg.isConfigurationSection("commands")) return;

        // Register /menu
        String menuCmd = cfg.getString("menu.command", "menu");
        Objects.requireNonNull(getCommand(menuCmd)).setExecutor((sender, cmd, lbl, args) -> {
            if (sender instanceof Player p) openMenu(p);
            else sender.sendMessage(color("&cOnly players can open the menu."));
            return true;
        });

        // Register each sub-command
        for (String key : cfg.getConfigurationSection("commands").getKeys(false)) {
            String path      = "commands." + key;
            String label     = cfg.getString(path + ".command", key);
            List<String> messages = cfg.getStringList(path + ".messages");
            String permission     = cfg.getString(path + ".permission", "");
            String noPermMsg      = cfg.getString(path + ".no-permission", "&cNo permission.");

            var cmdObj = getCommand(label);
            if (cmdObj == null) { getLogger().warning("Command not in plugin.yml: " + label); continue; }
            cmdObj.setExecutor((CommandSender sender, Command c, String lbl, String[] args) -> {
                if (!permission.isEmpty() && !sender.hasPermission(permission)) {
                    sender.sendMessage(color(noPermMsg)); return true;
                }
                messages.forEach(line -> sender.sendMessage(color(line)));
                return true;
            });
        }
    }

    private void openMenu(Player player) {
        FileConfiguration cfg = getConfig();
        String title = color(cfg.getString("menu.title", "&8&lServer Menu"));
        int size = 27;
        Inventory inv = Bukkit.createInventory(null, size, title);

        // Alternating cyan/light blue across all slots
        for (int i = 0; i < size; i++) {
            inv.setItem(i, makePane(i % 2 == 0 ? PANE_A : PANE_B));
        }

        slotMap.clear();
        int[] defaultSlots = {10, 12, 14, 16};
        List<String> keys = new ArrayList<>(cfg.getConfigurationSection("commands").getKeys(false));

        for (int i = 0; i < keys.size(); i++) {
            String key  = keys.get(i);
            String path = "commands." + key;
            int slot    = cfg.getInt(path + ".gui-slot", defaultSlots[Math.min(i, defaultSlots.length - 1)]);

            String color    = TITLE_COLORS.getOrDefault(key, "\u00a7f");
            String bookName = color(cfg.getString(path + ".gui-name", color + "\u00a7l" + capitalize(key)));

            List<String> lore = new ArrayList<>();
            cfg.getStringList(path + ".gui-lore").forEach(l -> lore.add(color(l)));

            Material mat = switch (key) {
                case "rules" -> Material.BOOK;
                default      -> Material.WRITTEN_BOOK;
            };

            inv.setItem(slot, makeItem(mat, bookName, lore));
            slotMap.put(slot, key);
        }

        player.openInventory(inv);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        FileConfiguration cfg = getConfig();
        String menuTitle = color(cfg.getString("menu.title", "&8&lServer Menu"));
        if (!e.getView().getTitle().equals(menuTitle)) return;
        e.setCancelled(true);

        if (!(e.getWhoClicked() instanceof Player player)) return;
        int slot = e.getRawSlot();
        if (!slotMap.containsKey(slot)) return;

        String key        = slotMap.get(slot);
        String path       = "commands." + key;
        String permission = cfg.getString(path + ".permission", "");

        if (!permission.isEmpty() && !player.hasPermission(permission)) {
            player.sendMessage(color(cfg.getString(path + ".no-permission", "&cNo permission.")));
            return;
        }

        player.closeInventory();
        cfg.getStringList(path + ".messages").forEach(line -> player.sendMessage(color(line)));
    }

    private ItemStack makePane(Material mat) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta  = item.getItemMeta();
        meta.setDisplayName(" ");
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack makeItem(Material mat, String name, List<String> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta  = item.getItemMeta();
        meta.setDisplayName(name);
        if (!lore.isEmpty()) meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private String color(String s) { return s == null ? "" : s.replace("&", "\u00a7"); }
    private String capitalize(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }
}
