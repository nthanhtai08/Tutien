package com.tutien.dongmau;

import com.tutien.compat.Compat;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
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
    private static final double[] HAC_THIEM = {4, 8, 12, 24};
    private static final int NHIP_TIM_GIAY = 10, NHIP_TIM_HOI = 40;
    private static final int DAM_HOI = 45, DAM_TAM_XA = 24;
    private static final double DAM_SAT_THUONG = 40;
    private static final boolean DAM_PHA_KHOI = true;      // false: cú đấm không phá địa hình
    private static final int DAM_KHOI_TOI_DA = 600;
    private static final int VOM_GIAY = 10, VOM_HOI = 60;
    private static final double VOM_R = 10;

    private static final class Menu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    /** Trạng thái chiến đấu tạm thời của một người chơi. */
    private static final class TrangThai {
        long batTuDen, thucTinhDen, nhipTimDen, tuLucDen, tuLucTu, combo;
        double nangLuong;
        boolean cuCuoi;
        int doan;
    }

    private static final class Vom {
        Location tam;
        long den;
        final Set<UUID> nhot = new HashSet<>();
    }

    private final Plugin plugin;
    private final NamespacedKey khoaMau, khoaDo, khoaChiSo;
    private final Map<UUID, TrangThai> trangThai = new HashMap<>();
    private final Map<UUID, Vom> vom = new HashMap<>();
    private final Map<String, Long> hoi = new HashMap<>();
    private boolean dangDanh; // đòn do chiêu gây ra, không kích hoạt lại combo
    private int nhip;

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
        for (int chieu = 2; chieu <= 4; chieu++) dua(p, chieu);
        p.sendMessage("§cCầm chiêu và chuột phải để dùng. Xem kỹ năng: §f/menudongmau");
    }

    /** Gỡ mọi trạng thái (khi bỏ dòng máu, chết, thoát). */
    void thuHoi(Player p) {
        trangThai.remove(p.getUniqueId());
        vom.remove(p.getUniqueId());
        datChiSo(p, 0);
    }

    // ================= VẬT PHẨM & MENU =================

    private static String ten(int chieu) {
        return switch (chieu) {
            case 1 -> "§4§lThức Tỉnh Adrenaline";
            case 2 -> "§c❤ Kích Thích Nhịp Tim";
            case 3 -> "§6👊 Cú Đấm Nghiêm Túc";
            default -> "§5🐺 Kẻ Săn Mồi";
        };
    }

    private static List<String> moTa(int chieu) {
        return switch (chieu) {
            case 1 -> List.of("§eChủ động · tự kích hoạt khi máu dưới 30%",
                    "§7Đẩy văng kẻ ở gần, +100% chỉ số trong " + THUC_TINH_GIAY + "s.",
                    "§7Đánh tay không hoặc vũ khí ra Hắc Thiểm 4 đoạn.", "§8Hồi chiêu: " + THUC_TINH_HOI + "s");
            case 2 -> List.of("§eChủ động · chuột phải",
                    "§7Hồi phục và giảm 50% mọi sát thương trong " + NHIP_TIM_GIAY + "s.",
                    "§8Hồi chiêu: " + NHIP_TIM_HOI + "s");
            case 3 -> List.of("§eChủ động · chuột phải rồi đấm một cái",
                    "§7Xung lực diện rộng phá mọi thứ nó quét qua.", "§8Hồi chiêu: " + DAM_HOI + "s");
            default -> List.of("§eChủ động · chuột phải",
                    "§7Vòm bán kính 10 ô trong " + VOM_GIAY + "s: địch bị mù, chậm,",
                    "§7không thoát được, người ngoài không vào được.", "§8Hồi chiêu: " + VOM_HOI + "s");
        };
    }

    private ItemStack vatPham(int chieu) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(ten(chieu));
        m.setLore(moTa(chieu));
        m.setCustomModelData(920030);
        m.getPersistentDataContainer().set(khoaDo, PersistentDataType.BYTE, (byte) chieu);
        it.setItemMeta(m);
        return it;
    }

    boolean laChieu(ItemStack it) {
        return it != null && it.hasItemMeta()
                && it.getItemMeta().getPersistentDataContainer().has(khoaDo, PersistentDataType.BYTE);
    }

    private int soChieu(ItemStack it) {
        return it.getItemMeta().getPersistentDataContainer().getOrDefault(khoaDo, PersistentDataType.BYTE, (byte) 0);
    }

    private void dua(Player p, int chieu) {
        for (ItemStack i : p.getInventory().getContents())
            if (laChieu(i) && soChieu(i) == chieu) return;
        if (!p.getInventory().addItem(vatPham(chieu)).isEmpty())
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
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, 45, "§8Huyết Mạch Adrenaline");
        dat(m.inv, 10, Material.NETHER_STAR, ten(1), moTa(1));
        for (int chieu = 2; chieu <= 4; chieu++) m.inv.setItem(8 + chieu * 2, vatPham(chieu));
        dat(m.inv, 28, Material.BLAZE_POWDER, "§cCuồng Huyết", List.of("§aBị động", "§7Máu dưới 50%: +30% chỉ số."));
        dat(m.inv, 30, Material.TOTEM_OF_UNDYING, "§cBất Khuất", List.of("§aBị động",
                "§7Máu còn 10% trở xuống: bất tử " + BAT_TU_GIAY + "s.", "§8Hồi: " + BAT_TU_HOI + "s"));
        dat(m.inv, 32, Material.REDSTONE, "§cChuyển Hóa", List.of("§aBị động",
                "§7Một nửa sát thương nhận vào được cộng", "§7vào đòn đánh kế tiếp."));
        dat(m.inv, 34, Material.FERMENTED_SPIDER_EYE, "§cGiọt Cuối Cùng", List.of("§aBị động",
                "§7Còn 1% máu: đòn đánh kế tiếp x" + (int) CU_CUOI_HE_SO + "."));
        p.openInventory(m.inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || !co(p)) return;
        int o = e.getRawSlot();
        if (o == 12 || o == 14 || o == 16) dua(p, (o - 8) / 2);
    }

    @EventHandler
    public void onKeo(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    // ================= DÙNG CHIÊU =================

    @EventHandler
    public void onDung(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !laChieu(e.getItem())
                || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!co(p)) {
            p.sendMessage("§cBạn không mang dòng máu Adrenaline.");
            return;
        }
        int chieu = soChieu(e.getItem());
        TrangThai s = trangThai(p);
        long now = System.currentTimeMillis();
        switch (chieu) {
            case 2 -> {
                if (!san(p, "nhip", NHIP_TIM_HOI)) return;
                s.nhipTimDen = now + NHIP_TIM_GIAY * 1000L;
                p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, NHIP_TIM_GIAY * 20, 2));
                p.sendActionBar("§c❤ Nhịp tim tăng tốc!");
            }
            case 3 -> {
                if (!san(p, "dam", DAM_HOI)) return;
                s.tuLucTu = now + 300;
                s.tuLucDen = now + 10_000;
                p.sendTitle("§6§lNGHIÊM TÚC", "§fĐấm một cái!", 3, 30, 8);
                p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 1.6f);
            }
            case 4 -> {
                if (!san(p, "vom", VOM_HOI)) return;
                moVom(p);
            }
            default -> { // vật phẩm Bộc Phát của bản cũ
                p.getInventory().setItemInMainHand(null);
                for (int i = 2; i <= 4; i++) dua(p, i);
                p.sendMessage("§eChiêu cũ đã được đổi sang bộ chiêu mới.");
            }
        }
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
        s.thucTinhDen = System.currentTimeMillis() + THUC_TINH_GIAY * 1000L;
        s.doan = 0;
        p.sendTitle("§4§lTHỨC TỈNH", "§cADRENALINE", 5, 40, 10);
        p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 1.4f);
        AdrenalineVfx.thucTinh(plugin, p);
        for (LivingEntity t : quanh(p, p.getLocation(), 6)) {
            if (!danh(p, t, 4)) continue;
            day(t, huongRa(p.getLocation(), t).multiply(1.8).setY(0.7));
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
        if (s.thucTinhDen > now && tayHoacVuKhi(p.getInventory().getItemInMainHand().getType())) {
            if (now - s.combo > 4000) s.doan = 0;
            s.combo = now;
            doan = s.doan + 1;
            s.doan = doan % 4;
            satThuong += HAC_THIEM[doan - 1];
        }
        double chiSo = (max != null && p.getHealth() < max.getValue() * 0.5 ? BI_DONG_CHI_SO : 0)
                + (s.thucTinhDen > now ? THUC_TINH_CHI_SO : 0);
        satThuong *= 1 + chiSo;
        if (s.cuCuoi) {
            s.cuCuoi = false;
            satThuong *= CU_CUOI_HE_SO;
            AdrenalineVfx.hacThiem(plugin, t.getLocation().add(0, 1, 0), 3);
            p.sendActionBar("§4§lGIỌT ADRENALINE CUỐI CÙNG!");
        }
        e.setDamage(satThuong);
        if (doan > 0) hacThiem(p, t, doan);
    }

    private void hacThiem(Player p, LivingEntity t, int doan) {
        AdrenalineVfx.hacThiem(plugin, t.getLocation().add(0, 1, 0), doan);
        p.sendActionBar("§8§l⚡ §4§lHẮC THIỂM §f" + doan + "/4");
        Vector huong = p.getLocation().getDirection().setY(0);
        if (huong.lengthSquared() < 0.01) huong = new Vector(0, 0, 1);
        huong.normalize();
        Vector nem = huong;
        // trễ 1 tick để không bị lực đẩy mặc định ghi đè
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            if (doan <= 2) day(t, new Vector(0, -0.8 * doan, 0));
            else if (doan == 4) day(t, nem.clone().multiply(3.5).setY(1.0));
            if (doan >= 3)
                for (LivingEntity o : quanh(p, t.getLocation(), doan == 3 ? 5 : 4)) {
                    if (o.equals(t) || !danh(p, o, doan == 3 ? 8 : 12)) continue;
                    day(o, huongRa(t.getLocation(), o).multiply(1.3).setY(0.5));
                }
            if (doan == 3) day(t, new Vector(0, -1, 0));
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
        else if (s.nhipTimDen > now) e.setDamage(e.getDamage() * 0.5);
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
        if (s == null || s.tuLucDen <= now || s.tuLucTu > now || !co(p)) return;
        s.tuLucDen = 0;
        damNghiemTuc(p);
    }

    private void damNghiemTuc(Player p) {
        Location goc = p.getEyeLocation();
        Vector huong = goc.getDirection().normalize();
        World w = p.getWorld();
        w.playSound(goc, Sound.ENTITY_WARDEN_SONIC_BOOM, 3f, 0.6f);
        w.playSound(goc, Sound.ENTITY_GENERIC_EXPLODE, 3f, 0.5f);
        w.spawnParticle(Particle.EXPLOSION_EMITTER, goc.clone().add(huong.clone().multiply(2)), 2);
        AdrenalineVfx.songXungLuc(plugin, p.getLocation(), 6);
        Set<UUID> daTrung = new HashSet<>();
        new BukkitRunnable() {
            int d = 2, daPha = 0;

            @Override
            public void run() {
                for (int i = 0; i < 2 && d <= DAM_TAM_XA; i++, d++) {
                    Location tam = goc.clone().add(huong.clone().multiply(d));
                    double r = 1.5 + d * 0.13;
                    AdrenalineVfx.latSongDam(tam, huong, r);
                    for (LivingEntity t : quanh(p, tam, r + 0.5)) {
                        if (!daTrung.add(t.getUniqueId()) || !danh(p, t, DAM_SAT_THUONG)) continue;
                        day(t, huong.clone().multiply(3).setY(0.9));
                    }
                    if (DAM_PHA_KHOI) daPha = phaKhoi(p, tam, r, daPha);
                }
                if (d > DAM_TAM_XA || !p.isOnline() || !p.getWorld().equals(goc.getWorld()) || !co(p)) cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Phá khối trong lát cắt. Hỏi BlockBreakEvent để vùng được bảo vệ không bị phá. */
    private int phaKhoi(Player p, Location tam, double r, int daPha) {
        int k = (int) Math.ceil(r);
        double sanNha = p.getLocation().getY();
        for (int x = -k; x <= k; x++)
            for (int y = -k; y <= k; y++)
                for (int z = -k; z <= k; z++) {
                    if (daPha >= DAM_KHOI_TOI_DA) return daPha;
                    if (x * x + y * y + z * z > r * r) continue;
                    Block b = tam.clone().add(x, y, z).getBlock();
                    float cung = b.getType().getHardness();
                    // giữ lại nền dưới chân, khối không phá được, obsidian và rương/lò
                    if (b.getY() < Math.floor(sanNha) || b.isEmpty() || b.isLiquid() || cung < 0 || cung >= 30
                            || b.getState() instanceof TileState) continue;
                    BlockBreakEvent ev = new BlockBreakEvent(b, p);
                    ev.setDropItems(false);
                    Bukkit.getPluginManager().callEvent(ev);
                    if (ev.isCancelled()) continue;
                    if (daPha % 8 == 0)
                        b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 15,
                                0.4, 0.4, 0.4, b.getBlockData());
                    b.setType(Material.AIR);
                    daPha++;
                }
        return daPha;
    }

    // ================= CHIÊU 4: KẺ SĂN MỒI =================

    private void moVom(Player p) {
        Vom v = new Vom();
        v.tam = p.getLocation().clone();
        v.den = System.currentTimeMillis() + VOM_GIAY * 1000L;
        for (LivingEntity t : quanh(p, v.tam, VOM_R - 0.5))
            if (danh(p, t, 1)) v.nhot.add(t.getUniqueId()); // chỉ nhốt mục tiêu được phép đánh
        vom.put(p.getUniqueId(), v);
        p.sendTitle("§4§lKẺ SĂN MỒI", "§7Không ai thoát được", 5, 30, 10);
        p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_ROAR, 2f, 1.2f);
        AdrenalineVfx.songXungLuc(plugin, v.tam, VOM_R);
    }

    private void tickVom(long now) {
        Iterator<Map.Entry<UUID, Vom>> it = vom.entrySet().iterator();
        while (it.hasNext()) {
            var muc = it.next();
            Vom v = muc.getValue();
            Player chu = Bukkit.getPlayer(muc.getKey());
            if (chu == null || chu.isDead() || v.den <= now || !chu.getWorld().equals(v.tam.getWorld())
                    || chu.getLocation().distanceSquared(v.tam) > VOM_R * VOM_R * 2.25) {
                it.remove();
                continue;
            }
            if (nhip % 4 == 0) AdrenalineVfx.vom(v.tam, VOM_R, nhip);
            for (UUID id : v.nhot) {
                if (!(Bukkit.getEntity(id) instanceof LivingEntity t) || t.isDead()
                        || !t.getWorld().equals(v.tam.getWorld())) continue;
                t.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 30, 0));
                t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 2));
                double xa = t.getLocation().distance(v.tam);
                if (xa > VOM_R + 2) t.teleport(v.tam);
                else if (xa > VOM_R - 1) t.setVelocity(huongRa(v.tam, t).multiply(-0.8).setY(0.2));
            }
            for (Entity en : v.tam.getWorld().getNearbyEntities(v.tam, VOM_R + 1, VOM_R + 1, VOM_R + 1)) {
                if (!(en instanceof LivingEntity t) || en.equals(chu) || v.nhot.contains(en.getUniqueId())
                        || en instanceof ArmorStand || en.hasMetadata("NPC")) continue;
                if (en instanceof Player o && (o.getGameMode() == GameMode.SPECTATOR || !o.getWorld().getPVP()))
                    continue;
                if (t.getLocation().distanceSquared(v.tam) < (VOM_R + 1) * (VOM_R + 1))
                    t.setVelocity(huongRa(v.tam, t).multiply(0.9).setY(0.3));
            }
        }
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
        return v.tam.getWorld().equals(l.getWorld()) && v.tam.distanceSquared(l) <= VOM_R * VOM_R;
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
            if (p.isOnline() && co(p)) for (int i = 2; i <= 4; i++) dua(p, i);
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
