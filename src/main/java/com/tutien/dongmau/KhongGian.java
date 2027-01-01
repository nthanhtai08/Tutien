package com.tutien.dongmau;

import com.tutien.TuTienPlugin;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;

import java.util.*;

/** Huyết mạch Chi Phối Không Gian. */
final class KhongGian implements Listener {
    static final String ID = "khonggian";
    private static final String[] TEN = {"Nhát Cắt Thế Giới", "Chi Phối Không Gian", "Phòng Thủ Không Gian", "Cắt Không Gian"};
    private static final String[] MO_TA = {
            "Cung chém khổng lồ, xuyên mọi phòng thủ: 20 sát thương, chảy máu V, yếu đuối III.",
            "Bàn tay không gian gom mọi kẻ trong 10 ô, đập liên hoàn rồi ném đi.",
            "12 giây: ai tấn công bạn bị đẩy cực mạnh, va vào vật gì là nổ.",
            "Phóng 20 nhát cắt nhỏ về phía trước."};
    private static final int[] HOI = {10, 25, 35, 14};
    private static final int[] MO_KHOA = {0, 50, 100, 150};
    private static final int GIAP_TOI_DA = 5, MAX_TT = 300;

    private static final class Menu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final class Giap {
        int lop = GIAP_TOI_DA;
        long hoi, vuaChan;
        final List<ItemDisplay> tam = new ArrayList<>();
    }

    private final TuTienPlugin plugin;
    private final LuyenMau luyenMau;
    private final NamespacedKey key, itemKey;
    private final Map<UUID, Giap> giap = new HashMap<>();
    private final Map<UUID, Long> phongThu = new HashMap<>();
    private final Map<String, Long> hoiChieu = new HashMap<>();
    private boolean xuyen, ghiNhan, dangNo;
    private int tick;

    KhongGian(TuTienPlugin plugin, LuyenMau luyenMau) {
        this.plugin = plugin;
        this.luyenMau = luyenMau;
        this.key = new NamespacedKey(plugin, "dongmau");
        this.itemKey = new NamespacedKey(plugin, "dongmau_kg_skill");
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 1L);
    }

    boolean co(Player p) {
        return ID.equals(p.getPersistentDataContainer().get(key, PersistentDataType.STRING));
    }

    private NamespacedKey k(String ten) {
        return new NamespacedKey(plugin, "dm_kg_" + ten);
    }

    private int so(Player p, String ten) {
        return p.getPersistentDataContainer().getOrDefault(k(ten), PersistentDataType.INTEGER, 0);
    }

    private double luyen(Player p, int i) {
        return p.getPersistentDataContainer().getOrDefault(k("train" + i), PersistentDataType.DOUBLE, 0.0);
    }

    private boolean mo(Player p, int i) {
        return so(p, "total") >= MO_KHOA[i];
    }

    private int dang(Player p, int i) {
        return Math.min(3, so(p, "tt" + i) / 100);
    }

    void thucTinh(Player p) {
        p.getPersistentDataContainer().set(key, PersistentDataType.STRING, ID);
        p.sendTitle("§5§lCHI PHỐI KHÔNG GIAN", "§fKhông gian cúi đầu trước bạn...", 10, 70, 20);
        Location l = p.getLocation().add(0, 1, 0);
        Hinh.no(plugin, l, Hinh.VONG_KO, Hinh.nam(0), 0.5f, 10f, 15);
        Hinh.no(plugin, l, Hinh.CHOP_KO, Hinh.doiMat(p.getLocation().getDirection()), 0.5f, 7f, 12);
        p.playSound(l, Sound.BLOCK_END_PORTAL_SPAWN, 0.7f, 1.4f);
        vatPham(p);
    }

    void xoa(Player p) {
        var pdc = p.getPersistentDataContainer();
        if (co(p)) {
            pdc.remove(key);
            p.setWalkSpeed(0.2f);
        }
        for (String s : new String[]{"total", "tt0", "tt1", "tt2", "tt3", "train0", "train1", "train2", "train3"}) pdc.remove(k(s));
        boGiap(p.getUniqueId());
        phongThu.remove(p.getUniqueId());
        for (Inventory tui : new Inventory[]{p.getInventory(), p.getEnderChest()})
            for (int i = 0; i < tui.getSize(); i++)
                if (chiSo(tui.getItem(i)) != null) tui.setItem(i, null);
    }

    // ---------- vật phẩm & menu ----------
    Integer chiSo(ItemStack it) {
        return it == null || !it.hasItemMeta() ? null
                : it.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.INTEGER);
    }

    private ItemStack item(Player p, int i) {
        ItemStack it = new ItemStack(new Material[]{Material.NETHER_STAR, Material.ECHO_SHARD,
                Material.HEART_OF_THE_SEA, Material.QUARTZ}[i]);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName("§5✦ " + TEN[i] + (dang(p, i) > 0 ? " §d+" + dang(p, i) : ""));
        m.setLore(List.of("§7" + MO_TA[i], "§7Thông thạo: §d" + so(p, "tt" + i) + "/" + MAX_TT,
                "§7Luyện thêm: §c+" + Math.round(luyen(p, i) * 10) / 10.0 + " sát thương",
                "§7Hồi chiêu: " + HOI[i] + " giây", "§eChuột phải để thi triển"));
        m.getPersistentDataContainer().set(itemKey, PersistentDataType.INTEGER, i);
        it.setItemMeta(m);
        return it;
    }

    void vatPham(Player p) {
        PlayerInventory inv = p.getInventory();
        chieu:
        for (int i = 0; i < 4; i++) {
            if (!mo(p, i)) continue;
            for (int s = 0; s < inv.getSize(); s++)
                if (Objects.equals(chiSo(inv.getItem(s)), i)) {
                    inv.setItem(s, item(p, i));
                    continue chieu;
                }
            if (!inv.addItem(item(p, i)).isEmpty()) p.sendMessage("§eTúi đầy, dọn chỗ rồi mở /menudongmau.");
        }
    }

    void moMenu(Player p) {
        vatPham(p);
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, 27, "§8Chi Phối Không Gian");
        for (int i = 0; i < 4; i++) {
            ItemStack it = mo(p, i) ? item(p, i) : icon(Material.GRAY_DYE, "§7" + TEN[i], "§7" + MO_TA[i], "§cMở sau " + MO_KHOA[i] + " lượt dùng");
            m.inv.setItem(1 + i * 2, it);
        }
        m.inv.setItem(13, icon(Material.EXPERIENCE_BOTTLE, "§dTiến trình huyết mạch", "§7Tổng lượt dùng: §f" + so(p, "total")));
        m.inv.setItem(15, luyenMau.congCu(false));
        m.inv.setItem(19, icon(Material.NETHER_STAR, "§5Vô Hạn Chia Cắt", "§7Chặn tối đa 5 đòn rồi vỡ, hồi 60 giây", "§eBị động"));
        m.inv.setItem(21, icon(Material.FEATHER, "§5Đệm Không Gian", "§7Giảm 80% sát thương rơi", "§eBị động"));
        m.inv.setItem(23, icon(Material.SHIELD, "§5Lệch Lưỡi", "§7Giảm 40% sát thương từ đòn cắt", "§eBị động"));
        m.inv.setItem(25, icon(Material.LEATHER_BOOTS, "§5Súc Địa", "§7Tăng 30% tốc chạy", "§eBị động"));
        p.openInventory(m.inv);
    }

    private ItemStack icon(Material mat, String ten, String... lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(ten);
        m.setLore(List.of(lore));
        it.setItemMeta(m);
        return it;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || !co(p)) return;
        if (e.getRawSlot() == 15) luyenMau.nhan(p, false);
        else if (e.getRawSlot() >= 1 && e.getRawSlot() <= 7 && e.getRawSlot() % 2 == 1) vatPham(p);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onVut(PlayerDropItemEvent e) {
        if (chiSo(e.getItemDrop().getItemStack()) != null) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChet(PlayerDeathEvent e) {
        e.getDrops().removeIf(i -> chiSo(i) != null);
        boGiap(e.getEntity().getUniqueId());
        phongThu.remove(e.getEntity().getUniqueId());
    }

    @EventHandler
    public void onHoiSinh(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline() && co(p)) vatPham(p);
        });
    }

    String luyenTick(Player p, ItemStack cam, double moiLan) {
        Integer i = chiSo(cam);
        if (i == null || !mo(p, i)) return "§7Cầm chiêu cần luyện trên tay chính.";
        double tong = luyen(p, i) + moiLan;
        p.getPersistentDataContainer().set(k("train" + i), PersistentDataType.DOUBLE, tong);
        return "§d✦ Luyện máu: +" + Math.round(tong * 10) / 10.0 + " sát thương";
    }

    @EventHandler
    public void onDung(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND
                || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        Integer i = chiSo(e.getItem());
        if (i == null || LuyenMau.laKhoi(e.getClickedBlock())) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!co(p) || !mo(p, i) || luyenMau.dangLuyen(p)) return;
        long now = System.currentTimeMillis(), den = hoiChieu.getOrDefault(p.getUniqueId() + ":" + i, 0L);
        if (den > now) {
            p.sendActionBar("§cHồi chiêu: " + ((den - now) / 1000 + 1) + "s");
            return;
        }
        hoiChieu.put(p.getUniqueId() + ":" + i, now + HOI[i] * 1000L);
        int form = dang(p, i);
        double heSo = 1 + so(p, "tt" + i) / (double) MAX_TT, them = luyen(p, i);
        switch (i) {
            case 0 -> catTheGioi(p, 20 * heSo + them, form);
            case 1 -> banTay(p, 7 * heSo + them, form);
            case 2 -> batPhongThu(p);
            default -> catNho(p, 4 * heSo + them, form);
        }
        var pdc = p.getPersistentDataContainer();
        int tong = so(p, "total") + 1;
        pdc.set(k("total"), PersistentDataType.INTEGER, tong);
        pdc.set(k("tt" + i), PersistentDataType.INTEGER, Math.min(MAX_TT, so(p, "tt" + i) + 1));
        vatPham(p);
        p.sendActionBar("§d✦ " + TEN[i]);
    }

    // ---------- sát thương ----------
    /** Gây sát thương, trả về false nếu bị plugin bảo vệ vùng huỷ. */
    private boolean danh(Player p, LivingEntity t, double st) {
        t.setNoDamageTicks(0);
        ghiNhan = false;
        t.damage(st, p);
        return ghiNhan;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onGhiNhan(EntityDamageByEntityEvent e) {
        ghiNhan = !e.isCancelled();
    }

    // ---------- Chiêu 1 ----------
    private void catTheGioi(Player p, double st, int form) {
        Vector h = p.getEyeLocation().getDirection().normalize();
        Vector ngang = Hinh.vuongGoc(h).rotateAroundAxis(h, 0.35); // lát chém hơi nghiêng
        float rong = 7f + form * 3;
        Location vt = p.getEyeLocation().add(h.clone().multiply(2));
        Quaternionf q = Hinh.quay(h, ngang);
        ItemDisplay luoi = Hinh.tao(vt, Hinh.CAT_THE_GIOI, q, 1f);
        Hinh.tran(plugin, p.getLocation(), Hinh.PHU_VAN, 3.2f + form * 0.5f, 16);
        Hinh.no(plugin, vt, Hinh.NGUYET_THUC, Hinh.doiMat(h), 0.3f, 2.8f + form * 0.4f, 8);
        Hinh.va(plugin, vt, Hinh.CHOP_KO, Hinh.VONG_KO, 0, 2f);
        p.getWorld().playSound(vt, Sound.ITEM_TRIDENT_RIPTIDE_3, 2f, 0.5f);
        p.getWorld().playSound(vt, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.5f, 1.4f);
        Set<UUID> trung = new HashSet<>();
        Hinh.chay(plugin, 28, t -> {
            if (!p.isOnline() || !vt.getWorld().equals(p.getWorld())) return false;
            if (t == 1) Hinh.doi(luoi, q, rong, rong, rong, 3);
            vt.add(h.clone().multiply(2));
            Hinh.toi(luoi, vt, 1);
            if (t % 2 == 0) { // dư ảnh và vết rách không gian
                ItemDisplay du = Hinh.tao(vt.clone().subtract(h.clone().multiply(1.5)), Hinh.CAT_THE_GIOI, q, rong * 0.85f);
                Hinh.bo(plugin, du, 4);
                Hinh.no(plugin, vt.clone().add(ngang.clone().multiply(Vfx.ngau(rong / 2.0))), Hinh.CHOP_KO,
                        Hinh.doiMat(h), 0.3f, 1.6f, 5);
                var dat = vt.getWorld().rayTraceBlocks(vt, new Vector(0, -1, 0), 4, FluidCollisionMode.NEVER, true);
                if (dat != null) {
                    Location s = dat.getHitPosition().toLocation(vt.getWorld()).add(0, 0.04, 0);
                    Hinh.bo(plugin, Hinh.tao(s, Hinh.NUT_KO, new Quaternionf().rotationY((float) Vfx.ngau(3)), 3f), 30);
                }
            }
            for (double lech = -rong / 2.0; lech <= rong / 2.0; lech += 1.0) {
                Location diem = vt.clone().add(ngang.clone().multiply(lech));
                for (LivingEntity e : Hinh.quanh(p, diem, 1.4)) {
                    if (!trung.add(e.getUniqueId())) continue;
                    xuyenPha(p, e, st);
                }
            }
            return true;
        }, luoi::remove);
    }

    /** Bỏ qua giáp, khiên và mọi lớp phòng thủ: trừ thẳng máu. */
    private void xuyenPha(Player p, LivingEntity t, double st) {
        xuyen = true;
        try {
            if (!danh(p, t, 0.01)) return; // vùng cấm PvP
        } finally {
            xuyen = false;
        }
        double con = t.getHealth() - st;
        if (con > 0) t.setHealth(con);
        else {
            t.setHealth(Math.min(t.getHealth(), 0.001));
            xuyen = true;
            try { danh(p, t, 1000); } finally { xuyen = false; }
        }
        t.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 160, 2));
        Hinh.va(plugin, t.getLocation().add(0, 1, 0), Hinh.CHOP_KO, Hinh.VONG_KO, 0, 2.5f);
        Hinh.chay(plugin, 100, k -> { // chảy máu V: 5 giây
            if (t.isDead()) return false;
            if (k % 20 == 19) {
                t.setHealth(Math.max(0, t.getHealth() - 2.5));
                Hinh.no(plugin, t.getLocation().add(0, 1, 0), Hinh.CAT_NHO,
                        Hinh.quay(new Vector(Vfx.ngau(1), 1, Vfx.ngau(1)), new Vector(1, Vfx.ngau(1), 0)), 0.4f, 1.6f, 5);
                t.playHurtAnimation(0);
            }
            return true;
        }, () -> {});
    }

    // ---------- Chiêu 2 ----------
    private void banTay(Player p, double st, int form) {
        List<LivingEntity> ds = Hinh.quanh(p, p.getLocation(), 10);
        if (ds.isEmpty()) {
            p.sendMessage("§cKhông có mục tiêu trong 10 ô.");
            hoiChieu.remove(p.getUniqueId() + ":1");
            return;
        }
        Vector h = p.getLocation().getDirection().setY(0);
        if (h.lengthSquared() < 0.01) h = new Vector(0, 0, 1);
        h.normalize();
        Location gom = p.getLocation().add(h.clone().multiply(5));
        var dat = gom.getWorld().rayTraceBlocks(gom.clone().add(0, 3, 0), new Vector(0, -1, 0), 12, FluidCollisionMode.NEVER, true);
        if (dat != null) gom = dat.getHitPosition().toLocation(gom.getWorld());
        Location nen = gom;
        Vector nhin = h.clone();
        Quaternionf thang = Hinh.quay(Hinh.LEN, Hinh.vuongGoc(nhin));
        // cổ tay ở trên, các ngón chúc xuống
        Quaternionf chuc = Hinh.quay(new Vector(0, -1, 0), Hinh.vuongGoc(nhin));
        float co = 4f + form * 0.6f;
        ItemDisplay tay = Hinh.tao(nen.clone().add(0, 10, 0), Hinh.TAY_MO, chuc, 0.5f);
        Hinh.no(plugin, nen.clone().add(0, 10, 0), Hinh.VONG_KO, Hinh.nam(0), 1f, 9f, 10);
        p.getWorld().playSound(nen, Sound.ENTITY_EVOKER_PREPARE_ATTACK, 2f, 0.5f);
        Hinh.chay(plugin, 90, t -> {
            if (!p.isOnline() || !nen.getWorld().equals(p.getWorld())) return false;
            ds.removeIf(e -> e.isDead() || !e.getWorld().equals(nen.getWorld()));
            double cao = 10;
            if (t == 1) Hinh.doi(tay, chuc, co, co, co, 8);
            if (t >= 10 && t < 22) { // sà xuống, hút mục tiêu vào tâm
                cao = 10 - (t - 10) * 0.65;
                for (LivingEntity e : ds)
                    e.setVelocity(nen.clone().add(0, 1, 0).toVector().subtract(e.getLocation().toVector()).multiply(0.3));
                if (t % 3 == 0) Hinh.no(plugin, nen.clone().add(0, 0.2, 0), Hinh.VONG_KO, Hinh.nam(t), 10f, 1f, 7);
            } else if (t >= 22) {
                // ba lần: 12 tick vung lên, 4 tick đập xuống
                int k = (t - 24) % 20;
                if (t == 22) {
                    tay.setItemStack(Hinh.vat(Hinh.TAY_NAM));
                    p.getWorld().playSound(nen, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 2f, 0.5f);
                }
                if (t < 24) cao = 2.2;
                else if (k < 12) cao = 2.2 + 5.5 * Math.sin(k / 12.0 * Math.PI / 2);
                else if (k < 16) cao = 7.7 - (k - 11) * 1.55;
                else cao = 1.5;
                if (t >= 24 && k == 1) Hinh.doi(tay, Hinh.quay(new Vector(0, -1, 0).add(nhin.clone().multiply(-0.6)), Hinh.vuongGoc(nhin)), co, co, co, 10);
                if (t >= 24 && k == 12) Hinh.doi(tay, chuc, co, co, co, 3);
                for (LivingEntity e : ds) {
                    Location giu = nen.clone().add(Vfx.ngau(0.5), Math.max(0, cao - 2.2), Vfx.ngau(0.5));
                    giu.setDirection(e.getLocation().getDirection());
                    e.teleport(giu);
                    e.setFallDistance(0);
                }
                if (t >= 24 && k == 15) {
                    Hinh.va(plugin, nen.clone().add(0, 0.4, 0), Hinh.CHOP_KO, Hinh.VONG_KO, Hinh.NUT_KO, 4.5f);
                    nen.getWorld().playSound(nen, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.6f);
                    nen.getWorld().playSound(nen, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 2f, 0.6f);
                    for (LivingEntity e : ds) danh(p, e, st);
                }
            }
            Hinh.toi(tay, nen.clone().add(0, cao, 0), 1);
            if (t == 83) { // vung tay ném
                double a = Math.random() * Math.PI * 2;
                Vector nem = new Vector(Math.cos(a), 0, Math.sin(a));
                tay.setItemStack(Hinh.vat(Hinh.TAY_MO));
                Hinh.doi(tay, Hinh.quay(nem.clone().add(new Vector(0, 0.4, 0)), Hinh.vuongGoc(nem)), co, co, co, 4);
                for (LivingEntity e : ds) e.setVelocity(nem.clone().multiply(2.6).setY(1.1));
                Hinh.no(plugin, nen.clone().add(0, 2, 0), Hinh.VONG_KO, Hinh.doiMat(nem), 1f, 9f, 8);
                nen.getWorld().playSound(nen, Sound.ENTITY_BREEZE_WIND_BURST, 2f, 0.6f);
            }
            return true;
        }, () -> {
            Hinh.doi(tay, thang, 0.01f, 0.01f, 0.01f, 6);
            Hinh.bo(plugin, tay, 7);
        });
    }

    // ---------- Chiêu 3 ----------
    private void batPhongThu(Player p) {
        long han = System.currentTimeMillis() + 12000;
        phongThu.put(p.getUniqueId(), han);
        List<ItemDisplay> ds = new ArrayList<>();
        for (int i = 0; i < 14; i++) ds.add(Hinh.tao(p.getLocation(), Hinh.TAM_CHAN, Hinh.nam(0), 0.1f));
        Hinh.no(plugin, p.getLocation().add(0, 1, 0), Hinh.VONG_KO, Hinh.nam(0), 0.5f, 7f, 10);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 2f, 1.4f);
        Hinh.chay(plugin, 240, t -> {
            if (!p.isOnline() || p.isDead() || !Objects.equals(phongThu.get(p.getUniqueId()), han)
                    || !ds.get(0).getWorld().equals(p.getWorld())) return false;
            Location giua = p.getLocation().add(0, 1, 0);
            for (int i = 0; i < ds.size(); i++) { // mái vòm lục giác xoay, dệt dần từng tấm
                double y = 1 - 2 * (i + 0.5) / ds.size(), r = Math.sqrt(1 - y * y), a = i * 2.39996 + t * 0.07;
                Vector v = new Vector(Math.cos(a) * r, y, Math.sin(a) * r);
                Hinh.toi(ds.get(i), giua.clone().add(v.clone().multiply(2.2)), 2);
                float co = t > i * 1.5 ? 1.25f : 0.1f;
                Hinh.doi(ds.get(i), Hinh.doiMat(v), co, co, co, 3);
            }
            if (t % 20 == 0) Hinh.no(plugin, p.getLocation().add(0, 0.1, 0), Hinh.VONG_KO, Hinh.nam(t), 1f, 5f, 10);
            return true;
        }, () -> ds.forEach(Entity::remove));
    }

    /** Đẩy kẻ tấn công; đang bay mà va vào khối hay sinh vật thì nổ. */
    private void bat(Player p, LivingEntity ke) {
        Vector h = ke.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
        if (h.lengthSquared() < 0.01) h = p.getLocation().getDirection().setY(0);
        h.normalize();
        Vector huong = h;
        Location cham = ke.getLocation().add(0, 1, 0);
        Hinh.no(plugin, cham.clone().subtract(huong), Hinh.VONG_KO, Hinh.doiMat(huong), 0.5f, 5f, 8);
        Hinh.va(plugin, cham, Hinh.CHOP_KO, Hinh.VONG_KO, 0, 2f);
        cham.getWorld().playSound(cham, Sound.ENTITY_BREEZE_WIND_BURST, 2f, 0.5f);
        Bukkit.getScheduler().runTask(plugin, () -> ke.setVelocity(huong.clone().multiply(3.4).setY(0.5)));
        Hinh.chay(plugin, 25, t -> {
            if (ke.isDead() || !p.isOnline() || !ke.getWorld().equals(p.getWorld())) return false;
            Location l = ke.getLocation().add(0, 1, 0);
            if (t % 2 == 0) Hinh.no(plugin, l, Hinh.VONG_KO, Hinh.doiMat(huong), 2f, 0.3f, 6);
            if (t < 2) return true;
            boolean tuong = !l.clone().add(huong.clone().multiply(0.9)).getBlock().isPassable();
            boolean nguoi = ke.getNearbyEntities(0.8, 0.8, 0.8).stream().anyMatch(e -> e instanceof LivingEntity && e != p);
            if (!tuong && !nguoi) return true;
            Hinh.va(plugin, l, Hinh.CHOP_KO, Hinh.VONG_KO, Hinh.NUT_KO, 5f);
            l.getWorld().playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.8f);
            dangNo = true;
            try {
                for (LivingEntity e : Hinh.quanh(p, l, 3.5)) danh(p, e, 10);
            } finally {
                dangNo = false;
            }
            return false;
        }, () -> {});
    }

    // ---------- Chiêu 4 ----------
    private void catNho(Player p, double st, int form) {
        Hinh.chay(plugin, 20, n -> {
            if (!p.isOnline() || p.isDead()) return false;
            Vector goc = p.getEyeLocation().getDirection();
            Location vt = p.getEyeLocation().add(goc.clone().multiply(1.2)).add(Vfx.ngau(1.8), Vfx.ngau(1), Vfx.ngau(1.8));
            Vector h = goc.clone().multiply(8).add(new Vector(Vfx.ngau(1), Vfx.ngau(0.6), Vfx.ngau(1))).normalize();
            Quaternionf q = Hinh.quay(h, Hinh.vuongGoc(h).rotateAroundAxis(h, Vfx.ngau(1.5)));
            ItemDisplay d = Hinh.tao(vt, Hinh.CAT_NHO, q, 2.2f + form * 0.4f);
            p.getWorld().playSound(vt, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.5f + (float) Vfx.ngau(0.4));
            Hinh.chay(plugin, 16, t -> {
                if (!p.isOnline() || !vt.getWorld().equals(p.getWorld())) return false;
                var hit = vt.getWorld().rayTrace(vt, h, 1.6, FluidCollisionMode.NEVER, true, 0.6, e -> Hinh.hopLe(p, e));
                if (hit != null) {
                    Location l = hit.getHitPosition().toLocation(vt.getWorld());
                    Hinh.va(plugin, l, Hinh.CHOP_KO, Hinh.VONG_KO, 0, 1.2f);
                    if (hit.getHitEntity() instanceof LivingEntity e) danh(p, e, st);
                    return false;
                }
                vt.add(h.clone().multiply(1.6));
                Hinh.toi(d, vt, 1);
                return true;
            }, d::remove);
            return true;
        }, () -> {});
    }

    // ---------- bị động ----------
    private void boGiap(UUID id) {
        Giap g = giap.remove(id);
        if (g != null) g.tam.forEach(Entity::remove);
    }

    /** Lớp Vô Hạn chặn một đòn. Trả về false nếu đang vỡ. */
    private boolean chan(Player p, Location tu) {
        Giap g = giap.computeIfAbsent(p.getUniqueId(), x -> new Giap());
        long now = System.currentTimeMillis();
        if (g.lop <= 0) return false;
        Location giua = p.getLocation().add(0, 1, 0);
        Vector h = tu.toVector().subtract(giua.toVector());
        if (h.lengthSquared() < 0.01) h = p.getLocation().getDirection();
        h.normalize();
        Location mat = giua.clone().add(h.clone().multiply(1.3));
        Hinh.no(plugin, mat, Hinh.TAM_CHAN, Hinh.doiMat(h), 0.8f, 2.4f, 6);
        Hinh.no(plugin, mat, Hinh.VONG_KO, Hinh.doiMat(h), 0.2f, 2f, 7);
        if (now - g.vuaChan < 500) return true; // một đợt đánh liên tiếp chỉ tính một lần
        g.vuaChan = now;
        p.getWorld().playSound(mat, Sound.BLOCK_AMETHYST_BLOCK_HIT, 2f, 0.6f);
        if (--g.lop == 0) {
            g.hoi = now + 60000;
            for (int i = 0; i < 10; i++) {
                Vector v = new Vector(Vfx.ngau(1), Vfx.ngau(1), Vfx.ngau(1) + 0.01).normalize();
                Hinh.no(plugin, giua.clone().add(v.clone().multiply(1.5)), Hinh.TAM_CHAN, Hinh.doiMat(v), 1.2f, 0.05f, 12);
            }
            p.getWorld().playSound(giua, Sound.BLOCK_GLASS_BREAK, 2f, 0.5f);
            p.sendMessage("§5✦ Lớp Vô Hạn đã vỡ! Hồi sau 60 giây.");
        } else p.sendActionBar("§5✦ Vô Hạn: còn " + g.lop + "/" + GIAP_TOI_DA);
        return true;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBiDanh(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player p) || !co(p) || xuyen) return;
        LivingEntity ke = null;
        if (e.getDamager() instanceof LivingEntity l) ke = l;
        else if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof LivingEntity l) ke = l;
        if (ke == p) return;
        if (phongThu.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis()) {
            e.setCancelled(true);
            if (ke != null && !dangNo) bat(p, ke);
        } else if (chan(p, e.getDamager().getLocation())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSatThuong(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !co(p) || xuyen) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.2);
        boolean cat = e.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK;
        if (!cat && e instanceof EntityDamageByEntityEvent by && by.getDamager() instanceof LivingEntity l
                && l.getEquipment() != null) {
            String vk = l.getEquipment().getItemInMainHand().getType().name();
            cat = vk.endsWith("_SWORD") || vk.endsWith("_AXE");
        }
        if (cat) e.setDamage(e.getDamage() * 0.6);
    }

    private void tick() {
        tick++;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!co(p)) continue;
            if (p.getWalkSpeed() == 0.2f) p.setWalkSpeed(0.26f);
            if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR) {
                boGiap(p.getUniqueId());
                continue;
            }
            Giap g = giap.computeIfAbsent(p.getUniqueId(), x -> new Giap());
            if (g.lop == 0 && System.currentTimeMillis() >= g.hoi) {
                g.lop = GIAP_TOI_DA;
                Hinh.no(plugin, p.getLocation().add(0, 1, 0), Hinh.VONG_KO, Hinh.nam(0), 5f, 0.5f, 10);
                p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.8f);
                p.sendActionBar("§d✦ Vô Hạn đã kích hoạt lại");
            }
            // mỗi mảnh quanh hông là một lượt chặn còn lại
            g.tam.removeIf(d -> {
                if (d.isValid() && d.getWorld().equals(p.getWorld())) return false;
                d.remove();
                return true;
            });
            while (g.tam.size() > g.lop) g.tam.remove(g.tam.size() - 1).remove();
            while (g.tam.size() < g.lop) g.tam.add(Hinh.tao(p.getLocation().add(0, 0.6, 0), Hinh.TAM_CHAN, Hinh.nam(0), 0.25f));
            if (tick % 2 == 0)
                for (int i = 0; i < g.tam.size(); i++) {
                    double a = tick * 0.08 + i * Math.PI * 2 / GIAP_TOI_DA;
                    Vector v = new Vector(Math.cos(a), 0, Math.sin(a));
                    Hinh.toi(g.tam.get(i), p.getLocation().add(v.clone().multiply(1.1)).add(0, 0.6, 0), 2);
                    Hinh.doi(g.tam.get(i), Hinh.doiMat(v), 0.3f, 0.3f, 0.3f, 2);
                }
            if (g.lop == 0) continue;
            for (Entity en : p.getNearbyEntities(2.2, 2.2, 2.2)) { // đạn dừng lại trước khi chạm
                if (en instanceof Projectile pr && !p.equals(pr.getShooter()) && pr.getVelocity().lengthSquared() > 0.2
                        && chan(p, pr.getLocation())) pr.remove();
            }
        }
    }

    @EventHandler
    public void onThoat(PlayerQuitEvent e) {
        boGiap(e.getPlayer().getUniqueId());
        phongThu.remove(e.getPlayer().getUniqueId());
        if (co(e.getPlayer())) e.getPlayer().setWalkSpeed(0.2f);
    }

    @EventHandler
    public void onTat(PluginDisableEvent e) {
        if (e.getPlugin() == plugin) new ArrayList<>(giap.keySet()).forEach(this::boGiap);
    }
}
