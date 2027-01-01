package com.tutien.dongmau;

import com.tutien.TuTienPlugin;
import com.tutien.data.PlayerData;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/** Huyết mạch "Dòng Máu" - bản thử: Băng Giá, 4 kỹ năng chủ động + 4 bị động. */
public class DongMauManager implements Listener, CommandExecutor {

    private static final int CAP_MAX = 10;
    private static final String[] TEN = {"Băng Tiễn", "Sương Bộc", "Băng Giáp", "Tuyệt Đối Linh Độ",
            "Hàn Thể", "Băng Kích", "Tuyết Hành", "Băng Tâm"};
    private static final int[] MO_KHOA = {1, 2, 4, 6, 1, 3, 5, 7};
    private static final int[] HOI = {5, 12, 25, 60};
    private static final String[] MO_TA = {
            "Bắn tia băng xa 24 ô, gây sát thương, làm chậm và đóng băng mục tiêu",
            "Nổ sương bán kính 5 ô, gây sát thương, làm chậm mạnh và đóng băng kẻ địch",
            "Tạo giáp 8 giây, giảm sát thương và làm chậm kẻ tấn công",
            "Đóng băng kẻ địch trong bán kính 8 ô, gây sát thương và làm chậm mạnh",
            "Miễn rét cóng, giảm 50% sát thương lửa",
            "Đòn đánh thường có 25% làm chậm địch 2 giây",
            "Chạy nhanh hơn trên tuyết và băng",
            "Máu dưới 30%: hồi phục, kháng, hấp thụ và làm chậm địch gần (hồi 60 giây)"};
    private static final int[] O_MENU = {10, 12, 14, 16, 28, 30, 32, 34};

    private static final class Menu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private final TuTienPlugin plugin;
    private final NamespacedKey key;
    private final Map<UUID, BossBar> bars = new HashMap<>();

    public DongMauManager(TuTienPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "bang_tam");
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 10L);
    }

    // ================= DỮ LIỆU =================

    private PlayerData data(Player p) { return plugin.getDataManager().get(p); }
    private boolean thucTinh(PlayerData d) { return d != null && d.getExtraBool("dm_bang", false); }
    private int cap(PlayerData d) { return Math.max(1, d.getExtraInt("dm_cap", 1)); }
    private boolean co(PlayerData d, int kyNang) { return thucTinh(d) && cap(d) >= MO_KHOA[kyNang]; }
    private int chon(PlayerData d) { return Math.max(0, Math.min(3, d.getExtraInt("dm_chon", 0))); }

    private void themExp(Player p, int exp) {
        PlayerData d = data(p);
        int cap = cap(d);
        if (cap >= CAP_MAX) return;
        int co = d.getExtraInt("dm_exp", 0) + exp;
        while (cap < CAP_MAX && co >= cap * 100) {
            co -= cap * 100;
            cap++;
            p.sendMessage("§b❄ Dòng máu Băng Giá lên cấp " + cap + "!");
        }
        d.setExtraInt("dm_cap", cap);
        d.setExtraInt("dm_exp", cap >= CAP_MAX ? 0 : co);
    }

    private boolean laAdrenaline(Player p) {
        return Adrenaline.ID.equals(p.getPersistentDataContainer()
                .get(new NamespacedKey(plugin, "dongmau"), PersistentDataType.STRING));
    }

    /** Các dòng thêm vào bảng thông tin bên phải. */
    public List<String> dongThongTin(PlayerData d) {
        if (!thucTinh(d)) return List.of();
        return List.of("§b❄ Dòng máu: §fBăng Giá", "§7Huyết mạch: §bcấp " + cap(d), "§7Chiêu: §f" + TEN[chon(d)]);
    }

    // ================= LỆNH =================

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        PlayerData d = data(p);
        switch (cmd.getName().toLowerCase()) {
            case "thuctinhdongmau" -> {
                if (thucTinh(d)) { p.sendMessage("§eBạn đã thức tỉnh rồi. Xem /menudongmau"); return true; }
                d.setExtraBool("dm_bang", true);
                d.setExtraInt("dm_cap", 1);
                d.setExtraInt("dm_exp", 0);
                dua(p);
                p.sendTitle("§b§lTHỨC TỈNH", "§fDòng máu Băng Giá", 10, 60, 20);
                p.playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
                p.sendMessage("§7Cầm §bBăng Tâm§7: chuột phải dùng chiêu, ngồi + chuột phải đổi chiêu.");
            }
            case "menudongmau" -> moMenu(p);
            case "testdongmau" -> {
                if (!p.hasPermission("tutien.admin")) { p.sendMessage("§cChỉ admin dùng được."); return true; }
                if (!thucTinh(d)) { p.sendMessage("§cHãy /thuctinhdongmau trước."); return true; }
                d.setExtraInt("dm_cap", CAP_MAX);
                d.setExtraInt("dm_exp", 0);
                p.sendMessage("§aĐã tối đa hóa cấp dòng máu; kỹ năng được mở theo số lượt sử dụng.");
            }
            default -> { return false; }
        }
        return true;
    }

    // ================= MENU & VẬT PHẨM =================

    private ItemStack icon(Material m, String ten, List<String> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(ten);
        meta.setLore(lore);
        it.setItemMeta(meta);
        return it;
    }

    private ItemStack bangTam() {
        ItemStack it = icon(Material.PAPER, "§b❄ Băng Tâm", List.of("§7Chuột phải: dùng chiêu", "§7Ngồi + chuột phải: đổi chiêu"));
        ItemMeta meta = it.getItemMeta();
        meta.setCustomModelData(920001);
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(meta);
        return it;
    }

    private boolean laBangTam(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    private void dua(Player p) {
        for (ItemStack i : p.getInventory().getContents()) if (laBangTam(i)) return;
        if (!p.getInventory().addItem(bangTam()).isEmpty()) p.sendMessage("§cTúi đầy, lấy Băng Tâm sau trong /menudongmau.");
    }

    private void moMenu(Player p) {
        PlayerData d = data(p);
        if (!thucTinh(d)) { p.sendMessage("§eHãy thức tỉnh trước: /thuctinhdongmau"); return; }
        Menu menu = new Menu();
        menu.inv = Bukkit.createInventory(menu, 45, "§8Dòng Máu Băng Giá");
        for (int i = 0; i < 8; i++) {
            boolean mo = co(d, i);
            List<String> lore = new ArrayList<>();
            lore.add(i < 4 ? "§eChủ động §7· hồi " + HOI[i] + "s" : "§aBị động");
            lore.add("§7" + MO_TA[i]);
            lore.add(!mo ? "§cMở ở cấp " + MO_KHOA[i] : i >= 4 ? "§aĐang hoạt động" : chon(d) == i ? "§aĐang chọn" : "§eBấm để chọn");
            Material m = !mo ? Material.GRAY_DYE : i < 4 ? Material.BLUE_ICE : Material.SNOWBALL;
            menu.inv.setItem(O_MENU[i], icon(m, "§b" + TEN[i], lore));
        }
        menu.inv.setItem(40, bangTam());
        p.openInventory(menu.inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getRawSlot() == 40) { dua(p); return; }
        for (int i = 0; i < 4; i++) {
            if (e.getRawSlot() == O_MENU[i] && co(data(p), i)) {
                data(p).setExtraInt("dm_chon", i);
                moMenu(p);
                return;
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    // ================= CHỦ ĐỘNG =================

    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!laBangTam(e.getItem())) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        DongMau core = plugin.getDongMauCore();
        if (core == null) return;
        PlayerData d = data(p);
        if (!thucTinh(d)) return;
        int k = chon(d);
        if (p.isSneaking()) {
            int current = k;
            do {
                k = (k + 1) % 4;
                if (core.daMoKhoa(p, k)) break;
            } while (k != current);
            if (!core.daMoKhoa(p, k)) return;
            d.setExtraInt("dm_chon", k);
            p.sendActionBar("§bChiêu: " + TEN[k]);
            return;
        }
        core.thiTrienTuVatPhamCu(p, k);
    }

    // ================= BỊ ĐỘNG =================

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        Player p = e.getEntity().getKiller();
        if (p == null || p == e.getEntity() || e.getEntity() instanceof ArmorStand || !thucTinh(data(p))) return;
        themExp(p, e.getEntity() instanceof Player ? 30 : 10);
    }

    // ================= THANH TIẾN TRÌNH =================

    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = data(p);
            if (d == null) continue;
            long max = d.getMaxLinhKhi();
            long current = Math.max(0L, d.getLinhKhi());
            float progress = !d.isPhamNhan() && max > 0
                    ? (float) Math.min(1.0, (double) current / (double) max)
                    : 0f;
            int percent = Math.round(progress * 100);
            String dongMau = thucTinh(d)
                    ? "§b❄ Dòng máu: Băng Giá §7cấp " + cap(d)
                    : laAdrenaline(p) ? "§c⚡ Dòng máu: Adrenaline"
                    : "khonggian".equals(p.getPersistentDataContainer().get(new NamespacedKey(plugin, "dongmau"), PersistentDataType.STRING)) ? "§5✦ Dòng máu: Không Gian"
                    : "§7Dòng máu: Chưa thức tỉnh";
            String tuVi = d.isPhamNhan()
                    ? "§8| §aTu vi: §7Phàm Nhân"
                    : "§8| §aTu vi: " + d.getRealmDisplay() + " §b" + gon(current) + "/" + gon(max) + " §e" + percent + "%";
            Component title = LegacyComponentSerializer.legacySection().deserialize(dongMau + " " + tuVi);
            BossBar.Color color = thucTinh(d) ? BossBar.Color.BLUE : BossBar.Color.GREEN;
            BossBar bar = bars.get(p.getUniqueId());
            if (bar == null) {
                bar = BossBar.bossBar(title, progress, color, BossBar.Overlay.NOTCHED_10);
                bars.put(p.getUniqueId(), bar);
                p.showBossBar(bar);
            } else {
                bar.name(title);
                bar.progress(progress);
                bar.color(color);
            }
        }
    }

    private String gon(long value) {
        if (value >= 1_000_000_000_000L) return String.format("%.1fT", value / 1_000_000_000_000.0);
        if (value >= 1_000_000_000L) return String.format("%.1fB", value / 1_000_000_000.0);
        if (value >= 1_000_000L) return String.format("%.1fM", value / 1_000_000.0);
        if (value >= 1_000L) return String.format("%.1fK", value / 1_000.0);
        return Long.toString(value);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        BossBar bar = bars.remove(e.getPlayer().getUniqueId());
        if (bar != null) e.getPlayer().hideBossBar(bar);
    }
}
