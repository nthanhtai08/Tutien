package com.tutien.tiengioi;

import com.tutien.TuTienPlugin;
import com.tutien.data.PlayerData;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Sinh quái theo đợt cho các thí luyện; mỗi người chỉ có một thí luyện cùng lúc. */
public class ThuLuyenManager {

    public static final class Phien {
        public final UUID player;
        public final ThuLuyen loai;
        public final int tang;
        final Set<UUID> quai = new HashSet<>();
        BukkitTask task;
        int giay = 0;

        Phien(UUID player, ThuLuyen loai, int tang) {
            this.player = player; this.loai = loai; this.tang = tang;
        }
    }

    private static final int THOI_HAN = 180;

    private final TuTienPlugin plugin;
    private final TienGioiManager core;
    private final Map<UUID, Phien> phien = new HashMap<>();
    private final Map<UUID, Phien> theoQuai = new HashMap<>();
    private final Map<UUID, Long> hoi = new HashMap<>();

    public ThuLuyenManager(TuTienPlugin plugin, TienGioiManager core) {
        this.plugin = plugin;
        this.core = core;
    }

    public Phien cuaQuai(UUID mob) { return theoQuai.get(mob); }

    public boolean trongTheGioi(Player p) {
        World w = plugin.getWorldManager().getOrCreateWorld();
        return w != null && p.getWorld().equals(w);
    }

    public void batDau(Player p, ThuLuyen loai) {
        if (!trongTheGioi(p)) { core.msg(p, "§cHãy vào Thế Giới Tu Tiên (bấm NPC) trước."); return; }
        if (p.getWorld().getDifficulty() == Difficulty.PEACEFUL) {
            core.msg(p, "§cThế giới đang ở chế độ Hòa Bình, báo admin đổi độ khó."); return;
        }
        if (phien.containsKey(p.getUniqueId())) { core.msg(p, "§cBạn đang trong một thí luyện."); return; }
        if (hoi.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis()) {
            core.msg(p, "§cHãy nghỉ một lát rồi thử lại."); return;
        }
        PlayerData d = core.data(p);
        int tang = 1;
        if (loai == ThuLuyen.THAP) tang = d.getExtraInt("tg_thap", 0) + 1;
        if (loai == ThuLuyen.CUU_TRONG) {
            if (!d.getExtraBool("tg_phithang", false)) { core.msg(p, "§cCần phi thăng trước."); return; }
            tang = d.getExtraInt("tg_cuutrong", 0) + 1;
            if (tang > 9) { core.msg(p, "§6Bạn đã chinh phục đủ Cửu Trọng Thiên."); return; }
        }

        Phien ph = new Phien(p.getUniqueId(), loai, tang);
        phien.put(p.getUniqueId(), ph);
        int soQuai = Math.min(25, loai.soQuai + (loai == ThuLuyen.THAP ? tang / 3 : 0));
        for (int i = 0; i < soQuai; i++) sinhQuai(p, ph, i);
        ph.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> tick(ph), 20L, 20L);
        core.msg(p, "§6Bắt đầu §e" + loai.ten + (tang > 1 ? " tầng " + tang : "") + "§6: hạ "
                + soQuai + " mục tiêu trong " + THOI_HAN + " giây.");
    }

    private void sinhQuai(Player p, Phien ph, int index) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        double goc = rnd.nextDouble(Math.PI * 2);
        double xa = 6 + rnd.nextDouble(5);
        Location loc = p.getLocation().add(Math.cos(goc) * xa, 0, Math.sin(goc) * xa);
        loc.setY(p.getWorld().getHighestBlockYAt(loc) + 1);
        // Trên cao hơn người chơi quá nhiều (vd. người chơi đang trong hang) thì sinh ngang chân
        if (Math.abs(loc.getY() - p.getLocation().getY()) > 6) loc.setY(p.getLocation().getY());

        Entity e = p.getWorld().spawnEntity(loc, ph.loai.loai[index % ph.loai.loai.length]);
        if (!(e instanceof LivingEntity le)) { e.remove(); return; }
        le.setPersistent(false);
        le.setRemoveWhenFarAway(false);
        le.setCanPickupItems(false);
        AttributeInstance attr = le.getAttribute(com.tutien.compat.Compat.MAX_HEALTH);
        if (attr != null) {
            double hp = Math.min(1024, attr.getBaseValue() * (1 + ph.loai.heSo * 0.5) * (1 + (ph.tang - 1) * 0.15));
            attr.setBaseValue(hp);
            le.setHealth(hp);
        }
        le.setCustomName("§c" + ph.loai.ten);
        if (le instanceof Mob m) m.setTarget(p);
        if (ph.loai == ThuLuyen.BOSS_DOT_BIEN) dotBien(le);
        ph.quai.add(le.getUniqueId());
        theoQuai.put(le.getUniqueId(), ph);
    }

    private void dotBien(LivingEntity boss) {
        PotionEffectType[] ds = {PotionEffectType.SPEED, PotionEffectType.STRENGTH,
                PotionEffectType.RESISTANCE, PotionEffectType.REGENERATION};
        PotionEffectType chon = ds[ThreadLocalRandom.current().nextInt(ds.length)];
        boss.addPotionEffect(new PotionEffect(chon, 20 * THOI_HAN, 1));
        boss.setGlowing(true);
    }

    private void tick(Phien ph) {
        Player p = Bukkit.getPlayer(ph.player);
        if (p == null || p.isDead() || !trongTheGioi(p)) { huy(ph.player, "§cThí luyện thất bại."); return; }
        if (++ph.giay >= THOI_HAN) { huy(ph.player, "§cHết thời gian."); return; }
        if (ph.loai == ThuLuyen.DO_KIEP && ph.giay % 6 == 0) {
            p.getWorld().strikeLightningEffect(p.getLocation());
            p.setHealth(Math.max(1.0, p.getHealth() * 0.9));
        }
        // Quái biến mất vì lý do khác (despawn, lệnh /kill...) không được tính là đã hạ
        for (UUID id : ph.quai) {
            Entity e = Bukkit.getEntity(id);
            if (e == null || !e.isValid()) { huy(ph.player, "§cMục tiêu đã tiêu tán, hãy thử lại."); return; }
        }
    }

    public void quaiChet(UUID mob) {
        Phien ph = theoQuai.remove(mob);
        if (ph == null) return;
        ph.quai.remove(mob);
        if (ph.quai.isEmpty()) hoanThanh(ph);
    }

    private void hoanThanh(Phien ph) {
        dung(ph);
        Player p = Bukkit.getPlayer(ph.player);
        if (p == null) return;
        PlayerData d = core.data(p);
        if (ph.loai == ThuLuyen.THAP) d.setExtraInt("tg_thap", ph.tang);
        if (ph.loai == ThuLuyen.CUU_TRONG) d.setExtraInt("tg_cuutrong", ph.tang);
        d.addExtraLong("tg_tl_thang", 1);
        core.msg(p, "§a§lHoàn thành " + ph.loai.ten + "!");
        core.thuong(p, ph.loai.thuong + (ph.tang - 1) * 2, 0.01 * ph.loai.heSo);
        core.tinhLai(p);
        plugin.getDataManager().save(d);
    }

    public void huy(UUID player, String lyDo) {
        Phien ph = phien.get(player);
        if (ph == null) return;
        for (UUID id : ph.quai) {
            theoQuai.remove(id);
            Entity e = Bukkit.getEntity(id);
            if (e != null) e.remove();
        }
        dung(ph);
        Player p = Bukkit.getPlayer(player);
        if (p != null) core.msg(p, lyDo);
    }

    private void dung(Phien ph) {
        if (ph.task != null) ph.task.cancel();
        phien.remove(ph.player);
        hoi.put(ph.player, System.currentTimeMillis() + 60_000L);
    }

    public void shutdown() {
        for (UUID id : new ArrayList<>(phien.keySet())) huy(id, "§cThí luyện bị hủy do tải lại.");
    }
}
