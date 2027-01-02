package com.tutien.an;

import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.Vector;

import java.util.*;

public final class KhongGianSeal implements Seal {
    private record Anchor(Location loc, long until) {}

    private final SealManager m;
    private final Map<UUID, Anchor> anchors = new HashMap<>();
    /** Chỉ có mặt khi Vực Phân Phối đang mở. */
    private final Map<UUID, Double> stored = new HashMap<>();

    KhongGianSeal(SealManager m) { this.m = m; }

    private Color color(Player p) { return m.bridge().tier(p).color(); }

    private static boolean safe(Location l) {
        return l.getBlock().isPassable() && l.clone().add(0, 1, 0).getBlock().isPassable()
                && l.getWorld().getWorldBorder().isInside(l);
    }

    private boolean blink(Player p, Location to) {
        m.vfx().particle(p.getLocation().add(0, 1, 0), Particle.PORTAL, null, 30, 0.4);
        if (!p.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN)) return false; // plugin vùng có thể chặn
        m.vfx().particle(to.clone().add(0, 1, 0), Particle.PORTAL, null, 30, 0.4);
        p.getWorld().playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
        return true;
    }

    /** Lần 1 đặt neo, lần 2 (trong 10s) về neo. Chỉ tốn phí khi đặt. */
    @Override public void skill1(Player p) {
        Anchor a = anchors.get(p.getUniqueId());
        if (a != null && a.until() > System.currentTimeMillis() && a.loc().getWorld().equals(p.getWorld())
                && a.loc().distanceSquared(p.getLocation()) <= 32 * 32) {
            anchors.remove(p.getUniqueId());
            if (safe(a.loc())) blink(p, a.loc());
            else p.sendActionBar("§cNeo bị chặn.");
            return;
        }
        if (!m.pay(p, "skill1")) return;
        m.cue(p, "skill1");
        Location loc = p.getLocation();
        anchors.put(p.getUniqueId(), new Anchor(loc, System.currentTimeMillis() + 10_000));
        m.vfx().pillars(p, loc, Material.CRYING_OBSIDIAN, 0, 1, 200);
        m.vfx().array(loc, color(p), 1.2);
    }

    /** Thiểm Trảm: hiện ra sau lưng mục tiêu trước mặt rồi chém. */
    @Override public void combo2(Player p) {
        LivingEntity t = m.cone(p, 9, 40).stream()
                .min(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(p.getLocation()))).orElse(null);
        if (t == null) { p.sendActionBar("§cKhông có mục tiêu trước mặt."); return; }
        if (!m.pay(p, "combo2")) return;
        m.cue(p, "combo2");
        // Đánh trước: nếu vùng cấm PvP huỷ đòn thì không dịch chuyển.
        if (!m.hit(p, t, m.power(p, "combo2"), false)) return;
        Vector facing = t.getLocation().getDirection().setY(0);
        if (facing.lengthSquared() < 1e-4) facing = new Vector(0, 0, 1);
        Location behind = t.getLocation().subtract(facing.normalize().multiply(1.3));
        behind.setPitch(0);
        if (safe(behind)) blink(p, behind);
        m.vfx().slash(p, Material.PURPLE_STAINED_GLASS, 3.5f, -0.5f);
    }

    /** Vực Phân Phối: giảm và tích sát thương nhận vào; xả thì hút địch lại rồi trả ra. */
    @Override public void skill3(Player p) { m.toggleCharge(p, "skill3"); }

    @Override public void chargeTick(Player p, int ticks) {
        stored.putIfAbsent(p.getUniqueId(), 0.0);
        if (ticks % 10 != 0) return;
        m.vfx().ring(p.getLocation().add(0, 1, 0), color(p), 2, 20);
        m.vfx().particle(p.getLocation().add(0, 1, 0), Particle.PORTAL, null, 12, 1.5);
    }

    @Override public double onHurt(Player p, double damage) {
        Double s = stored.get(p.getUniqueId());
        if (s == null) return damage;
        double absorbed = damage * m.config().getDouble("khong-gian.absorb-ratio");
        stored.put(p.getUniqueId(), Math.min(m.maxHealth(p) * 2, s + absorbed));
        return damage - absorbed;
    }

    /** Đang ngồi: dồn hết vào một địch gần nhất. Đứng: chia đều. */
    @Override public void release(Player p, double ratio) {
        double bank = Objects.requireNonNullElse(stored.remove(p.getUniqueId()), 0.0);
        m.cue(p, "release");
        double radius = 4 + 3 * ratio;
        List<LivingEntity> list = m.targets(p, radius);
        list.sort(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(p.getLocation())));
        if (p.isSneaking() && list.size() > 1) list = list.subList(0, 1);
        double share = bank * m.config().getDouble("khong-gian.return-ratio") / Math.max(1, list.size());
        for (LivingEntity e : list) {
            if (!m.hit(p, e, m.power(p, "skill3") * (0.5 + ratio * 0.5) + share, false)) continue;
            pull(p, e);
        }
        m.vfx().burst(p, p.getLocation().add(0, 1, 0), Material.BLACK_CONCRETE, 12);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 0.5f, 1.6f);
    }

    private void pull(Player p, LivingEntity e) {
        Vector v = p.getLocation().toVector().subtract(e.getLocation().toVector()).setY(0);
        if (v.lengthSquared() > 4) e.setVelocity(v.normalize().multiply(0.9).setY(0.25));
    }

    /** Liệt Không Trảm: xé ra vết nứt, hút địch rồi chém hai nhát. */
    @Override public void finisher(Player p) {
        m.vfx().array(p.getLocation(), color(p), 8);
        m.vfx().pillars(p, p.getLocation(), Material.BLACK_CONCRETE, 8, 6, 40);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_CHARGE, 1f, 1.4f);
        m.later(p, 10, () -> {
            for (LivingEntity e : m.targets(p, 8)) if (m.hit(p, e, 1, false)) pull(p, e);
        });
        for (int i = 0; i < 2; i++) {
            float roll = i == 0 ? 0.8f : -0.8f;
            m.later(p, 28 + i * 10, () -> {
                m.cue(p, "finisher-hit");
                m.vfx().slash(p, Material.BLACK_CONCRETE, 8f, roll);
                for (LivingEntity e : m.targets(p, 7)) m.hit(p, e, m.power(p, "finisher") / 2, true);
            });
        }
    }

    /** Huỷ Vực (Đòn kết, phá cảnh, tắt Ấn). */
    void closeDomain(UUID id) { stored.remove(id); }

    @Override public void cleanup(UUID id) { anchors.remove(id); stored.remove(id); }
}
