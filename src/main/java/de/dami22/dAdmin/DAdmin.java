package de.dami22.dAdmin;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Collections;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.player.PlayerMoveEvent;
import java.util.Date;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import java.util.Iterator;
import org.bukkit.event.EventPriority;
import org.bukkit.event.EventHandler;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.inventory.ItemStack;
import java.util.Collection;
import org.bukkit.BanEntry;
import java.util.ArrayList;
import org.bukkit.BanList;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import java.util.regex.Matcher;
import net.md_5.bungee.api.ChatColor;
import java.util.regex.Pattern;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.Bukkit;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.function.Function;
import java.util.Comparator;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import org.bukkit.Material;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;
import org.bukkit.command.TabCompleter;
import org.bukkit.command.CommandExecutor;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public class DAdmin extends JavaPlugin implements Listener, CommandExecutor, TabCompleter
{
    private String prefix;
    private final Set<UUID> frozenPlayers;
    private final Set<UUID> mutedPlayers;
    private final Set<UUID> vanishedPlayers;
    private final Map<UUID, BanContext> pendingBans;
    private final Map<UUID, GiveContext> pendingGives;
    private final Map<UUID, SearchContext> activeSearch;
    private final Map<UUID, PlayerSearchContext> activePlayerSearch;
    private List<Material> allItems;
    private static final boolean IS_FOLIA;
    
    public DAdmin() {
        this.frozenPlayers = new HashSet<UUID>();
        this.mutedPlayers = new HashSet<UUID>();
        this.vanishedPlayers = new HashSet<UUID>();
        this.pendingBans = new HashMap<UUID, BanContext>();
        this.pendingGives = new HashMap<UUID, GiveContext>();
        this.activeSearch = new HashMap<UUID, SearchContext>();
        this.activePlayerSearch = new HashMap<UUID, PlayerSearchContext>();
    }
    
    public void onEnable() {
        this.saveDefaultConfig();
        this.loadSettings();
        this.allItems = Arrays.stream(Material.values()).filter(Material::isItem).filter(m -> !m.isLegacy() && m != Material.AIR).sorted(Comparator.comparing((Function<? super Material, ? extends Comparable>)Enum::name)).collect((Collector<? super Material, ?, List<Material>>)Collectors.toList());
        this.getCommand("admin").setExecutor((CommandExecutor)this);
        this.getCommand("admin").setTabCompleter((TabCompleter)this);
        Bukkit.getPluginManager().registerEvents((Listener)this, (Plugin)this);
        Bukkit.getConsoleSender().sendMessage("§e[DAdmin] §fSystem mit Folia-Support, Mute & Vanish aktiviert.");
    }
    
    private void loadSettings() {
        this.reloadConfig();
        this.prefix = this.t(this.getConfig().getString("prefix", "&#FFD700&lADMIN &8» "));
    }
    
    private void runForPlayer(final Player player, final Runnable task) {
        if (DAdmin.IS_FOLIA) {
            player.getScheduler().run((Plugin)this, st -> task.run(), (Runnable)null);
        }
        else {
            Bukkit.getScheduler().runTask((Plugin)this, task);
        }
    }
    
    private void runGlobal(final Runnable task) {
        if (DAdmin.IS_FOLIA) {
            Bukkit.getGlobalRegionScheduler().run((Plugin)this, st -> task.run());
        }
        else {
            Bukkit.getScheduler().runTask((Plugin)this, task);
        }
    }
    
    private String t(final String msg) {
        if (msg == null) {
            return "";
        }
        final Matcher m = Pattern.compile("&#([A-Fa-f0-9]{6})").matcher(msg);
        final StringBuilder sb = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sb, ChatColor.of("#" + m.group(1)).toString());
        }
        m.appendTail(sb);
        return ChatColor.translateAlternateColorCodes('&', sb.toString());
    }
    
    private String msg(final String key) {
        return this.t(this.prefix + this.getConfig().getString("messages." + key, "&c[" + key));
    }
    
    private String msgRaw(final String key) {
        return this.t(this.getConfig().getString("messages." + key, "&c[" + key));
    }
    
    private String gui(final String key) {
        return this.t(this.getConfig().getString("gui." + key, "&c[" + key));
    }
    
    private List<String> guiList(final String key) {
        return (List)this.getConfig().getStringList("gui." + key).stream().map(this::t).collect(Collectors.toList());
    }
    
    public boolean onCommand(final CommandSender sender, final Command cmd, final String label, final String[] args) {
        if (!(sender instanceof Player)) {
            return true;
        }
        final Player p = (Player)sender;
        if (!p.hasPermission("dadmin.use") && !p.isOp()) {
            p.sendMessage(this.msg("no-permission"));
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            this.loadSettings();
            p.sendMessage(this.msg("reload"));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1.0f, 1.5f);
            return true;
        }
        this.runForPlayer(p, () -> this.openMainMenu(p));
        return true;
    }
    
    public void openMainMenu(final Player player) {
        final Inventory inv = Bukkit.createInventory((InventoryHolder)null, 36, this.gui("main-title"));
        for (int i = 0; i < 36; ++i) {
            inv.setItem(i, this.glass());
        }
        inv.setItem(10, this.createItem(Material.TNT, this.gui("button-ban-name"), this.gui("button-ban-lore")));
        inv.setItem(11, this.createItem(Material.NETHERITE_AXE, this.gui("button-kick-name"), this.gui("button-kick-lore")));
        inv.setItem(12, this.createItem(Material.COMMAND_BLOCK, this.gui("button-op-name"), this.gui("button-op-lore")));
        inv.setItem(13, this.createItem(Material.CHEST, this.gui("button-inv-name"), this.gui("button-inv-lore")));
        inv.setItem(14, this.createItem(Material.COMPASS, this.gui("button-tp-name"), this.gui("button-tp-lore")));
        inv.setItem(15, this.createItem(Material.GOLD_INGOT, this.gui("button-give-name"), this.gui("button-give-lore")));
        inv.setItem(16, this.createItem(Material.ICE, this.gui("button-freeze-name"), this.gui("button-freeze-lore")));
        inv.setItem(20, this.createItem(Material.NAME_TAG, this.gui("button-mute-name"), this.gui("button-mute-lore")));
        inv.setItem(24, this.createItem(Material.ENDER_EYE, this.gui("button-vanish-name"), this.gui("button-vanish-lore")));
        player.openInventory(inv);
    }
    
    public void openPlayerSelection(final Player player, final String action, final int page, final String filter) {
        final String base = this.t(this.getConfig().getString("gui.player-select-title", "&8W\u00e4hle: %action%").replace("%action%", action));
        final Inventory inv = Bukkit.createInventory((InventoryHolder)null, 54, base + " §7(S." + (page + 1));
        final List<Player> players = Bukkit.getOnlinePlayers().stream().filter(p -> filter == null || p.getName().toLowerCase().contains(filter.toLowerCase())).collect((Collector<? super Object, ?, List<Player>>)Collectors.toList());
        final List<String> lore = this.guiList("player-selection-lore");
        for (int start = page * 27, i = 0; i < 27 && start + i < players.size(); ++i) {
            inv.setItem(i, this.createHead(players.get(start + i), lore));
        }
        for (int i = 45; i < 54; ++i) {
            inv.setItem(i, this.glass());
        }
        inv.setItem(45, this.createItem(Material.OAK_SIGN, this.gui("player-search-button-name"), this.gui("player-search-button-lore")));
        if (page > 0) {
            inv.setItem(48, this.createItem(Material.ARROW, this.gui("prev-page").replace("%page%", String.valueOf(page)), new String[0]));
        }
        inv.setItem(49, this.createItem(Material.RED_STAINED_GLASS_PANE, this.gui("back-button"), new String[0]));
        if ((page + 1) * 27 < players.size()) {
            inv.setItem(50, this.createItem(Material.ARROW, this.gui("next-page").replace("%page%", String.valueOf(page + 2)), new String[0]));
        }
        final List<String> banBtnLore = this.guiList("ban-list-button-lore");
        inv.setItem(53, this.createItemWithLore(Material.BOOK, this.gui("ban-list-button-name"), banBtnLore));
        player.openInventory(inv);
    }
    
    public void openBanList(final Player player) {
        final Inventory inv = Bukkit.createInventory((InventoryHolder)null, 54, this.gui("banlist-title"));
        final List<BanEntry> bans = new ArrayList<BanEntry>(Bukkit.getBanList(BanList.Type.NAME).getBanEntries());
        final List<String> entryLore = this.guiList("ban-entry-lore");
        for (int i = 0; i < Math.min(bans.size(), 45); ++i) {
            final BanEntry entry = bans.get(i);
            final ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            final SkullMeta meta = (SkullMeta)head.getItemMeta();
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(entry.getTarget()));
            meta.setDisplayName(this.t("&e" + entry.getTarget()));
            meta.setLore((List)entryLore.stream().map(line -> line.replace("%reason%", (entry.getReason() == null) ? "Kein Grund" : entry.getReason()).replace("%source%", (entry.getSource() == null) ? "Unbekannt" : entry.getSource()).replace("%expiry%", (entry.getExpiration() == null) ? "Permanent" : entry.getExpiration().toString())).collect((Collector<? super Object, ?, List<? super Object>>)Collectors.toList()));
            head.setItemMeta((ItemMeta)meta);
            inv.setItem(i, head);
        }
        for (int i = 45; i < 54; ++i) {
            inv.setItem(i, this.glass());
        }
        inv.setItem(49, this.createItem(Material.RED_STAINED_GLASS_PANE, this.gui("banlist-back-button"), new String[0]));
        player.openInventory(inv);
    }
    
    public void openItemCatalog(final Player player, final Player target, final int page, final String filter) {
        final String title = this.t(this.getConfig().getString("gui.catalog-title", "&8Katalog: %target% &8(S.%page%)").replace("%target%", target.getName()).replace("%page%", String.valueOf(page + 1)));
        final Inventory inv = Bukkit.createInventory((InventoryHolder)null, 54, title);
        final List<Material> list = (List<Material>)((filter == null || filter.isEmpty()) ? this.allItems : ((List<? super Object>)this.allItems.stream().filter(m -> m.name().toLowerCase().contains(filter.toLowerCase())).collect((Collector<? super Object, ?, List<? super Object>>)Collectors.toList())));
        final List<String> itemLore = this.guiList("item-lore");
        for (int start = page * 45, i = 0; i < 45 && start + i < list.size(); ++i) {
            final Material mat = list.get(start + i);
            inv.setItem(i, this.createItemWithLore(mat, this.t("&f" + mat.name()), itemLore));
        }
        for (int i = 45; i < 54; ++i) {
            inv.setItem(i, this.glass());
        }
        inv.setItem(45, this.createItem(Material.OAK_SIGN, this.gui("search-button"), new String[0]));
        if (page > 0) {
            inv.setItem(48, this.createItem(Material.ARROW, this.gui("prev-page").replace("%page%", String.valueOf(page)), new String[0]));
        }
        inv.setItem(49, this.createItem(Material.RED_STAINED_GLASS_PANE, this.gui("main-menu-button"), new String[0]));
        if ((page + 1) * 45 < list.size()) {
            inv.setItem(50, this.createItem(Material.ARROW, this.gui("next-page").replace("%page%", String.valueOf(page + 2)), new String[0]));
        }
        player.openInventory(inv);
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(final InventoryClickEvent event) {
        final HumanEntity whoClicked = event.getWhoClicked();
        if (!(whoClicked instanceof Player)) {
            return;
        }
        final Player player = (Player)whoClicked;
        final String title = event.getView().getTitle();
        final ItemStack item = event.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) {
            return;
        }
        if (title.equals(this.gui("banlist-title"))) {
            event.setCancelled(true);
            if (event.getRawSlot() == 49) {
                this.openMainMenu(player);
                return;
            }
            if (item.getType() == Material.PLAYER_HEAD) {
                final String targetName = ChatColor.stripColor(item.getItemMeta().getDisplayName());
                Bukkit.getBanList(BanList.Type.NAME).pardon(targetName);
                player.sendMessage(this.t(this.prefix + this.getConfig().getString("messages.unban-success", "&a%target% entbannt.").replace("%target%", targetName)));
                this.openBanList(player);
            }
        }
        else {
            if (title.equals(this.gui("main-title"))) {
                event.setCancelled(true);
                final int slot = event.getRawSlot();
                if (slot == 10) {
                    this.openPlayerSelection(player, "Ban", 0, null);
                }
                else if (slot == 11) {
                    this.openPlayerSelection(player, "Kick", 0, null);
                }
                else if (slot == 12) {
                    this.openPlayerSelection(player, "OP", 0, null);
                }
                else if (slot == 13) {
                    this.openPlayerSelection(player, "Inv", 0, null);
                }
                else if (slot == 14) {
                    this.openPlayerSelection(player, "TP", 0, null);
                }
                else if (slot == 15) {
                    this.openPlayerSelection(player, "Give", 0, null);
                }
                else if (slot == 16) {
                    this.openPlayerSelection(player, "Freeze", 0, null);
                }
                else if (slot == 20) {
                    this.openPlayerSelection(player, "Mute", 0, null);
                }
                else if (slot == 24) {
                    this.toggleVanish(player);
                }
                return;
            }
            final String playerSelectBase = this.t(this.getConfig().getString("gui.player-select-title", "&8W\u00e4hle: %action%").split("%")[0]);
            if (!title.startsWith(playerSelectBase)) {
                final String catalogBase = this.t(this.getConfig().getString("gui.catalog-title", "&8Katalog: %target%").split("%")[0]);
                if (title.startsWith(catalogBase)) {
                    event.setCancelled(true);
                    final int slot2 = event.getRawSlot();
                    final String clean = ChatColor.stripColor(title);
                    final String targetName2 = clean.split(": ")[1].split(" ")[0];
                    final Player target = Bukkit.getPlayer(targetName2);
                    final int page = Integer.parseInt(clean.split("S\\.")[1].replace(")", "")) - 1;
                    if (slot2 == 49) {
                        this.openMainMenu(player);
                        return;
                    }
                    if (slot2 == 45) {
                        this.activeSearch.put(player.getUniqueId(), new SearchContext(target, 0));
                        player.closeInventory();
                        player.sendMessage(this.msg("enter-search"));
                        return;
                    }
                    if (slot2 == 48 && page > 0) {
                        this.openItemCatalog(player, target, page - 1, null);
                        return;
                    }
                    if (slot2 == 50) {
                        this.openItemCatalog(player, target, page + 1, null);
                        return;
                    }
                    if (slot2 < 45 && target != null) {
                        this.pendingGives.put(player.getUniqueId(), new GiveContext(target, item.getType()));
                        player.closeInventory();
                        player.sendMessage(this.t(this.prefix + this.getConfig().getString("messages.enter-amount", "&7Menge:").replace("%item%", item.getType().name())));
                    }
                }
                return;
            }
            event.setCancelled(true);
            final int slot3 = event.getRawSlot();
            final String clean2 = ChatColor.stripColor(title);
            final String action = clean2.split(":")[1].split("\\(")[0].trim();
            final int page2 = Integer.parseInt(clean2.split("S\\.")[1].replace(")", "")) - 1;
            if (slot3 == 53) {
                this.openBanList(player);
                return;
            }
            if (slot3 == 49) {
                this.openMainMenu(player);
                return;
            }
            if (slot3 == 45) {
                this.activePlayerSearch.put(player.getUniqueId(), new PlayerSearchContext(action));
                player.closeInventory();
                player.sendMessage(this.msg("enter-player-search"));
                return;
            }
            if (slot3 == 48 && page2 > 0) {
                this.openPlayerSelection(player, action, page2 - 1, null);
                return;
            }
            if (slot3 == 50) {
                this.openPlayerSelection(player, action, page2 + 1, null);
                return;
            }
            final ItemMeta itemMeta = item.getItemMeta();
            if (itemMeta instanceof final SkullMeta sm) {
                final Player target2 = Bukkit.getPlayer(sm.getOwningPlayer().getUniqueId());
                if (target2 != null) {
                    this.runAdminAction(player, target2, action);
                }
            }
        }
    }
    
    private void runAdminAction(final Player admin, final Player target, final String action) {
        switch (action) {
            case "Freeze": {
                if (this.frozenPlayers.contains(target.getUniqueId())) {
                    this.frozenPlayers.remove(target.getUniqueId());
                    admin.sendMessage(this.t(this.prefix + this.getConfig().getString("messages.freeze-off", "&a%target% aufgetaut.").replace("%target%", target.getName())));
                }
                else {
                    this.frozenPlayers.add(target.getUniqueId());
                    admin.sendMessage(this.t(this.prefix + this.getConfig().getString("messages.freeze-on", "&b%target% eingefroren.").replace("%target%", target.getName())));
                    this.runForPlayer(target, () -> target.sendMessage(this.msg("freeze-message")));
                }
                admin.closeInventory();
                break;
            }
            case "Mute": {
                if (this.mutedPlayers.contains(target.getUniqueId())) {
                    this.mutedPlayers.remove(target.getUniqueId());
                    admin.sendMessage(this.t(this.prefix + this.getConfig().getString("messages.mute-off", "&a%target% entmutet.").replace("%target%", target.getName())));
                    this.runForPlayer(target, () -> target.sendMessage(this.msg("mute-off-target")));
                }
                else {
                    this.mutedPlayers.add(target.getUniqueId());
                    admin.sendMessage(this.t(this.prefix + this.getConfig().getString("messages.mute-on", "&c%target% gemutet.").replace("%target%", target.getName())));
                    this.runForPlayer(target, () -> target.sendMessage(this.msg("mute-on-target")));
                }
                admin.closeInventory();
                break;
            }
            case "Kick": {
                target.kickPlayer(this.msgRaw("kick-screen"));
                break;
            }
            case "OP": {
                this.runGlobal(() -> {
                    target.setOp(!target.isOp());
                    final String key = target.isOp() ? "op-given" : "op-removed";
                    admin.sendMessage(this.t(this.prefix + this.getConfig().getString("messages." + key, "").replace("%target%", target.getName())));
                    return;
                });
                break;
            }
            case "Inv": {
                admin.openInventory((Inventory)target.getInventory());
                break;
            }
            case "TP": {
                this.runForPlayer(admin, () -> {
                    admin.teleport(target.getLocation());
                    admin.sendMessage(this.t(this.prefix + this.getConfig().getString("messages.tp-success", "&7Teleportiert zu %target%.").replace("%target%", target.getName())));
                    return;
                });
                break;
            }
            case "Give": {
                this.openItemCatalog(admin, target, 0, null);
                break;
            }
            case "Ban": {
                this.pendingBans.put(admin.getUniqueId(), new BanContext(target, null));
                admin.closeInventory();
                admin.sendMessage(this.msg("enter-ban-time"));
                break;
            }
        }
    }
    
    private void toggleVanish(final Player admin) {
        if (this.vanishedPlayers.contains(admin.getUniqueId())) {
            this.vanishedPlayers.remove(admin.getUniqueId());
            for (final Player online : Bukkit.getOnlinePlayers()) {
                online.showPlayer((Plugin)this, admin);
            }
            admin.closeInventory();
            admin.sendMessage(this.msg("vanish-off"));
            admin.playSound(admin.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.0f);
        }
        else {
            this.vanishedPlayers.add(admin.getUniqueId());
            for (final Player online : Bukkit.getOnlinePlayers()) {
                if (!online.hasPermission("dadmin.use") && !online.isOp()) {
                    online.hidePlayer((Plugin)this, admin);
                }
            }
            admin.closeInventory();
            admin.sendMessage(this.msg("vanish-on"));
            admin.playSound(admin.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 2.0f);
        }
    }
    
    @EventHandler
    public void onPlayerJoin(final PlayerJoinEvent event) {
        final Player joined = event.getPlayer();
        for (final UUID uuid : this.vanishedPlayers) {
            final Player vanished = Bukkit.getPlayer(uuid);
            if (vanished != null && !joined.hasPermission("dadmin.use") && !joined.isOp()) {
                joined.hidePlayer((Plugin)this, vanished);
            }
        }
    }
    
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChat(final AsyncPlayerChatEvent event) {
        final Player p = event.getPlayer();
        final UUID uuid = p.getUniqueId();
        if (this.mutedPlayers.contains(uuid)) {
            event.setCancelled(true);
            p.sendMessage(this.msg("muted"));
            return;
        }
        if (this.activePlayerSearch.containsKey(uuid)) {
            event.setCancelled(true);
            final PlayerSearchContext psc = this.activePlayerSearch.remove(uuid);
            this.runForPlayer(p, () -> this.openPlayerSelection(p, psc.action, 0, event.getMessage()));
        }
        else if (this.activeSearch.containsKey(uuid)) {
            event.setCancelled(true);
            final SearchContext sc = this.activeSearch.remove(uuid);
            this.runForPlayer(p, () -> this.openItemCatalog(p, sc.target, 0, event.getMessage()));
        }
        else if (this.pendingGives.containsKey(uuid)) {
            event.setCancelled(true);
            final GiveContext gc = this.pendingGives.remove(uuid);
            try {
                final int amount = Integer.parseInt(event.getMessage());
                this.runForPlayer(gc.target, () -> {
                    gc.target.getInventory().addItem(new ItemStack[] { new ItemStack(gc.material, amount) });
                    p.sendMessage(this.t(this.prefix + this.getConfig().getString("messages.give-success", "").replace("%amount%", String.valueOf(amount)).replace("%item%", gc.material.name()).replace("%target%", gc.target.getName())));
                });
            }
            catch (final Exception e) {
                p.sendMessage(this.msg("invalid-number"));
            }
        }
        else if (this.pendingBans.containsKey(uuid)) {
            event.setCancelled(true);
            final BanContext bc = this.pendingBans.get(uuid);
            if (bc.time == null) {
                final String input = event.getMessage();
                if (this.parseBanTime(input) == null && !input.equalsIgnoreCase("perm") && !input.equalsIgnoreCase("permanent")) {
                    p.sendMessage(this.msg("invalid-time-format"));
                    return;
                }
                bc.time = input;
                p.sendMessage(this.msg("enter-ban-reason"));
            }
            else {
                this.pendingBans.remove(uuid);
                final String reason = event.getMessage();
                this.runGlobal(() -> {
                    final Date expiry = this.parseBanTime(bc.time);
                    Bukkit.getBanList(BanList.Type.NAME).addBan(bc.target.getName(), reason, expiry, p.getName());
                    bc.target.kickPlayer(this.t(this.getConfig().getString("messages.ban-screen", "&cGebannt!\n&7Grund: %reason%").replace("%reason%", reason)));
                    p.sendMessage(this.t(this.prefix + this.getConfig().getString("messages.ban-success", "&a%target% gebannt.").replace("%target%", bc.target.getName())));
                });
            }
        }
    }
    
    @EventHandler
    public void onMove(final PlayerMoveEvent e) {
        if (this.frozenPlayers.contains(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }
    
    private Date parseBanTime(final String input) {
        if (input.equalsIgnoreCase("perm") || input.equalsIgnoreCase("permanent")) {
            return null;
        }
        long ms = System.currentTimeMillis();
        try {
            final long number = Long.parseLong(input.replaceAll("[^0-9]", ""));
            if (input.endsWith("s")) {
                ms += number * 1000L;
            }
            else if (input.endsWith("m")) {
                ms += number * 60000L;
            }
            else if (input.endsWith("h")) {
                ms += number * 3600000L;
            }
            else if (input.endsWith("d")) {
                ms += number * 86400000L;
            }
            else {
                if (!input.endsWith("w")) {
                    return null;
                }
                ms += number * 604800000L;
            }
        }
        catch (final Exception e) {
            return null;
        }
        return new Date(ms);
    }
    
    private ItemStack glass() {
        return this.createItem(Material.BLACK_STAINED_GLASS_PANE, " ", new String[0]);
    }
    
    private ItemStack createItem(final Material mat, final String name, final String... singleLore) {
        final ItemStack item = new ItemStack(mat);
        final ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(this.t(name));
            meta.setLore((List)Arrays.stream(singleLore).map((Function<? super String, ?>)this::t).collect((Collector<? super Object, ?, List<? super Object>>)Collectors.toList()));
            item.setItemMeta(meta);
        }
        return item;
    }
    
    private ItemStack createItemWithLore(final Material mat, final String name, final List<String> lore) {
        final ItemStack item = new ItemStack(mat);
        final ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(this.t(name));
            meta.setLore((List)lore.stream().map((Function<? super Object, ?>)this::t).collect((Collector<? super Object, ?, List<? super Object>>)Collectors.toList()));
            item.setItemMeta(meta);
        }
        return item;
    }
    
    private ItemStack createHead(final Player target, final List<String> lore) {
        final ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        final SkullMeta meta = (SkullMeta)head.getItemMeta();
        meta.setOwningPlayer((OfflinePlayer)target);
        meta.setDisplayName(this.t("&e" + target.getName()));
        meta.setLore((List)lore.stream().map(line -> this.t(line.replace("%target%", target.getName()))).collect((Collector<? super Object, ?, List<? super Object>>)Collectors.toList()));
        head.setItemMeta((ItemMeta)meta);
        return head;
    }
    
    public List<String> onTabComplete(final CommandSender s, final Command c, final String l, final String[] args) {
        return (args.length == 1) ? Collections.singletonList("reload") : Collections.emptyList();
    }
    
    static {
        boolean folia = false;
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            folia = true;
        }
        catch (final ClassNotFoundException ex) {}
        IS_FOLIA = folia;
    }
    
    private static class BanContext
    {
        Player target;
        String time;
        
        BanContext(final Player t, final String ti) {
            this.target = t;
            this.time = ti;
        }
    }
    
    record GiveContext(Player target, Material material) {}
    
    record SearchContext(Player target, int page) {}
    
    record PlayerSearchContext(String action) {}
}
