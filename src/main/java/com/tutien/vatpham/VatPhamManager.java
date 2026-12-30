package com.tutien.vatpham;

import com.tutien.TuTienPlugin;
import com.tutien.compat.Compat;
import com.tutien.data.PlayerData;
import com.tutien.economy.TienManager;
import com.tutien.thanhthao.Nghe;
import com.tutien.thanhthao.ThanhThaoManager;
import org.bukkit.*;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.util.*;

/** Đồ custom (vatpham.yml): mua, chế và sử dụng trong /choden. */
public class VatPhamManager implements Listener {

    private record Mon(String id, String ten, Material vatLieu, String nhom, String dong, String kieu,
                       int cap, long gia, int model, String chuThich, String congDung, Map<String, Integer> nguyenLieu) {}

    /** dong == null là trang chọn dòng vật phẩm. */
    private static final class Menu implements InventoryHolder {
        final String nhom, dong;
        final List<String> slots = new ArrayList<>();
        Inventory inv;
        Menu(String nhom, String dong) { this.nhom = nhom; this.dong = dong; }
        @Override public Inventory getInventory() { return inv; }
    }

    private final TuTienPlugin plugin;
    private final ThanhThaoManager thanhThao;
    private final NamespacedKey key;
    private final Map<String, Mon> mon = new LinkedHashMap<>();
    private final Map<UUID, Long> choDung = new HashMap<>();
    private java.util.function.Consumer<Player> quayLai = Player::closeInventory;

    public VatPhamManager(TuTienPlugin plugin, ThanhThaoManager thanhThao) {
        this.plugin = plugin;
        this.thanhThao = thanhThao;
        this.key = new NamespacedKey(plugin, "vatpham");
        File file = new File(plugin.getDataFolder(), "vatpham.yml");
        if (!file.exists()) plugin.saveResource("vatpham.yml", false);
        ConfigurationSection all = YamlConfiguration.loadConfiguration(file).getConfigurationSection("vat-pham");
        if (all == null) return;
        for (String id : all.getKeys(false)) {
            ConfigurationSection s = all.getConfigurationSection(id);
            if (s == null) continue;
            Material m = Material.getMaterial(s.getString("vat-lieu", "PAPER"));
            Map<String, Integer> nl = new LinkedHashMap<>();
            for (String line : s.getStringList("nguyen-lieu")) {
                String[] part = line.split(":");
                nl.put(part[0], Integer.parseInt(part[1]));
            }
            mon.put(id, new Mon(id, s.getString("ten", id), m == null ? Material.PAPER : m,
                    s.getString("nhom", "TUTIEN"), s.getString("dong", id), s.getString("kieu", "nguyenlieu"),
                    s.getInt("cap", 1), s.getLong("gia", -1), s.getInt("model", 0), s.getString("chu-thich", ""),
                    s.getString("cong-dung", ""), nl));
        }
        plugin.getLogger().info("[VatPham] Đã nạp " + mon.size() + " vật phẩm.");
    }

    public void setQuayLai(java.util.function.Consumer<Player> quayLai) { this.quayLai = quayLai; }

    // ================= VẬT PHẨM =================

    private ItemStack tao(Mon v, int soLuong) {
        ItemStack it = new ItemStack(v.vatLieu(), soLuong);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(v.ten());
        meta.setCustomModelData(v.model());
        meta.setLore(new ArrayList<>(List.of("§7§o" + v.chuThich(), "§eCông dụng: §f" + v.congDung(),
                v.kieu().equals("nguyenlieu") ? "§8Nguyên liệu" : "§8Chuột phải để dùng")));
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, v.id());
        it.setItemMeta(meta);
        return it;
    }

    private String idCua(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    private int dem(Player p, String id) {
        int c = 0;
        for (ItemStack i : p.getInventory().getStorageContents()) if (id.equals(idCua(i))) c += i.getAmount();
        return c;
    }

    private void tru(Player p, String id, int can) {
        ItemStack[] kho = p.getInventory().getStorageContents();
        for (ItemStack i : kho) {
            if (can <= 0) break;
            if (!id.equals(idCua(i))) continue;
            int n = Math.min(can, i.getAmount());
            i.setAmount(i.getAmount() - n);
            can -= n;
        }
        p.getInventory().setStorageContents(kho);
    }

    // ================= GUI =================

    private ItemStack icon(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(lore));
        it.setItemMeta(meta);
        return it;
    }

    public void moNhom(Player p, String nhom) {
        Menu menu = new Menu(nhom, null);
        menu.inv = Bukkit.createInventory(menu, 54, nhom.equals("TUTIEN") ? "§8Đồ Tu Tiên" : "§8Đồ Chế Tạo");
        for (Mon v : mon.values()) {
            if (!v.nhom().equals(nhom) || menu.slots.contains(v.dong()) || menu.slots.size() >= 45) continue;
            ItemStack hinh = icon(v.vatLieu(), "§6" + v.dong(), "§7" + v.chuThich(), "§eBấm để xem");
            ItemMeta meta = hinh.getItemMeta();
            meta.setCustomModelData(v.model());
            hinh.setItemMeta(meta);
            menu.inv.setItem(menu.slots.size(), hinh);
            menu.slots.add(v.dong());
        }
        menu.inv.setItem(49, icon(Material.BARRIER, "§cQuay lại"));
        p.openInventory(menu.inv);
    }

    private void moDong(Player p, String nhom, String dong) {
        Menu menu = new Menu(nhom, dong);
        menu.inv = Bukkit.createInventory(menu, 27, "§8" + dong);
        TienManager money = plugin.getTienManager();
        for (Mon v : mon.values()) {
            if (!v.nhom().equals(nhom) || !v.dong().equals(dong) || menu.slots.size() >= 18) continue;
            ItemStack shown = tao(v, 1);
            ItemMeta meta = shown.getItemMeta();
            List<String> lore = new ArrayList<>(meta.getLore());
            lore.add(v.gia() > 0 ? "§7Trái: mua với §6" + money.fmt(v.gia()) : "§cKhông bán");
            if (!v.nguyenLieu().isEmpty()) {
                lore.add("§7Phải: chế tạo, cần:");
                v.nguyenLieu().forEach((id, n) -> {
                    Mon nl = mon.get(id);
                    lore.add((dem(p, id) >= n ? " §a" : " §c") + n + "x " + (nl == null ? id : ChatColor.stripColor(nl.ten())));
                });
            }
            meta.setLore(lore);
            shown.setItemMeta(meta);
            menu.inv.setItem(menu.slots.size(), shown);
            menu.slots.add(v.id());
        }
        menu.inv.setItem(22, icon(Material.BARRIER, "§cQuay lại"));
        p.openInventory(menu.inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        ClickType click = e.getClick();
        if (click == ClickType.DOUBLE_CLICK || !click.isLeftClick() && !click.isRightClick()) return;
        int slot = e.getRawSlot();
        if (menu.dong == null) {
            if (slot == 49) quayLai.accept(p);
            else if (slot >= 0 && slot < menu.slots.size()) moDong(p, menu.nhom, menu.slots.get(slot));
            return;
        }
        if (slot == 22) { moNhom(p, menu.nhom); return; }
        if (slot < 0 || slot >= menu.slots.size()) return;
        Mon v = mon.get(menu.slots.get(slot));
        if (click.isLeftClick()) mua(p, v); else che(p, v);
        moDong(p, menu.nhom, menu.dong);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    private void mua(Player p, Mon v) {
        TienManager money = plugin.getTienManager();
        if (v.gia() <= 0) return;
        if (!money.isAvailable()) { p.sendMessage("§cVault chưa sẵn sàng."); return; }
        if (p.getInventory().firstEmpty() < 0) { p.sendMessage("§cTúi đồ đã đầy."); return; }
        if (!money.spend(p, v.gia())) { p.sendMessage("§cKhông đủ tiền."); return; }
        p.getInventory().addItem(tao(v, 1));
    }

    private void che(Player p, Mon v) {
        if (v.nguyenLieu().isEmpty()) return;
        if (p.getInventory().firstEmpty() < 0) { p.sendMessage("§cTúi đồ đã đầy."); return; }
        for (var nl : v.nguyenLieu().entrySet())
            if (dem(p, nl.getKey()) < nl.getValue()) { p.sendMessage("§cThiếu nguyên liệu."); return; }
        v.nguyenLieu().forEach((id, n) -> tru(p, id, n));
        p.getInventory().addItem(tao(v, 1));
        thanhThao.themExp(p, Nghe.CHE_TAO, v.cap());
        p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 0.5f, 1.4f);
    }

    // ================= SỬ DỤNG =================

    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        Mon v = mon.get(idCua(e.getItem()));
        if (v == null) return;
        // Vẫn mở được rương, cửa... khi không ngồi
        if (e.getClickedBlock() != null && e.getClickedBlock().getType().isInteractable() && !p.isSneaking()) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND || v.kieu().equals("nguyenlieu")) return;
        long now = System.currentTimeMillis();
        if (choDung.getOrDefault(p.getUniqueId(), 0L) > now) return;
        choDung.put(p.getUniqueId(), now + 1000);
        ItemStack tay = p.getInventory().getItemInMainHand();
        if (!dung(p, v)) return;
        tay.setAmount(tay.getAmount() - 1);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.8f);
        p.sendActionBar("§aĐã dùng " + v.ten());
    }

    /** Trả về false nếu không dùng được, khi đó không mất vật phẩm. */
    private boolean dung(Player p, Mon v) {
        int t = v.cap(), giay = 30 * t, amp = (t - 1) / 4;
        String k = v.kieu();
        if (k.startsWith("exp_")) {
            Nghe n = Nghe.theoId(k.substring(4));
            if (n == null || p.getGameMode() == GameMode.CREATIVE
                    || thanhThao.cap(plugin.getDataManager().get(p), n) >= plugin.getConfig().getInt("thanh-thao.cap-toi-da", 100)) {
                p.sendMessage("§cKhông thể nhận thêm kinh nghiệm nghề này.");
                return false;
            }
            thanhThao.themExp(p, n, 20 * t);
            return true;
        }
        if (k.startsWith("ec_")) return phuPhep(p, k.substring(3), t);
        switch (k) {
            case "linhkhi" -> {
                PlayerData d = plugin.getDataManager().get(p);
                if (d.isPhamNhan()) { p.sendMessage("§cPhàm Nhân chưa hấp thụ được linh khí."); return false; }
                d.addLinhKhi(1000L * t * t);
                plugin.getSkillItemManager().updateInfoItem(p, d);
            }
            case "hoimau" -> {
                AttributeInstance max = p.getAttribute(Compat.MAX_HEALTH);
                if (max == null || p.getHealth() >= max.getValue()) { p.sendMessage("§cMáu đang đầy."); return false; }
                p.setHealth(Math.min(max.getValue(), p.getHealth() + max.getValue() * 0.1 * t));
            }
            case "sua" -> {
                ItemStack phu = p.getInventory().getItemInOffHand();
                if (!(phu.getItemMeta() instanceof Damageable dm) || dm.getDamage() <= 0) {
                    p.sendMessage("§cCầm đồ cần sửa ở tay phụ."); return false;
                }
                dm.setDamage(Math.max(0, dm.getDamage() - phu.getType().getMaxDurability() * t / 10));
                phu.setItemMeta((ItemMeta) dm);
            }
            case "tichcoc" -> {
                if (p.getFoodLevel() >= 20) { p.sendMessage("§cBạn đang no."); return false; }
                p.setFoodLevel(Math.min(20, p.getFoodLevel() + 2 * t));
                p.setSaturation(Math.min(p.getFoodLevel(), p.getSaturation() + t));
            }
            case "thanhtam" -> {
                for (String id : new String[]{"poison", "wither", "weakness", "slowness", "blindness"}) {
                    PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(id));
                    if (type != null) p.removePotionEffect(type);
                }
                hieuUng(p, "regeneration", 0, 3 * t);
            }
            case "nhay" -> { hieuUng(p, "jump_boost", amp, giay); hieuUng(p, "slow_falling", 0, giay); }
            default -> hieuUng(p, k, amp, giay);
        }
        return true;
    }

    private void hieuUng(Player p, String id, int amp, int giay) {
        PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(id));
        if (type != null) p.addPotionEffect(new PotionEffect(type, giay * 20, amp));
    }

    private boolean phuPhep(Player p, String id, int toiDa) {
        ItemStack it = p.getInventory().getItemInOffHand();
        Enchantment ec = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(id));
        if (ec == null || it.getType().isAir() || idCua(it) != null || !ec.canEnchantItem(it)) {
            p.sendMessage("§cCầm trang bị phù hợp ở tay phụ."); return false;
        }
        int cu = it.getEnchantmentLevel(ec);
        if (cu >= toiDa) { p.sendMessage("§cCần phù phẩm cao hơn."); return false; }
        it.addUnsafeEnchantment(ec, cu + 1);
        return true;
    }

    // ================= CHẶN DÙNG NHƯ ĐỒ THƯỜNG =================

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (idCua(e.getItemInHand()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onEntity(PlayerInteractEntityEvent e) {
        if (idCua(e.getPlayer().getInventory().getItem(e.getHand())) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent e) {
        if (idCua(e.getItem()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent e) {
        for (ItemStack i : e.getInventory().getMatrix())
            if (idCua(i) != null) { e.getInventory().setResult(null); return; }
    }

    @EventHandler
    public void onEnchant(PrepareItemEnchantEvent e) {
        if (idCua(e.getItem()) != null) e.setCancelled(true);
    }
}
