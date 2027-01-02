package com.tutien.tiengioi;

import com.tutien.TuTienPlugin;
import com.tutien.data.CultivationStage;
import com.tutien.data.PlayerData;
import com.tutien.destiny.ThienMenhType;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Lõi phân hệ Tiên Giới: điểm Tiên Duyên, nâng cấp, chỉ số cộng thêm, lưu trữ. */
public class TienGioiManager {

    private final TuTienPlugin plugin;
    private final File file;
    final YamlConfiguration store;
    private final Map<UUID, Long> domainCooldown = new HashMap<>();
    private final Map<UUID, Inventory> openStorage = new HashMap<>();

    public TienGioiManager(TuTienPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "tiengioi-data.yml");
        this.store = YamlConfiguration.loadConfiguration(file);
    }

    public void saveStore() {
        try {
            store.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("[TienGioi] Không lưu được dữ liệu: " + e.getMessage());
        }
    }

    public PlayerData data(Player p) { return plugin.getDataManager().get(p); }

    public void msg(Player p, String text) { p.sendMessage(plugin.prefix() + text); }

    public String name(UUID id) {
        String n = Bukkit.getOfflinePlayer(id).getName();
        return n == null ? "?" : n;
    }

    // ── Tiên Duyên (điểm dùng chung) ──

    public int diem(PlayerData d) { return d.getExtraInt("tg_diem", 0); }

    public void congDiem(PlayerData d, int n) {
        d.setExtraInt("tg_diem", Math.max(0, diem(d) + n));
    }

    public boolean truDiem(Player p, int n) {
        PlayerData d = data(p);
        if (diem(d) < n) {
            msg(p, "§cCần §e" + n + " Tiên Duyên§c, bạn có §e" + diem(d) + "§c.");
            return false;
        }
        congDiem(d, -n);
        return true;
    }

    public void thuong(Player p, int diem, double phanTramLinhKhi) {
        PlayerData d = data(p);
        int nhan = diem * (suKienDangMo() ? 2 : 1);
        congDiem(d, nhan);
        long lk = Math.max(1L, (long) (d.getMaxLinhKhi() * phanTramLinhKhi));
        d.addRawLinhKhi(lk);
        msg(p, "§a+" + nhan + " Tiên Duyên §7và §b+" + lk + " Linh Khí§7.");
    }

    // ── Sự kiện thế giới: nhân đôi Tiên Duyên ──

    public boolean suKienDangMo() { return store.getLong("sukien", 0L) > System.currentTimeMillis(); }

    public void moSuKien(int phut) {
        store.set("sukien", System.currentTimeMillis() + phut * 60_000L);
        saveStore();
        Bukkit.broadcastMessage(plugin.prefix() + "§6§l✦ Thế Giới Sự Kiện: §eTiên Duyên x2 trong " + phut + " phút!");
    }

    // ── Chỉ số cộng thêm (PlayerData đọc các khóa tg_atk/def/hp/lk) ──

    public int cap(PlayerData d, NangCap n) { return d.getExtraInt(n.key(), 0); }

    public void tinhLai(Player p) {
        PlayerData d = data(p);
        double atk = 0, def = 0, hp = 0, lk = 0;
        for (NangCap n : NangCap.values()) {
            int c = cap(d, n);
            atk += n.cong * c;
            def += n.thu * c;
            hp += n.mau * c;
            lk += n.tuLuyen * c;
        }
        // Công pháp tự sáng tạo
        atk += d.getExtraInt("tg_sc_atk", 0) * .02;
        def += d.getExtraInt("tg_sc_def", 0) * .02;
        hp += d.getExtraInt("tg_sc_hp", 0) * .02;
        lk += d.getExtraInt("tg_sc_lk", 0) * .02;
        // Luân hồi, phi thăng, thiên phú
        int lh = d.getExtraInt("tg_luanhoi", 0);
        atk += .10 * lh; def += .10 * lh; hp += .10 * lh; lk += .20 * lh;
        if (d.getExtraBool("tg_phithang", false)) { atk += .15; def += .15; hp += .15; lk += .15; }
        switch (d.getExtraStr("tg_thienphu", "")) {
            case "KIEM_TAM" -> atk += .12;
            case "KIM_THAN" -> def += .12;
            case "TRUONG_SINH" -> hp += .15;
            case "DAO_THE" -> lk += .25;
            default -> { }
        }
        ThienMenhType tm = thienMenh(d);
        if (tm != null) {
            atk += tm.pvpBonus;
            if (tm.lkMult > 0) lk += tm.lkMult - 1.0;
        }
        // Quan hệ
        if (store.contains("daolu." + p.getUniqueId())) lk += .10;
        if (store.contains("ketbai." + p.getUniqueId())) atk += .05;
        if (store.contains("giatoc.cua." + p.getUniqueId())) { def += .05; hp += .05; }

        d.setExtraDouble("tg_atk", atk);
        d.setExtraDouble("tg_def", def);
        d.setExtraDouble("tg_hp", hp);
        d.setExtraDouble("tg_lk", lk);
        apDungMau(p, d);
        store.set("bxh." + p.getUniqueId() + ".luc", chienLuc(d));
        store.set("bxh." + p.getUniqueId() + ".thap", d.getExtraInt("tg_thap", 0));
        store.set("bxh." + p.getUniqueId() + ".thang", d.getExtraInt("tg_thang", 0));
    }

    private void apDungMau(Player p, PlayerData d) {
        AttributeInstance attr = p.getAttribute(com.tutien.compat.Compat.MAX_HEALTH);
        if (attr != null && d.hasClass()) attr.setBaseValue(d.calculateMaxHealth());
    }

    public long chienLuc(PlayerData d) {
        return Math.round(d.calculateDamageMultiplier() * 1000 + d.calculateDefenseMultiplier() * 500
                + d.calculateMaxHealth() * 10);
    }

    public void nangCap(Player p, NangCap n) {
        PlayerData d = data(p);
        int c = cap(d, n);
        if (c >= n.maxCap) { msg(p, "§e" + n.ten + " đã đạt cấp tối đa."); return; }
        if (n == NangCap.TRUYEN_THUA && d.getExtraInt("tg_thap", 0) < 10) {
            msg(p, "§cCần vượt Tháp Thí Luyện tầng 10 trước."); return;
        }
        if (!truDiem(p, n.giaCap(c))) return;
        d.setExtraInt(n.key(), c + 1);
        tinhLai(p);
        plugin.getDataManager().save(d);
        msg(p, "§a" + n.ten + " đạt cấp §e" + (c + 1) + "§a.");
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
    }

    // ── Thiên Mệnh ──

    public ThienMenhType thienMenh(PlayerData d) {
        String s = d.getExtraStr("thien_meng", "");
        if (s.isEmpty()) return null;
        try {
            return ThienMenhType.valueOf(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Lần đầu miễn phí, đổi lại tốn 100 Tiên Duyên. */
    public void rutThienMenh(Player p) {
        PlayerData d = data(p);
        if (thienMenh(d) != null && !truDiem(p, 100)) return;
        double total = 0;
        for (ThienMenhType t : ThienMenhType.values()) total += t.weight;
        double r = ThreadLocalRandom.current().nextDouble(total);
        ThienMenhType chon = ThienMenhType.values()[0];
        for (ThienMenhType t : ThienMenhType.values()) {
            r -= t.weight;
            if (r < 0) { chon = t; break; }
        }
        d.setExtraStr("thien_meng", chon.name());
        tinhLai(p);
        msg(p, "§dThiên Mệnh của bạn: " + chon.color + chon.name + " §7- " + chon.desc);
    }

    public void thienPhu(Player p) {
        if (!truDiem(p, 120)) return;
        String[] ds = {"KIEM_TAM", "KIM_THAN", "TRUONG_SINH", "DAO_THE"};
        String chon = ds[ThreadLocalRandom.current().nextInt(ds.length)];
        data(p).setExtraStr("tg_thienphu", chon);
        tinhLai(p);
        msg(p, "§dThiên Phú dị biến thành: §e" + chon.replace('_', ' '));
    }

    /** Công pháp tự sáng tạo: đặt tên rồi dồn tối đa 10 điểm vào atk/def/hp/lk. */
    public void sangTao(Player p, String ten, String huong) {
        PlayerData d = data(p);
        if (!List.of("atk", "def", "hp", "lk").contains(huong)) {
            msg(p, "§cHướng phải là atk, def, hp hoặc lk."); return;
        }
        int tong = 0;
        for (String h : new String[]{"atk", "def", "hp", "lk"}) tong += d.getExtraInt("tg_sc_" + h, 0);
        if (tong >= 10) { msg(p, "§cCông pháp đã viên mãn (10 điểm)."); return; }
        if (!truDiem(p, 30 + tong * 15)) return;
        d.setExtraStr("tg_sc_ten", ten);
        d.setExtraInt("tg_sc_" + huong, d.getExtraInt("tg_sc_" + huong, 0) + 1);
        tinhLai(p);
        msg(p, "§a" + ten + " §7được bồi đắp hướng §e" + huong + " §7(" + (tong + 1) + "/10).");
    }

    public void luanHoi(Player p, boolean xacNhan) {
        PlayerData d = data(p);
        if (d.getStage().ordinal() < CultivationStage.DE_TU.ordinal()) {
            msg(p, "§cCần đạt Đế Tu mới có thể luân hồi."); return;
        }
        if (!xacNhan) {
            msg(p, "§eLuân hồi đưa cảnh giới về Luyện Khí, đổi lấy +10% công/thủ/máu và +20% tu luyện.");
            msg(p, "§eGõ §f/tg luanhoi xacnhan §eđể thực hiện.");
            return;
        }
        d.setStage(CultivationStage.LUYEN_KHI);
        d.setRank(1);
        d.setLinhKhi(0);
        d.setExtraInt("tg_luanhoi", d.getExtraInt("tg_luanhoi", 0) + 1);
        tinhLai(p);
        plugin.getDataManager().save(d);
        Bukkit.broadcastMessage(plugin.prefix() + "§5" + p.getName() + " đã bước vào Luân Hồi!");
    }

    public void phiThang(Player p) {
        PlayerData d = data(p);
        if (d.getExtraBool("tg_phithang", false)) { msg(p, "§eBạn đã phi thăng."); return; }
        if (d.getStage().ordinal() < CultivationStage.HOA_THAN.ordinal()) {
            msg(p, "§cCần đạt Hóa Thần để phi thăng."); return;
        }
        if (!truDiem(p, 500)) return;
        d.setExtraBool("tg_phithang", true);
        tinhLai(p);
        p.getWorld().strikeLightningEffect(p.getLocation());
        Bukkit.broadcastMessage(plugin.prefix() + "§6§l" + p.getName() + " đã phi thăng Tiên Giới!");
    }

    // ── Lĩnh vực ──

    public void linhVuc(Player p) {
        int c = cap(data(p), NangCap.NGO_DAO);
        if (c == 0) { msg(p, "§cHãy nâng Ngộ Đạo Lĩnh Vực trước."); return; }
        long now = System.currentTimeMillis();
        if (domainCooldown.getOrDefault(p.getUniqueId(), 0L) > now) { msg(p, "§cLĩnh vực đang hồi."); return; }
        domainCooldown.put(p.getUniqueId(), now + 60_000L);
        double r = 4 + c * 0.5;
        for (org.bukkit.entity.Entity e : p.getNearbyEntities(r, r, r)) {
            // Chỉ áp chế quái, không ảnh hưởng người chơi để tránh phá PvP
            if (e instanceof org.bukkit.entity.Monster m) {
                m.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 200, 2));
                m.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 200, 1));
            }
        }
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 120, r / 2, 1, r / 2, 0.01);
        msg(p, "§bLĩnh vực triển khai!");
    }

    public void nguyenTo(Player p, String nt) {
        if (!List.of("hoa", "bang", "loi").contains(nt)) { msg(p, "§7/tg nguyento <hoa|bang|loi>"); return; }
        data(p).setExtraStr("tg_nguyento", nt);
        msg(p, "§aĐã chọn pháp tắc: §e" + nt);
    }

    /** Hiệu ứng nguyên tố khi đánh trúng, tỉ lệ 3% mỗi cấp. */
    public void danhNguyenTo(Player p, LivingEntity target) {
        PlayerData d = data(p);
        int c = cap(d, NangCap.PHAP_TAC);
        if (c == 0 || ThreadLocalRandom.current().nextDouble() > c * 0.03) return;
        switch (d.getExtraStr("tg_nguyento", "hoa")) {
            case "bang" -> target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 2));
            case "loi" -> target.getWorld().strikeLightningEffect(target.getLocation());
            default -> target.setFireTicks(80);
        }
    }

    // ── Trữ vật mở rộng ──

    public void moKho(Player p) {
        int c = cap(data(p), NangCap.TRU_VAT);
        if (c == 0) { msg(p, "§cHãy nâng Trữ Vật Tiến Hóa trước."); return; }
        p.closeInventory(); // lưu kho đang mở (nếu có) trước khi đọc lại, tránh nhân đôi đồ
        Inventory inv = Bukkit.createInventory(new Menu.Kho(p.getUniqueId()), c * 9, "§5Kho Tiên Giới");
        for (int i = 0; i < c * 9; i++) {
            inv.setItem(i, store.getItemStack("kho." + p.getUniqueId() + "." + i));
        }
        openStorage.put(p.getUniqueId(), inv);
        p.openInventory(inv);
    }

    public void luuKho(UUID id, Inventory inv) {
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            store.set("kho." + id + "." + i, item);
        }
        saveStore();
        openStorage.remove(id);
    }

    public void shutdown() {
        // Đóng mọi GUI trước khi plugin tắt, nếu không người chơi vẫn lấy đồ được mà không lưu
        for (Player p : Bukkit.getOnlinePlayers()) {
            var holder = p.getOpenInventory().getTopInventory().getHolder();
            if (holder instanceof Menu || holder instanceof Menu.Kho) p.closeInventory();
        }
        new HashMap<>(openStorage).forEach(this::luuKho);
        saveStore();
    }

    /** Gọi mỗi phút: phân thân tu luyện. */
    public void tickMoiPhut() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = data(p);
            int c = cap(d, NangCap.PHAN_THAN);
            if (c > 0) d.addRawLinhKhi(Math.max(1L, (long) (d.getMaxLinhKhi() * 0.0005 * c)));
        }
    }
}
