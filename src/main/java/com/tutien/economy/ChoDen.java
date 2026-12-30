package com.tutien.economy;

import com.tutien.TuTienPlugin;
import org.bukkit.Bukkit;
import com.tutien.herb.HerbManager.HerbType;
import com.tutien.linhqua.LinhQua;
import com.tutien.phabao.GemType;
import com.tutien.phabao.PhaBaoTier;
import com.tutien.phabao.PhaBaoType;
import com.tutien.tienthao.TienThao;
import java.util.function.Supplier;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Villager;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.util.*;

/** Chợ đen: mua mọi vật phẩm thường, bán đồ farm, thanh toán bằng Vault. */
public class ChoDen implements Listener, CommandExecutor, TabCompleter {
    private static final int PAGE = 45;
    private final TuTienPlugin plugin;
    private final YamlConfiguration cfg;
    private final List<Material> items = new ArrayList<>();
    private com.tutien.vatpham.VatPhamManager vatPham;

    private enum Category {
        TUTIEN("Vật Phẩm Tu Tiên", Material.NETHER_STAR),
        FARM("Nông Sản", Material.WHEAT), MOB("Đồ Quái", Material.BONE),
        MINERAL("Khoáng Sản", Material.DIAMOND), FOOD("Thức Ăn", Material.COOKED_BEEF),
        GEAR("Công Cụ & Giáp", Material.IRON_SWORD), BLOCK("Khối Xây Dựng", Material.BRICKS),
        MISC("Khác", Material.CHEST);
        final String title; final Material icon;
        Category(String title, Material icon) { this.title = title; this.icon = icon; }
    }

    /** Vật phẩm tu tiên: chỉ bán ra, không thu lại. */
    private record Offer(long price, Supplier<ItemStack> item) {}

    private List<Offer> offers() {
        List<Offer> list = new ArrayList<>();
        for (LinhQua.Type t : LinhQua.Type.values())
            offer(list, "linhqua." + t.name(), t.price, () -> plugin.getLinhQua().create(t));
        for (HerbType t : plugin.getHerbManager().getHerbs())
            offer(list, "herb." + t.id(), 5000, () -> plugin.getHerbManager().createHerb(t, 1));
        for (TienThao.ThaoType t : TienThao.ThaoType.values())
            offer(list, "thao." + t.name(), 5000, () -> plugin.getTienThao().createThao(t, 1));
        plugin.getAlchemyManager().getAllRecipes().forEach((id, dan) ->
                offer(list, "dan." + id, 200000, () -> plugin.getAlchemyManager().createDanItem(dan)));
        for (GemType t : GemType.values())
            offer(list, "ngoc." + t.name(), 150000, () -> plugin.getPhaBaoSocketManager().createGem(t));
        offer(list, "da-bao-ho", 300000, () -> plugin.getPhaBaoEnhanceManager().createProtectionStone());
        offer(list, "linh-tuyen", 10000, () -> plugin.getDongPhuManager().createLinhTuyenWater(1));
        for (PhaBaoType t : PhaBaoType.values())
            offer(list, "phapbao." + t.name(), t == PhaBaoType.TRAN_THIEN_GIAP ? 5000000 : 1000000,
                    () -> plugin.getPhaBaoManager().createPhaBao(t, PhaBaoTier.DIA_PHAM));
        return list;
    }

    private void offer(List<Offer> list, String id, long price, Supplier<ItemStack> item) {
        long configured = cfg.getLong("tu-tien." + id.replace('.', '-'), price);
        if (configured > 0) list.add(new Offer(configured, item)); // đặt -1 để ẩn món
    }

    private void openTuTien(Player p, int page) {
        List<Offer> list = offers();
        int pages = Math.max(1, (list.size() + PAGE - 1) / PAGE);
        page = Math.max(0, Math.min(page, pages - 1));
        Menu menu = new Menu(Category.TUTIEN, page);
        menu.inv = Bukkit.createInventory(menu, 54, "§8Vật Phẩm Tu Tiên §7(" + (page + 1) + "/" + pages + ")");
        TienManager money = plugin.getTienManager();
        for (int i = 0; i < PAGE && page * PAGE + i < list.size(); i++) {
            Offer offer = list.get(page * PAGE + i);
            ItemStack shown = offer.item().get().clone();
            ItemMeta meta = shown.getItemMeta();
            if (meta != null) {
                List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
                lore.add("§7Giá mua: §6" + money.fmt(offer.price()));
                meta.setLore(lore);
                shown.setItemMeta(meta);
            }
            menu.inv.setItem(i, shown);
        }
        menu.inv.setItem(45, icon(Material.ARROW, "§eTrang trước"));
        menu.inv.setItem(48, icon(Material.BARRIER, "§cQuay lại"));
        menu.inv.setItem(49, icon(Material.GOLD_INGOT, "§6Số dư: " + money.fmt(money.getBalance(p))));
        menu.inv.setItem(53, icon(Material.ARROW, "§eTrang sau"));
        p.openInventory(menu.inv);
    }

    private void buyOffer(Player p, Offer offer) {
        TienManager money = plugin.getTienManager();
        if (!money.isAvailable()) { p.sendMessage("§cVault chưa sẵn sàng."); return; }
        if (p.getInventory().firstEmpty() < 0) { p.sendMessage("§cTúi đồ đã đầy."); return; }
        ItemStack bought = offer.item().get().clone();
        if (!money.spend(p, offer.price())) { p.sendMessage("§cKhông đủ tiền."); return; }
        p.getInventory().addItem(bought);
        p.sendMessage("§aĐã mua với giá " + money.fmt(offer.price()));
    }

    /** category == null là trang chọn danh mục. */
    private static final class Menu implements InventoryHolder {
        final Category category;
        final int page;
        Inventory inv;
        Menu(Category category, int page) { this.category = category; this.page = page; }
        @Override public Inventory getInventory() { return inv; }
    }

    private static Category categoryOf(Material m) {
        String n = m.name();
        if (n.matches("WHEAT|WHEAT_SEEDS|CARROT|POTATO|BEETROOT|BEETROOT_SEEDS|SUGAR_CANE|CACTUS|PUMPKIN|MELON_SLICE|NETHER_WART|BAMBOO|COCOA_BEANS|.*_LOG|.*_SAPLING"))
            return Category.FARM;
        if (n.matches("ROTTEN_FLESH|BONE|STRING|SPIDER_EYE|GUNPOWDER|ENDER_PEARL|SLIME_BALL|BLAZE_ROD|GHAST_TEAR|LEATHER|FEATHER|INK_SAC|PHANTOM_MEMBRANE|SHULKER_SHELL"))
            return Category.MOB;
        if (n.matches("COAL|CHARCOAL|DIAMOND|EMERALD|REDSTONE|LAPIS_LAZULI|QUARTZ|AMETHYST_SHARD|RAW_(IRON|GOLD|COPPER)|.*_INGOT|.*_NUGGET|NETHERITE_SCRAP|ANCIENT_DEBRIS"))
            return Category.MINERAL;
        if (m.isEdible()) return Category.FOOD;
        if (n.matches(".*_(SWORD|PICKAXE|AXE|SHOVEL|HOE|HELMET|CHESTPLATE|LEGGINGS|BOOTS|SPEAR)|BOW|CROSSBOW|SHIELD|TRIDENT|MACE|ELYTRA|FISHING_ROD|SHEARS"))
            return Category.GEAR;
        return m.isBlock() ? Category.BLOCK : Category.MISC;
    }

    public ChoDen(TuTienPlugin plugin) {
        this.plugin = plugin;
        File file = new File(plugin.getDataFolder(), "choden.yml");
        if (!file.exists()) plugin.saveResource("choden.yml", false);
        cfg = YamlConfiguration.loadConfiguration(file);
        for (Material m : Material.values()) {
            if (!m.name().startsWith("LEGACY_") && m.isItem() && !m.isAir() && !banned(m)) items.add(m);
        }
        items.sort(Comparator.comparing(Enum::name));
    }

    public void setVatPham(com.tutien.vatpham.VatPhamManager vatPham) {
        this.vatPham = vatPham;
        vatPham.setQuayLai(this::openMain);
    }

<<<<<<< Updated upstream

=======
>>>>>>> Stashed changes
    private boolean banned(Material m) {
        String n = m.name();
        return cfg.getStringList("cam-mua").contains(n)
                || n.endsWith("_SPAWN_EGG") || n.endsWith("_ORE") || n.contains("COMMAND")
                || n.contains("SPAWNER") || n.startsWith("SUSPICIOUS_") || n.startsWith("TEST_");
    }

    private long sellPrice(Material m) { return Math.max(0, cfg.getLong("gia-ban." + m.name(), 0)); }

    private long buyPrice(Material m) {
        long price = cfg.getLong("gia-mua." + m.name(), 0);
        if (price <= 0) {
            if (m.name().startsWith("NETHERITE_")) price = 50000;
            else if (m.name().startsWith("DIAMOND_")) price = 5000;
            else price = cfg.getLong("gia-mua-mac-dinh", 100);
        }
        // Giá mua luôn cao hơn giá bán để không mua đi bán lại kiếm lời
        return Math.max(Math.max(1, price), sellPrice(m) * 2);
    }

    private ItemStack icon(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            if (name != null) meta.setDisplayName(name);
            meta.setLore(Arrays.asList(lore));
            it.setItemMeta(meta);
        }
        return it;
    }

    private void openMain(Player p) {
        Menu menu = new Menu(null, 0);
        menu.inv = Bukkit.createInventory(menu, 27, "§8Chợ Đen");
        for (Category c : Category.values())
            menu.inv.setItem(10 + c.ordinal(), icon(c.icon, "§6" + c.title, "§7Bấm để xem"));
        menu.inv.setItem(3, icon(Material.ENCHANTED_BOOK, "§dĐồ Tu Tiên Custom", "§7Đan, phù, tâm đắc"));
        menu.inv.setItem(5, icon(Material.ANVIL, "§bĐồ Chế Tạo", "§7Nguyên liệu, phù trang bị"));
        TienManager money = plugin.getTienManager();
        menu.inv.setItem(22, icon(Material.EMERALD, "§aBán toàn bộ đồ farm",
                "§7Số dư: §6" + money.fmt(money.getBalance(p))));
        p.openInventory(menu.inv);
    }

    private List<Material> itemsOf(Category c) {
        return items.stream().filter(m -> categoryOf(m) == c).toList();
    }

    private void open(Player p, Category c, int page) {
        if (c == Category.TUTIEN) { openTuTien(p, page); return; }
        List<Material> list = itemsOf(c);
        int pages = Math.max(1, (list.size() + PAGE - 1) / PAGE);
        page = Math.max(0, Math.min(page, pages - 1));
        Menu menu = new Menu(c, page);
        menu.inv = Bukkit.createInventory(menu, 54, "§8" + c.title + " §7(" + (page + 1) + "/" + pages + ")");
        TienManager money = plugin.getTienManager();
        for (int i = 0; i < PAGE && page * PAGE + i < list.size(); i++) {
            Material m = list.get(page * PAGE + i);
            long sell = sellPrice(m);
            menu.inv.setItem(i, icon(m, null,
                    "§7Giá mua: §6" + money.fmt(buyPrice(m)),
                    "§7Giá bán: " + (sell > 0 ? "§a" + money.fmt(sell) : "§cKhông thu"),
                    "§eTrái: mua 1 §8| §eShift+Trái: mua 1 chồng",
                    "§ePhải: bán 1 §8| §eShift+Phải: bán hết món này"));
        }
        menu.inv.setItem(45, icon(Material.ARROW, "§eTrang trước"));
        menu.inv.setItem(48, icon(Material.BARRIER, "§cQuay lại"));
        menu.inv.setItem(49, icon(Material.GOLD_INGOT, "§6Số dư: " + money.fmt(money.getBalance(p))));
        menu.inv.setItem(53, icon(Material.ARROW, "§eTrang sau"));
        p.openInventory(menu.inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        ClickType click = e.getClick();
        if (!click.isLeftClick() && !click.isRightClick()) return;
        if (click == ClickType.DOUBLE_CLICK) return;
        int slot = e.getRawSlot();
        if (menu.category == null) {
            if (vatPham != null && (slot == 3 || slot == 5)) { vatPham.moNhom(p, slot == 3 ? "TUTIEN" : "CHETAO"); return; }
<<<<<<< Updated upstream

=======
>>>>>>> Stashed changes
            int index = slot - 10;
            if (index >= 0 && index < Category.values().length) open(p, Category.values()[index], 0);
            else if (slot == 22) { sell(p, 36, null, Integer.MAX_VALUE); openMain(p); }
            return;
        }
        if (menu.category == Category.TUTIEN) {
            List<Offer> offers = offers();
            int index = menu.page * PAGE + slot;
            if (slot == 45) openTuTien(p, menu.page - 1);
            else if (slot == 53) openTuTien(p, menu.page + 1);
            else if (slot == 48) openMain(p);
            else if (slot >= 0 && slot < PAGE && index < offers.size() && click.isLeftClick()) {
                buyOffer(p, offers.get(index));
                openTuTien(p, menu.page);
            }
            return;
        }
        List<Material> list = itemsOf(menu.category);
        if (slot == 45) open(p, menu.category, menu.page - 1);
        else if (slot == 53) open(p, menu.category, menu.page + 1);
        else if (slot == 48) openMain(p);
        else if (slot >= 0 && slot < PAGE && menu.page * PAGE + slot < list.size()) {
            Material m = list.get(menu.page * PAGE + slot);
            if (click.isLeftClick()) buy(p, m, click.isShiftClick() ? m.getMaxStackSize() : 1);
            else sell(p, 36, m, click.isShiftClick() ? Integer.MAX_VALUE : 1);
            open(p, menu.category, menu.page);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    // ===== NPC =====
    private NamespacedKey npcKey() { return new NamespacedKey(plugin, "choden_npc"); }

    private boolean isNpc(Entity e) {
        return e.getPersistentDataContainer().has(npcKey(), PersistentDataType.BYTE);
    }

    @EventHandler
    public void onNpcClick(PlayerInteractEntityEvent e) {
        if (!isNpc(e.getRightClicked())) return;
        e.setCancelled(true);
        if (e.getHand() == EquipmentSlot.HAND)
            Bukkit.getScheduler().runTask(plugin, () -> openMain(e.getPlayer()));
    }

    @EventHandler
    public void onNpcDamage(EntityDamageEvent e) {
        if (isNpc(e.getEntity())) e.setCancelled(true);
    }

    private void npc(Player p, String action) {
        if (!p.hasPermission("tutien.choden.admin")) { p.sendMessage("§cBạn không có quyền."); return; }
        if (action.equalsIgnoreCase("tao")) {
            p.getWorld().spawn(p.getLocation(), Villager.class, v -> {
                v.setCustomName("§8§lChợ Đen");
                v.setCustomNameVisible(true);
                v.setAI(false);
                v.setInvulnerable(true);
                v.setSilent(true);
                v.setCollidable(false);
                v.setPersistent(true);
                v.setRemoveWhenFarAway(false);
                v.getPersistentDataContainer().set(npcKey(), PersistentDataType.BYTE, (byte) 1);
            });
            p.sendMessage("§aĐã tạo NPC Chợ Đen.");
        } else if (action.equalsIgnoreCase("xoa")) {
            Entity nearest = p.getNearbyEntities(5, 5, 5).stream().filter(this::isNpc)
                    .min(Comparator.comparingDouble(x -> x.getLocation().distanceSquared(p.getLocation())))
                    .orElse(null);
            if (nearest == null) p.sendMessage("§cKhông có NPC Chợ Đen trong 5 block.");
            else { nearest.remove(); p.sendMessage("§aĐã xóa NPC."); }
        } else p.sendMessage("§e/choden npc <tao|xoa>");
    }

    private void buy(Player p, Material m, int amount) {
        TienManager money = plugin.getTienManager();
        if (!money.isAvailable()) { p.sendMessage("§cVault chưa sẵn sàng."); return; }
        long price = buyPrice(m);
        if (!money.spend(p, price * amount)) { p.sendMessage("§cKhông đủ tiền."); return; }
        int left = 0, rest = amount;
        while (rest > 0) {
            int n = Math.min(rest, m.getMaxStackSize());
            for (ItemStack s : p.getInventory().addItem(new ItemStack(m, n)).values()) left += s.getAmount();
            rest -= n;
        }
        if (left > 0) {
            money.give(p, price * left);
            p.sendMessage("§eTúi đầy, đã hoàn tiền phần không nhận được.");
        }
        if (amount > left) p.sendMessage("§aĐã mua " + (amount - left) + " " + m.name()
                + " giá " + money.fmt(price * (amount - left)));
    }

    /** Chỉ thu vật phẩm thường (không tên, lore, phù phép) để không bán nhầm đồ quý. */
    private void sell(Player p, int slots, Material only, int limit) {
        TienManager money = plugin.getTienManager();
        if (!money.isAvailable()) { p.sendMessage("§cVault chưa sẵn sàng."); return; }
        PlayerInventory inv = p.getInventory();
        long total = 0;
        for (int i = 0; i < slots && limit > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s == null || s.hasItemMeta() || sellPrice(s.getType()) <= 0) continue;
            if (only != null && s.getType() != only) continue;
            int n = Math.min(limit, s.getAmount());
            limit -= n;
            total += sellPrice(s.getType()) * n;
            if (n == s.getAmount()) inv.setItem(i, null);
            else { s.setAmount(s.getAmount() - n); inv.setItem(i, s); }
        }
        if (total > 0) {
            money.give(p, total);
            p.sendMessage("§aĐã bán, nhận " + money.fmt(total));
        } else p.sendMessage("§cKhông có đồ nào chợ đen thu mua.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Chỉ dùng trong game."); return true; }
        if (args.length == 0) { openMain(p); return true; }
        if (args[0].equalsIgnoreCase("npc")) { npc(p, args.length > 1 ? args[1] : ""); return true; }
        if (args[0].equalsIgnoreCase("ban")) {
            if (args.length > 1 && args[1].equalsIgnoreCase("tatca")) sell(p, 36, null, Integer.MAX_VALUE);
            else {
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (hand.getType().isAir() || hand.hasItemMeta() || sellPrice(hand.getType()) <= 0)
                    p.sendMessage("§cChợ đen không thu món đang cầm.");
                else if (!plugin.getTienManager().isAvailable())
                    p.sendMessage("§cVault chưa sẵn sàng.");
                else {
                    int amount = hand.getAmount();
                    Material type = hand.getType();
                    p.getInventory().setItemInMainHand(null);
                    plugin.getTienManager().give(p, sellPrice(type) * amount);
                    p.sendMessage("§aĐã bán, nhận " + plugin.getTienManager().fmt(sellPrice(type) * amount));
                }
            }
            return true;
        }
        if (args[0].equalsIgnoreCase("mua") && args.length >= 2) {
            Material m = Material.getMaterial(args[1].toUpperCase(Locale.ROOT));
            if (m == null || !items.contains(m)) { p.sendMessage("§cChợ đen không bán món này."); return true; }
            int amount = 1;
            if (args.length >= 3) {
                try { amount = Integer.parseInt(args[2]); }
                catch (NumberFormatException ex) { amount = 0; }
            }
            if (amount < 1 || amount > 2304) { p.sendMessage("§cSố lượng từ 1 đến 2304."); return true; }
            buy(p, m, amount);
            return true;
        }
        p.sendMessage("§e/choden §7| §e/choden mua <tên> [số] §7| §e/choden ban [tatca] §7| §e/choden npc <tao|xoa>");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String a, String[] args) {
        String typed = args[args.length - 1].toUpperCase(Locale.ROOT);
        if (args.length == 1) return List.of("mua", "ban", "npc").stream()
                .filter(x -> x.toUpperCase(Locale.ROOT).startsWith(typed)).toList();
        if (args.length == 2 && args[0].equalsIgnoreCase("mua"))
            return items.stream().map(Enum::name).filter(x -> x.startsWith(typed)).limit(50).toList();
        if (args.length == 2 && args[0].equalsIgnoreCase("ban")) return List.of("tatca");
        if (args.length == 2 && args[0].equalsIgnoreCase("npc")) return List.of("tao", "xoa");
        return List.of();
    }
}
