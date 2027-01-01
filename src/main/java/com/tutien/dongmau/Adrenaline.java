package com.tutien.dongmau;

import com.tutien.compat.Compat;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

/** Dòng máu Adrenaline: 4 chiêu chủ động và 4 bị động. */
final class Adrenaline implements Listener {
    static final String ID = "adrenaline";

    // ===== THÔNG SỐ (chỉnh cân bằng ở đây) =====
    private static final double BI_DONG_CHI_SO = 0.3;      // máu < 50%
    private static final double THUC_TINH_CHI_SO = 1.0;    // đang thức tỉnh
    private static final int BAT_TU_GIAY = 3, BAT_TU_HOI = 60;
    private static final double NANG_LUONG_TI_LE = 0.5, NANG_LUONG_TOI_DA = 20;
    private static final double CU_CUOI_HE_SO = 3;         // cú đánh sau khi còn 1% máu
    private static final int THUC_TINH_GIAY = 30, THUC_TINH_HOI = 90;
    private static final int BA_KHI_GIAY = 8;              // thời gian bá khí không cho địch lại gần
    private static final double BA_KHI_R = 2.8;            // dưới tầm đánh 3 ô để vẫn đấm tới
    private static final int MAX_THONG_THAO = 300;
    private static final int[] MO_KHOA = {0, 50, 100, 150}; // tổng lượt dùng để mở chiêu 1-4
    private static final int[] HOI = {THUC_TINH_HOI, 40, 45, 60};
    private static final double[] HAC_THIEM = {4, 8, 12, 24};
    private static final int NHIP_TIM_GIAY = 10, NHIP_TIM_HOI = 40;
    private static final int DAM_HOI = 45;
    private static final int[] DAM_TAM_XA = {24, 30, 36, 44};   // theo dạng tiến hóa
    private static final double DAM_SAT_THUONG = 40;
    private static final boolean DAM_PHA_KHOI = false;     // false: cú đấm không phá địa hình
    private static final int DAM_KHOI_TOI_DA = 9000;
    private static final int[] DAM_NGAN_SACH = {1500, 3000, 5500, DAM_KHOI_TOI_DA};
    private static final int VOM_GIAY = 10, VOM_HOI = 60;
    private static final double VOM_R = 10;

    private static final class Menu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    /** Trạng thái chiến đấu tạm thời của một người chơi. */
    private static final class TrangThai {
        long batTuDen, thucTinhDen, nhipTimDen, tuLucDen, tuLucTu, combo, baKhiDen;
        double nangLuong;
        boolean cuCuoi;
        long lanDon, boQuaVung;
        int doan;
    }

    private static final class Vom {
        Location tam;
        long den;
        double r;
        List<org.bukkit.entity.BlockDisplay> khoi = new ArrayList<>();
        final Set<UUID> nhot = new HashSet<>();
    }

    private final Plugin plugin;
    private final NamespacedKey khoaMau, khoaDo, khoaChiSo;
    private final Map<UUID, TrangThai> trangThai = new HashMap<>();
    private final Map<UUID, Vom> vom = new HashMap<>();
    private final Map<String, Long> hoi = new HashMap<>();
    private boolean dangDanh; // đòn do chiêu gây ra, không kích hoạt lại combo
    private int nhip;
    private LuyenMau luyenMau;

    void ganLuyenMau(LuyenMau l) {
        luyenMau = l;
    }

    // ================= THÔNG THẠO, TIẾN HÓA, LUYỆN =================

    private static final String[][] DANG = {
            {"Thức Tỉnh Adrenaline", "Huyết Nộ Bá Khí", "Xích Vương Bá Khí", "Vĩnh Hằng Huyết Vương"},
            {"Kích Thích Nhịp Tim", "Cuồng Tâm", "Huyết Tâm Bất Khuất", "Vĩnh Nhịp Chi Tâm"},
            {"Cú Đấm Nghiêm Túc", "Cú Đấm Nghiêm Túc II", "Liên Hoàn Nghiêm Túc", "Cú Đấm Diệt Thế"},
            {"Kẻ Săn Mồi", "Huyết Trường Săn", "Vương Vực Săn Mồi", "Tuyệt Vực Huyết Nguyệt"}
    };
    private static final String[] MAU_TEN = {"§4§l", "§c❤ ", "§6👊 ", "§5🐺 "};

    private NamespacedKey khoa(String duoi) {
        return new NamespacedKey(plugin, "dm_adrenaline_" + duoi);
    }

    private int so(Player p, String duoi) {
        return p.getPersistentDataContainer().getOrDefault(khoa(duoi), PersistentDataType.INTEGER, 0);
    }

    private void ghi(Player p, String duoi, int v) {
        p.getPersistentDataContainer().set(khoa(duoi), PersistentDataType.INTEGER, v);
    }

    private int thongThao(Player p, int c) {
        return Math.max(0, Math.min(MAX_THONG_THAO, so(p, "skill_" + c + "_uses")));
    }

    private int dang(Player p, int c) {
        return Math.min(3, thongThao(p, c) / 100);
    }

    private double heSo(Player p, int c) {
        return 1 + thongThao(p, c) / (double) MAX_THONG_THAO;
    }

    private int soGiet(Player p, int c) {
        return so(p, "skill_" + c + "_kills");
    }

    private void themGiet(Player p, int c, LivingEntity t) {
        if (!(t instanceof Player) && (t.isDead() || t.getHealth() <= 0)) ghi(p, "skill_" + c + "_kills", soGiet(p, c) + 1);
    }

    private double luyen(Player p, int c) {
        return p.getPersistentDataContainer().getOrDefault(khoa("skill_" + c + "_train"), PersistentDataType.DOUBLE, 0.0);
    }

    boolean daMoKhoa(Player p, int c) {
        return co(p) && so(p, "total_uses") >= MO_KHOA[c];
    }

    private double satThuongDam(Player p) {
        return DAM_SAT_THUONG * heSo(p, 2) + 0.5 * soGiet(p, 2) + luyen(p, 2);
    }

    private double chiSoThucTinh(Player p) {
        return THUC_TINH_CHI_SO + 0.1 * dang(p, 0) + luyen(p, 0) / 100;
    }

    private double giamSatThuong(Player p) {
        return Math.min(0.8, 0.5 + luyen(p, 1) / 100);
    }

    private static double tron(double v) {
        return Math.round(v * 10) / 10.0;
    }

    /**
     * Một nhịp luyện (0,5 giây). Chiêu sát thương cộng điểm, chiêu cộng % thì cộng %,
     * chiêu không có cả hai thì không luyện được. Trả về dòng hiện trên action bar.
     */
    String luyenTick(Player p, ItemStack cam, double moiLan) {
        if (!laChieu(cam)) return "§7Cầm chiêu cần luyện trên tay chính.";
        int c = chiSoChieu(cam);
        if (c < 0 || !daMoKhoa(p, c)) return "§7Chiêu này chưa mở.";
        if (c == 3) return "§7Kẻ Săn Mồi không có sát thương hay % để luyện.";
        double toiDa = c == 0 ? 100 : c == 1 ? 30 : Double.MAX_VALUE;
        double moi = Math.min(toiDa, luyen(p, c) + moiLan);
        p.getPersistentDataContainer().set(khoa("skill_" + c + "_train"), PersistentDataType.DOUBLE, moi);
        String het = moi >= toiDa ? " §6(tối đa)" : "";
        return switch (c) {
            case 0 -> "§c⚡ Luyện: +" + tron(moi) + "% sức mạnh Thức Tỉnh" + het;
            case 1 -> "§c❤ Luyện: +" + tron(moi) + "% giảm sát thương" + het;
            default -> "§6👊 Luyện: +" + tron(moi) + " sát thương";
        };
    }

    private String dongChiSo(Player p, int c) {
        return switch (c) {
            case 0 -> "§7Sức mạnh khi thức tỉnh: §c+" + Math.round(chiSoThucTinh(p) * 100) + "% §7(mob đã giết: " + soGiet(p, 0) + ")";
            case 1 -> "§7Giảm sát thương: §b" + Math.round(giamSatThuong(p) * 100) + "% §7trong " + (NHIP_TIM_GIAY + 2 * dang(p, 1)) + "s";
            case 2 -> "§7Sát thương: §c" + tron(satThuongDam(p)) + " §7(mob đã giết: " + soGiet(p, 2) + ") · tầm " + DAM_TAM_XA[dang(p, 2)] + " ô";
            default -> "§7Vòm bán kính §c" + tron(banKinhVom(p)) + " §7ô trong " + (VOM_GIAY + dang(p, 3)) + "s";
        };
    }

    private double banKinhVom(Player p) {
        return VOM_R + 1.5 * dang(p, 3);
    }

    private void ghiNhanSuDung(Player p, int c) {
        int tong = so(p, "total_uses") + 1;
        ghi(p, "total_uses", tong);
        int luot = thongThao(p, c);
        if (luot < MAX_THONG_THAO) {
            ghi(p, "skill_" + c + "_uses", ++luot);
            if (luot % 100 == 0) {
                p.sendMessage("§c✦ " + DANG[c][luot / 100] + " tiến hóa thành dạng " + (luot / 100) + "/3!");
                AdrenalineVfx.thucTinh(plugin, p);
                AdrenalineVfx.baKhi(plugin, p);
                p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.4f);
            }
        }
        for (int k = 1; k < 4; k++)
            if (tong == MO_KHOA[k]) {
                p.sendMessage("§c✦ Đã mở chiêu §f" + DANG[k][0] + "§c!");
                dua(p, k);
            }
    }

    /** Xóa toàn bộ thông thạo, lượt dùng, điểm giết và điểm luyện. */
    void xoaTienTrinh(Player p) {
        var pdc = p.getPersistentDataContainer();
        pdc.remove(khoa("total_uses"));
        for (int c = 0; c < 4; c++)
            for (String d : new String[]{"_uses", "_kills", "_train"}) pdc.remove(khoa("skill_" + c + d));
    }

    /** Lệnh /dongmauadmin cho người mang dòng máu Adrenaline. */
    boolean admin(CommandSender s, Player t, String lenh, Integer chieu, Integer diem) {
        switch (lenh) {
            case "xem" -> {
                s.sendMessage("§c" + t.getName() + ": Adrenaline");
                for (int c = 0; c < 4; c++)
                    s.sendMessage("§7" + (c + 1) + ". " + DANG[c][dang(t, c)] + ": §f" + thongThao(t, c) + "/" + MAX_THONG_THAO);
                return true;
            }
            case "max" -> {
                ghi(t, "total_uses", MO_KHOA[3]);
                for (int c = 0; c < 4; c++) ghi(t, "skill_" + c + "_uses", MAX_THONG_THAO);
            }
            case "set" -> {
                if (chieu == null || chieu < 1 || chieu > 4 || diem == null || diem < 0 || diem > MAX_THONG_THAO) return false;
                ghi(t, "total_uses", Math.max(so(t, "total_uses"), MO_KHOA[chieu - 1]));
                ghi(t, "skill_" + (chieu - 1) + "_uses", diem);
            }
            case "hoichieu" -> hoi.keySet().removeIf(k -> k.startsWith(t.getUniqueId().toString()));
            case "item" -> { }
            default -> {
                return false;
            }
        }
        khoiPhuc(t);
        s.sendMessage("§aĐã thực hiện '" + lenh + "' cho " + t.getName() + ".");
        return true;
    }

    /** Đưa lại (và cập nhật tên, mô tả) mọi chiêu đã mở. */
    void khoiPhuc(Player p) {
        for (int c = 0; c < 4; c++)
            if (daMoKhoa(p, c)) dua(p, c);
    }

    Adrenaline(Plugin plugin) {
        this.plugin = plugin;
        this.khoaMau = new NamespacedKey(plugin, "dongmau"); // chung khóa với các dòng máu khác
        this.khoaDo = new NamespacedKey(plugin, "adrenaline_chieu");
        this.khoaChiSo = new NamespacedKey(plugin, "adrenaline_chiso");
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 2L);
    }

    boolean co(Player p) {
        return ID.equals(p.getPersistentDataContainer().get(khoaMau, PersistentDataType.STRING));
    }

    void thucTinh(Player p) {
        p.getPersistentDataContainer().set(khoaMau, PersistentDataType.STRING, ID);
        p.sendTitle("§c§lHUYẾT MẠCH ADRENALINE", "§fTim bạn đập dồn dập...", 10, 70, 20);
        p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1.2f);
        AdrenalineVfx.thucTinh(plugin, p);
        dua(p, 0);
        AdrenalineVfx.baKhi(plugin, p);
        p.sendMessage("§cCầm chiêu và chuột phải để dùng. Xem kỹ năng: §f/menudongmau");
    }

    /** Gỡ mọi trạng thái (khi bỏ dòng máu, chết, thoát). */
    void thuHoi(Player p) {
        trangThai.remove(p.getUniqueId());
        xoaVom(vom.remove(p.getUniqueId()));
        datChiSo(p, 0);
    }

    // ================= VẬT PHẨM & MENU =================

    private static List<String> moTa(int c) {
        return switch (c) {
            case 0 -> List.of("§7Tự kích hoạt khi máu dưới 30%, hoặc chuột phải.",
                    "§7Bá khí không cho địch lại gần " + BA_KHI_GIAY + "s, Hắc Thiểm 4 đoạn " + THUC_TINH_GIAY + "s.");
            case 1 -> List.of("§7Hồi phục và giảm sát thương nhận vào.");
            case 2 -> List.of("§7Chuột phải rồi đấm một cái: xung lực phá mọi thứ.");
            default -> List.of("§7Vòm nhốt địch: mù, chậm, không thoát được.");
        };
    }

    private List<String> lore(Player p, int c) {
        int luot = thongThao(p, c), d = dang(p, c);
        List<String> l = new ArrayList<>(moTa(c));
        l.add("§eHồi chiêu: " + HOI[c] + " giây");
        l.add(dongChiSo(p, c));
        l.add("§7Dạng: §c" + DANG[c][d]);
        l.add(d < 3 ? "§7Thông thạo: §e" + luot + "/" + ((d + 1) * 100) + " §7→ tiến hóa"
                : "§7Thông thạo: §6" + MAX_THONG_THAO + "/" + MAX_THONG_THAO + " §7(tối đa)");
        return l;
    }

    private ItemStack vatPham(Player p, int c) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(MAU_TEN[c] + DANG[c][dang(p, c)]);
        List<String> l = lore(p, c);
        l.add("§eChuột phải để thi triển");
        m.setLore(l);
        m.setCustomModelData(920032 + c);
        m.getPersistentDataContainer().set(khoaDo, PersistentDataType.BYTE, (byte) (c + 1));
        it.setItemMeta(m);
        return it;
    }

    boolean laChieu(ItemStack it) {
        return it != null && it.hasItemMeta()
                && it.getItemMeta().getPersistentDataContainer().has(khoaDo, PersistentDataType.BYTE);
    }

    /** 0-3, hoặc -1 nếu là vật phẩm bản cũ. */
    private int chiSoChieu(ItemStack it) {
        int v = it.getItemMeta().getPersistentDataContainer().getOrDefault(khoaDo, PersistentDataType.BYTE, (byte) 0);
        return v >= 1 && v <= 4 ? v - 1 : -1;
    }

    /** Cập nhật tại chỗ nếu đã có, chưa có thì thêm vào túi. */
    private void dua(Player p, int c) {
        var tui = p.getInventory();
        for (int o = 0; o < tui.getSize(); o++) {
            ItemStack i = tui.getItem(o);
            if (laChieu(i) && chiSoChieu(i) == c) {
                tui.setItem(o, vatPham(p, c));
                return;
            }
        }
        if (!tui.addItem(vatPham(p, c)).isEmpty())
            p.sendMessage("§cTúi đầy, lấy chiêu sau trong /menudongmau.");
    }

    private void dat(Inventory inv, int o, Material mat, String ten, List<String> lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(ten);
        m.setLore(lore);
        it.setItemMeta(m);
        inv.setItem(o, it);
    }

    void moMenu(Player p) {
        khoiPhuc(p);
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, 27, "§8Huyết Mạch Adrenaline");
        int tong = so(p, "total_uses"), ke = -1;
        for (int c = 0; c < 4; c++) {
            boolean mo = daMoKhoa(p, c);
            if (!mo && ke < 0) ke = c;
            List<String> l = lore(p, c);
            l.add(mo ? "§aĐã mở — bấm để nhận vật phẩm" : "§cMở sau " + MO_KHOA[c] + " lượt dùng kỹ năng");
            if (mo) {
                ItemStack icon = vatPham(p, c);
                ItemMeta im = icon.getItemMeta();
                im.setDisplayName("§c[" + (c + 1) + "] " + DANG[c][dang(p, c)]);
                im.setLore(l);
                icon.setItemMeta(im);
                m.inv.setItem(1 + c * 2, icon);
            } else dat(m.inv, 1 + c * 2, Material.GRAY_DYE, "§c[" + (c + 1) + "] " + DANG[c][0], l);
        }
        dat(m.inv, 13, Material.EXPERIENCE_BOTTLE, "§cTiến trình huyết mạch", List.of("§7Tổng lượt dùng: §f" + tong,
                ke < 0 ? "§aĐã mở hết kỹ năng chủ động" : "§eKỹ năng kế: " + DANG[ke][0] + " §7(" + tong + "/" + MO_KHOA[ke] + ")",
                "§7Kỹ năng 2/3/4 mở tại 50/100/150 lượt."));
        m.inv.setItem(15, luyenMau.congCu(true));
        dat(m.inv, 19, Material.BLAZE_POWDER, "§cCuồng Huyết", List.of("§7Máu dưới 50%: +30% chỉ số.", "§eBị động", "§aĐã thức tỉnh"));
        dat(m.inv, 21, Material.TOTEM_OF_UNDYING, "§cBất Khuất",
                List.of("§7Máu còn 10%: bất tử " + BAT_TU_GIAY + "s, hồi " + BAT_TU_HOI + "s.", "§eBị động", "§aĐã thức tỉnh"));
        dat(m.inv, 23, Material.REDSTONE, "§cChuyển Hóa",
                List.of("§7Nửa sát thương nhận vào cộng cho đòn kế tiếp.", "§eBị động", "§aĐã thức tỉnh"));
        dat(m.inv, 25, Material.FERMENTED_SPIDER_EYE, "§cGiọt Cuối Cùng",
                List.of("§7Còn 1% máu: đòn kế tiếp x" + (int) CU_CUOI_HE_SO + ".", "§eBị động", "§aĐã thức tỉnh"));
        p.openInventory(m.inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || !co(p)) return;
        int o = e.getRawSlot();
        if (o == 15) {
            luyenMau.nhan(p, true);
            return;
        }
        int c = (o == 1 || o == 3 || o == 5 || o == 7) ? (o - 1) / 2 : -1;
        if (c < 0) return;
        if (!daMoKhoa(p, c)) {
            p.sendMessage("§cCần dùng kỹ năng tổng cộng " + MO_KHOA[c] + " lần để mở kỹ năng này.");
            return;
        }
        dua(p, c);
        p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.7f, 1.4f);
    }

    @EventHandler
    public void onKeo(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    // ================= DÙNG CHIÊU =================

    @EventHandler
    public void onDung(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !laChieu(e.getItem())
                || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)
                || LuyenMau.laKhoi(e.getClickedBlock())) return; // bấm khối luyện là để ngồi
        e.setCancelled(true);
        Player p = e.getPlayer();
        trangThai(p).boQuaVung = System.currentTimeMillis() + 300; // chuột phải không tính là đấm
        if (!co(p)) {
            p.sendMessage("§cBạn không mang dòng máu Adrenaline.");
            return;
        }
        int c = chiSoChieu(e.getItem());
        if (c < 0) { // vật phẩm bản cũ
            p.getInventory().setItemInMainHand(null);
            khoiPhuc(p);
            return;
        }
        if (!daMoKhoa(p, c)) {
            p.sendMessage("§cKỹ năng này chưa mở. Cần tổng cộng " + MO_KHOA[c] + " lượt dùng.");
            return;
        }
        if (luyenMau.dangLuyen(p)) {
            p.sendActionBar("§7Đang luyện máu, Shift để đứng dậy rồi mới dùng chiêu.");
            return;
        }
        TrangThai s = trangThai(p);
        long now = System.currentTimeMillis();
        switch (c) {
            case 0 -> {
                thucTinhAdrenaline(p, s);
                return; // tự ghi lượt dùng bên trong
            }
            case 1 -> {
                if (!san(p, "nhip", HOI[1])) return;
                int giay = NHIP_TIM_GIAY + 2 * dang(p, 1);
                s.nhipTimDen = now + giay * 1000L;
                p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, giay * 20, 2));
                p.sendActionBar("§c❤ Nhịp tim tăng tốc!");
            }
            case 2 -> {
                if (!san(p, "dam", HOI[2])) return;
                s.tuLucTu = now + 300;
                s.tuLucDen = now + 10_000;
                p.sendTitle("§6§lNGHIÊM TÚC", "§fĐấm một cái!", 3, 30, 8);
                p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 1.6f);
            }
            default -> {
                if (!san(p, "vom", HOI[3])) return;
                moVom(p);
            }
        }
        ghiNhanSuDung(p, c);
        dua(p, c);
    }

    private boolean san(Player p, String chieu, int giay) {
        String k = p.getUniqueId() + chieu;
        long now = System.currentTimeMillis(), den = hoi.getOrDefault(k, 0L);
        if (den > now) {
            p.sendActionBar("§cHồi chiêu: " + ((den - now) / 1000 + 1) + "s");
            return false;
        }
        hoi.put(k, now + giay * 1000L);
        return true;
    }

    private boolean hetHoi(Player p, String chieu) {
        return hoi.getOrDefault(p.getUniqueId() + chieu, 0L) <= System.currentTimeMillis();
    }

    private TrangThai trangThai(Player p) {
        return trangThai.computeIfAbsent(p.getUniqueId(), k -> new TrangThai());
    }

    // ================= VÒNG LẶP =================

    private void tick() {
        nhip += 2;
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!co(p) || p.isDead()) continue;
            TrangThai s = trangThai(p);
            AttributeInstance max = p.getAttribute(Compat.MAX_HEALTH);
            if (max == null) continue;
            double tiLe = p.getHealth() / max.getValue();
            if (tiLe < 0.3 && p.getGameMode() != GameMode.SPECTATOR && hetHoi(p, "thuc")) thucTinhAdrenaline(p, s);
            if (s.baKhiDen > now) giuKhoangCach(p);
            boolean thuc = s.thucTinhDen > now;
            double chiSo = (tiLe < 0.5 ? BI_DONG_CHI_SO : 0) + (thuc ? THUC_TINH_CHI_SO : 0);
            datChiSo(p, chiSo);
            if (thuc) {
                AdrenalineVfx.haoQuang(p, nhip);
                if (nhip % 20 == 0)
                    p.sendActionBar("§4⚡ Thức tỉnh: " + ((s.thucTinhDen - now) / 1000 + 1) + "s");
            } else if (chiSo > 0 && nhip % 6 == 0) {
                p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1, 0), 8, 0.4, 0.6, 0.4, 0,
                        AdrenalineVfx.DO);
            }
            if (s.nhipTimDen > now) AdrenalineVfx.nhipTim(p, nhip);
            if (s.tuLucDen > now) AdrenalineVfx.tuLuc(p, nhip);
            if (s.batTuDen > now) AdrenalineVfx.batTu(p);
            if (s.cuCuoi || s.nangLuong >= 5)
                p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1.2, 0),
                        s.cuCuoi ? 20 : 5, 0.5, 0.5, 0.5, 0, s.cuCuoi ? AdrenalineVfx.DEN : AdrenalineVfx.VANG);
        }
        tickVom(now);
    }

    private void datChiSo(Player p, double them) {
        Attribute[] ds = {Compat.MOVEMENT_SPEED, Compat.ATTACK_SPEED, Compat.ARMOR, Compat.ARMOR_TOUGHNESS,
                Compat.KNOCKBACK_RESISTANCE};
        for (Attribute a : ds) {
            AttributeInstance i = p.getAttribute(a);
            if (i == null) continue;
            AttributeModifier cu = null;
            for (AttributeModifier m : i.getModifiers())
                if (khoaChiSo.equals(m.getKey())) cu = m;
            if (cu != null && cu.getAmount() == them) continue;
            if (cu != null) i.removeModifier(cu);
            if (them > 0) i.addTransientModifier(new AttributeModifier(khoaChiSo, them,
                    AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
    }

    // ================= CHIÊU 1: THỨC TỈNH =================

    private void thucTinhAdrenaline(Player p, TrangThai s) {
        if (!san(p, "thuc", THUC_TINH_HOI)) return;
        long now = System.currentTimeMillis();
        s.thucTinhDen = now + THUC_TINH_GIAY * 1000L;
        s.baKhiDen = now + BA_KHI_GIAY * 1000L;
        s.doan = 0;
        p.sendTitle("§4§lTHỨC TỈNH", "§cBÁ KHÍ", 5, 40, 10);
        p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 1.4f);
        p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 1f, 0.5f);
        AdrenalineVfx.thucTinh(plugin, p);
        AdrenalineVfx.baKhi(plugin, p);
        ghiNhanSuDung(p, 0);
        dua(p, 0);
    }

    /** Đẩy nhẹ vừa đủ ra khỏi vòng bá khí, không hất đi xa. */
    private void giuKhoangCach(Player p) {
        for (LivingEntity t : quanh(p, p.getLocation(), BA_KHI_R)) {
            double xa = t.getLocation().distance(p.getLocation());
            if (xa < BA_KHI_R) day(t, huongRa(p.getLocation(), t).multiply(0.15 + (BA_KHI_R - xa) * 0.18).setY(0.08));
        }
    }

    // ================= ĐÒN ĐÁNH =================

    private static boolean tayHoacVuKhi(Material m) {
        String n = m.name();
        return m.isAir() || n.endsWith("_SWORD") || n.endsWith("_AXE") || n.endsWith("_SPEAR")
                || n.equals("TRIDENT") || n.equals("MACE");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDanh(EntityDamageByEntityEvent e) {
        if (dangDanh || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || !(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity t)
                || t instanceof ArmorStand || t.hasMetadata("NPC") || !co(p)) return;
        TrangThai s = trangThai(p);
        long now = System.currentTimeMillis();
        AttributeInstance max = p.getAttribute(Compat.MAX_HEALTH);
        double satThuong = e.getDamage() + s.nangLuong;
        s.nangLuong = 0;

        int doan = 0;
        if (s.thucTinhDen > now && camDam(p) && now - s.lanDon >= 300) {
            doan = doanKe(s, now);
            satThuong += HAC_THIEM[doan - 1] * heSo(p, 0) + 0.5 * soGiet(p, 0);
        }
        double chiSo = (max != null && p.getHealth() < max.getValue() * 0.5 ? BI_DONG_CHI_SO : 0)
                + (s.thucTinhDen > now ? chiSoThucTinh(p) : 0);
        satThuong *= 1 + chiSo;
        if (s.cuCuoi) {
            s.cuCuoi = false;
            satThuong *= CU_CUOI_HE_SO;
            AdrenalineVfx.hacThiem(plugin, t.getLocation().add(0, 1, 0), 3);
            p.sendActionBar("§4§lGIỌT ADRENALINE CUỐI CÙNG!");
        }
        e.setDamage(satThuong);
        if (doan > 0) {
            hacThiem(p, t, doan);
            if (e.getFinalDamage() >= t.getHealth() && !(t instanceof Player))
                ghi(p, "skill_0_kills", soGiet(p, 0) + 1);
        }
    }

    /** Tay không, vũ khí hoặc chính vật phẩm chiêu đều đấm được. */
    private boolean camDam(Player p) {
        ItemStack it = p.getInventory().getItemInMainHand();
        return tayHoacVuKhi(it.getType()) || laChieu(it);
    }

    private int doanKe(TrangThai s, long now) {
        if (now - s.combo > 4000) s.doan = 0;
        s.combo = s.lanDon = now;
        int doan = s.doan + 1;
        s.doan = doan % 4;
        return doan;
    }

    /** Vung tay mà đòn thường không trúng: vẫn tung đoạn đấm kế tiếp (kèm VFX). */
    private void vungHacThiem(Player p, TrangThai s, long now) {
        if (s.thucTinhDen <= now || s.boQuaVung > now || now - s.lanDon < 300 || !camDam(p)) return;
        var hit = p.getWorld().rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), 4, 0.6,
                x -> x instanceof LivingEntity l && hopLe(p, l));
        LivingEntity t = hit != null && hit.getHitEntity() instanceof LivingEntity l ? l : null;
        if (t == null && p.getTargetBlockExact(4) != null) return; // đang đào khối
        int doan = doanKe(s, now);
        if (t != null && danh(p, t, (HAC_THIEM[doan - 1] * heSo(p, 0) + 0.5 * soGiet(p, 0)) * (1 + chiSoThucTinh(p))))
            themGiet(p, 0, t);
        hacThiem(p, t, doan);
    }

    private void hacThiem(Player p, LivingEntity t, int doan) {
        Location cham = t != null ? t.getLocation().add(0, t.getHeight() / 2, 0)
                : p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(3));
        AdrenalineVfx.nam(plugin, p, cham, doan);
        AdrenalineVfx.hacThiem(plugin, cham, doan);
        p.sendActionBar("§8§l⚡ §4§lHẮC THIỂM §f" + doan + "/4");
        if (doan == 4) p.sendTitle("§4§l黒閃", "§8§lHẮC THIỂM", 0, 14, 6);
        else if (t != null) t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 12, 6)); // khựng đòn
        Vector huong = p.getLocation().getDirection().setY(0);
        if (huong.lengthSquared() < 0.01) huong = new Vector(0, 0, 1);
        huong.normalize();
        Vector nem = huong;
        // trễ 1 tick để không bị lực đẩy mặc định ghi đè
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            if (t != null && doan <= 2) day(t, new Vector(0, -0.8 * doan, 0));
            else if (t != null && doan == 4) day(t, nem.clone().multiply(3.5).setY(1.0));
            if (doan >= 3)
                for (LivingEntity o : quanh(p, cham, doan == 3 ? 5 : 4)) {
                    if (o.equals(t) || !danh(p, o, doan == 3 ? 8 : 12)) continue;
                    day(o, huongRa(cham, o).multiply(1.3).setY(0.5));
                }
            if (doan == 3 && t != null) day(t, new Vector(0, -1, 0));
        });
    }

    // ================= NHẬN SÁT THƯƠNG =================

    private static boolean boQua(EntityDamageEvent e) {
        return e.getCause() == EntityDamageEvent.DamageCause.KILL
                || e.getCause() == EntityDamageEvent.DamageCause.VOID;
    }

    /** Bất tử và giảm 50% của nhịp tim. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDo(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || boQua(e) || !co(p)) return;
        TrangThai s = trangThai(p);
        long now = System.currentTimeMillis();
        if (s.batTuDen > now) e.setCancelled(true);
        else if (s.nhipTimDen > now) e.setDamage(e.getDamage() * (1 - giamSatThuong(p)));
    }

    /** Bất Khuất, Chuyển Hóa và Giọt Cuối Cùng. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBiThuong(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || boQua(e) || !co(p) || e.getFinalDamage() <= 0) return;
        AttributeInstance max = p.getAttribute(Compat.MAX_HEALTH);
        if (max == null) return;
        TrangThai s = trangThai(p);
        s.nangLuong = Math.min(NANG_LUONG_TOI_DA, s.nangLuong + e.getFinalDamage() * NANG_LUONG_TI_LE);
        double con = p.getHealth() - e.getFinalDamage();
        if (con <= max.getValue() * 0.1 && hetHoi(p, "batTu") && san(p, "batTu", BAT_TU_HOI)) {
            s.batTuDen = System.currentTimeMillis() + BAT_TU_GIAY * 1000L;
            if (con <= max.getValue() * 0.01) { // đòn chí tử: giữ lại 1% máu
                e.setCancelled(true);
                con = max.getValue() * 0.01;
                p.setHealth(con);
            }
            p.sendTitle("§6§lBẤT KHUẤT", "§fBất tử " + BAT_TU_GIAY + " giây", 3, 40, 10);
            p.playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, 0.8f, 1.3f);
            AdrenalineVfx.batTu(p);
        }
        if (con > 0 && con <= max.getValue() * 0.01) s.cuCuoi = true;
    }

    // ================= CHIÊU 3: CÚ ĐẤM NGHIÊM TÚC =================

    @EventHandler
    public void onVung(PlayerAnimationEvent e) {
        if (e.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        Player p = e.getPlayer();
        TrangThai s = trangThai.get(p.getUniqueId());
        long now = System.currentTimeMillis();
        if (s == null || !co(p)) return;
        if (s.tuLucDen <= now) {
            vungHacThiem(p, s, now);
            return;
        }
        if (s.tuLucTu > now) return;
        s.tuLucDen = 0;
        damNghiemTuc(p);
    }

    private void damNghiemTuc(Player p) {
        Location goc = p.getEyeLocation(), chan = p.getLocation().clone();
        Vector huong = goc.getDirection().normalize();
        World w = p.getWorld();
        int d0 = dang(p, 2), tamXa = DAM_TAM_XA[d0];
        double he = 1 + 0.2 * d0, sat = satThuongDam(p);
        w.playSound(goc, Sound.ENTITY_WARDEN_SONIC_BOOM, 3f, 0.6f);
        w.playSound(goc, Sound.ENTITY_GENERIC_EXPLODE, 3f, 0.5f);
        w.playSound(goc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 2f, 0.7f);
        AdrenalineVfx.nghiemTuc(plugin, goc, huong, tamXa, he);
        AdrenalineVfx.songXungLuc(plugin, chan, 6 * he);
        Set<UUID> daTrung = new HashSet<>();
        Set<Block> daXet = new HashSet<>();
        new BukkitRunnable() {
            int d = 1, daPha = 0;

            @Override
            public void run() {
                for (int i = 0; i < 2 && d <= tamXa; i++, d++) {
                    Location tam = goc.clone().add(huong.clone().multiply(d));
                    double r = Math.min(9, (1.5 + d * 0.13) * he);
                    if (d % 2 == 0) AdrenalineVfx.latSongDam(tam, huong, r);
                    for (LivingEntity t : quanh(p, tam, r + 0.5)) {
                        if (!daTrung.add(t.getUniqueId()) || !danh(p, t, sat)) continue;
                        themGiet(p, 2, t);
                        day(t, huong.clone().multiply(3).setY(0.9));
                    }
                    if (DAM_PHA_KHOI) daPha = phaKhoi(p, chan, tam, r, daPha, DAM_NGAN_SACH[d0], daXet);
                }
                if (d > tamXa || !p.isOnline() || !p.getWorld().equals(goc.getWorld()) || !co(p)) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Phá khối trong lát cắt. Hỏi BlockBreakEvent để vùng được bảo vệ không bị phá. */
    private int phaKhoi(Player p, Location chan, Location tam, double r, int daPha, int toiDa, Set<Block> daXet) {
        int k = (int) Math.ceil(r);
        for (int x = -k; x <= k; x++)
            for (int y = -k; y <= k; y++)
                for (int z = -k; z <= k; z++) {
                    if (daPha >= toiDa) return daPha;
                    if (x * x + y * y + z * z > r * r) continue;
                    Block b = tam.clone().add(x, y, z).getBlock();
                    if (!daXet.add(b)) continue;
                    float cung = b.getType().getHardness();
                    // chỉ giữ nền ngay quanh chân; bỏ qua khối không phá được, obsidian, rương/lò, khối luyện
                    double dx = b.getX() + 0.5 - chan.getX(), dz = b.getZ() + 0.5 - chan.getZ();
                    if ((b.getY() < chan.getBlockY() && dx * dx + dz * dz < 6.25) || b.isEmpty() || b.isLiquid()
                            || cung < 0 || cung >= 30 || b.getState() instanceof TileState || LuyenMau.laKhoi(b)) continue;
                    BlockBreakEvent ev = new BlockBreakEvent(b, p);
                    ev.setDropItems(false);
                    Bukkit.getPluginManager().callEvent(ev);
                    if (ev.isCancelled()) continue;
                    if (daPha % 12 == 0)
                        b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 15,
                                0.4, 0.4, 0.4, b.getBlockData());
                    b.setType(Material.AIR, false);
                    daPha++;
                }
        return daPha;
    }

    // ================= CHIÊU 4: KẺ SĂN MỒI =================

    private void moVom(Player p) {
        Vom v = new Vom();
        v.tam = p.getLocation().clone();
        v.den = System.currentTimeMillis() + (VOM_GIAY + dang(p, 3)) * 1000L;
        v.r = banKinhVom(p);
        for (Entity en : v.tam.getWorld().getNearbyEntities(v.tam, v.r, v.r, v.r)) {
            // nhốt mọi người và mọi sinh vật bên trong, trừ chủ chiêu và thú của họ
            if (!(en instanceof LivingEntity t) || en.equals(p) || !trong(v, en.getLocation())
                    || t instanceof ArmorStand || t.hasMetadata("NPC") || t.isInvulnerable()
                    || (t instanceof Tameable pet && p.equals(pet.getOwner()))) continue;
            if (t instanceof Player o && (!p.getWorld().getPVP() || o.getGameMode() == GameMode.CREATIVE
                    || o.getGameMode() == GameMode.SPECTATOR)) continue;
            if (danh(p, t, 1)) v.nhot.add(t.getUniqueId()); // vùng được bảo vệ thì không nhốt
        }
        xoaVom(vom.put(p.getUniqueId(), v));
        v.khoi = Khoi.vom(plugin, v.tam, v.r);
        Khoi.vong(plugin, v.tam.clone().add(0, 0.3, 0), new Vector(0, 1, 0), 1, v.r, 0.4f,
                Material.REDSTONE_BLOCK, Color.RED, 16);
        p.playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 0.8f, 0.6f);
        p.sendTitle("§4§lKẺ SĂN MỒI", "§7Không ai thoát được", 5, 30, 10);
        p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_ROAR, 2f, 1.2f);
        AdrenalineVfx.songXungLuc(plugin, v.tam, v.r);
        AdrenalineVfx.baKhi(plugin, p);
    }

    private void tickVom(long now) {
        Iterator<Map.Entry<UUID, Vom>> it = vom.entrySet().iterator();
        while (it.hasNext()) {
            var muc = it.next();
            Vom v = muc.getValue();
            Player chu = Bukkit.getPlayer(muc.getKey());
            if (chu == null || chu.isDead() || v.den <= now || !chu.getWorld().equals(v.tam.getWorld())
                    || chu.getLocation().distanceSquared(v.tam) > v.r * v.r * 2.25) {
                xoaVom(v);
                it.remove();
                continue;
            }
            if (nhip % 4 == 0) AdrenalineVfx.vom(v.tam, v.r, nhip);
            for (UUID id : v.nhot) {
                if (!(Bukkit.getEntity(id) instanceof LivingEntity t) || t.isDead()
                        || !t.getWorld().equals(v.tam.getWorld())) continue;
                t.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 30, 0));
                t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 2));
                t.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 30, 1));
                double xa = t.getLocation().distance(v.tam);
                if (xa > v.r + 2) t.teleport(v.tam);
                else if (xa > v.r - 1) t.setVelocity(huongRa(v.tam, t).multiply(-0.8).setY(0.2));
            }
            for (Entity en : v.tam.getWorld().getNearbyEntities(v.tam, v.r + 1, v.r + 1, v.r + 1)) {
                if (!(en instanceof LivingEntity t) || en.equals(chu) || v.nhot.contains(en.getUniqueId())
                        || en instanceof ArmorStand || en.hasMetadata("NPC")) continue;
                if (en instanceof Player o && (o.getGameMode() == GameMode.SPECTATOR || !o.getWorld().getPVP()))
                    continue;
                if (t.getLocation().distanceSquared(v.tam) < (v.r + 1) * (v.r + 1))
                    t.setVelocity(huongRa(v.tam, t).multiply(0.9).setY(0.3));
            }
        }
    }

    private static void xoaVom(Vom v) {
        if (v != null) v.khoi.forEach(Entity::remove);
    }

    /** Người bị nhốt không dùng ngọc ender, quả chorus hay lệnh dịch chuyển để thoát. */
    @EventHandler(ignoreCancelled = true)
    public void onDichChuyen(PlayerTeleportEvent e) {
        var c = e.getCause();
        if (c != PlayerTeleportEvent.TeleportCause.ENDER_PEARL && c != PlayerTeleportEvent.TeleportCause.COMMAND
                && !c.name().contains("CHORUS") && !c.name().contains("CONSUMABLE")) return;
        for (Vom v : vom.values())
            if (v.nhot.contains(e.getPlayer().getUniqueId())) {
                e.setCancelled(true);
                e.getPlayer().sendActionBar("§4Bạn đang bị Kẻ Săn Mồi nhốt!");
                return;
            }
    }

    /** Tên và đạn từ ngoài vòm không xuyên được vào trong. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBanVaoVom(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Projectile dan) || !(dan.getShooter() instanceof LivingEntity ban)) return;
        for (Vom v : vom.values())
            if (trong(v, e.getEntity().getLocation()) && !trong(v, ban.getLocation())) {
                e.setCancelled(true);
                return;
            }
    }

    private boolean trong(Vom v, Location l) {
        return v.tam.getWorld().equals(l.getWorld()) && v.tam.distanceSquared(l) <= v.r * v.r;
    }

    // ================= TIỆN ÍCH =================

    private boolean hopLe(Player p, LivingEntity t) {
        if (t.equals(p) || t.isDead() || t.isInvulnerable() || t instanceof ArmorStand || t.hasMetadata("NPC"))
            return false;
        if (t instanceof Player o)
            return p.getWorld().getPVP() && o.getGameMode() != GameMode.CREATIVE
                    && o.getGameMode() != GameMode.SPECTATOR;
        // chỉ quái thù địch hoặc mob đang nhắm vào mình, không đánh dân làng và thú nuôi
        return t instanceof Enemy || (t instanceof Mob m && p.equals(m.getTarget()));
    }

    private List<LivingEntity> quanh(Player p, Location tam, double r) {
        List<LivingEntity> ds = new ArrayList<>();
        for (Entity en : tam.getWorld().getNearbyEntities(tam, r, r, r))
            if (en instanceof LivingEntity t && hopLe(p, t)) ds.add(t);
        return ds;
    }

    /** true nếu đòn thật sự trúng (không bị plugin bảo vệ vùng chặn). */
    private boolean danh(Player p, LivingEntity t, double satThuong) {
        double truoc = t.getHealth() + t.getAbsorptionAmount();
        boolean cu = dangDanh;
        dangDanh = true;
        try {
            t.setNoDamageTicks(0);
            t.damage(satThuong, p);
        } finally {
            dangDanh = cu;
        }
        return t.isDead() || t.getHealth() + t.getAbsorptionAmount() < truoc;
    }

    private static Vector huongRa(Location tam, Entity t) {
        Vector v = t.getLocation().toVector().subtract(tam.toVector()).setY(0);
        return v.lengthSquared() < 0.01 ? new Vector(0, 0, 1) : v.normalize();
    }

    private static void day(LivingEntity t, Vector v) {
        if (!t.isDead()) t.setVelocity(v);
    }

    // ================= DỌN DẸP =================

    @EventHandler
    public void onVut(PlayerDropItemEvent e) {
        if (laChieu(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    @EventHandler
    public void onChet(PlayerDeathEvent e) {
        e.getDrops().removeIf(this::laChieu);
        thuHoi(e.getEntity());
    }

    @EventHandler
    public void onHoiSinh(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline() && co(p)) khoiPhuc(p);
        });
    }

    @EventHandler
    public void onThoat(PlayerQuitEvent e) {
        thuHoi(e.getPlayer());
    }

    @EventHandler
    public void onCheTao(PrepareItemCraftEvent e) {
        for (ItemStack i : e.getInventory().getMatrix())
            if (laChieu(i)) e.getInventory().setResult(null);
    }
}
