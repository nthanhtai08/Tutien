package com.tutien.an;

import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public final class PhanNoSeal implements Seal {
    private final SealManager m;
    PhanNoSeal(SealManager m) { this.m = m; }

    private Color color(Player p) { return m.bridge().tier(p).color(); }

    /** Huyết Trảm: quét hình quạt trước mặt. */
    @Override public void skill1(Player p) {
        if (!m.pay(p, "skill1")) return;
        m.cue(p, "skill1");
        for (LivingEntity e : m.cone(p, 4.5, 60)) m.hit(p, e, m.power(p, "skill1"), false);
        m.vfx().slash(p, Material.RED_STAINED_GLASS, 4.5f, 0);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.7f);
    }

    /** Liên Nộ Kích: lướt tới, 3 nhát (cách 10 tick để không bị miễn thương nuốt). */
    @Override public void combo2(Player p) {
        if (!m.pay(p, "combo2")) return;
        m.cue(p, "combo2");
        p.setVelocity(p.getLocation().getDirection().setY(0).normalize().multiply(1.1).setY(0.2));
        for (int i = 0; i < 3; i++) {
            float roll = (i - 1) * 0.7f;
            m.later(p, 4 + i * 10, () -> {
                for (LivingEntity e : m.targets(p, 3.5)) m.hit(p, e, m.power(p, "combo2"), false);
                m.vfx().slash(p, Material.RED_STAINED_GLASS, 3.5f, roll);
            });
        }
    }

    /** Nộ Hống: bấm để gồng, bấm lại (hoặc đầy/di chuyển) để xả. */
    @Override public void skill3(Player p) { m.toggleCharge(p, "skill3"); }
    @Override public boolean holdStill() { return true; }

    @Override public void chargeTick(Player p, int ticks) {
        if (ticks % 10 == 0) m.vfx().ring(p.getLocation().add(0, 0.1, 0), color(p), 1.5, 16);
    }

    @Override public void release(Player p, double ratio) {
        double radius = 3 + 3 * ratio;
        m.cue(p, "release");
        m.vfx().array(p.getLocation(), color(p), radius);
        for (LivingEntity e : m.targets(p, radius)) {
            if (!m.hit(p, e, m.power(p, "skill3") * (0.5 + ratio), false)) continue;
            Vector push = e.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if (push.lengthSquared() > 0.01) e.setVelocity(push.normalize().multiply(0.8).setY(0.35));
        }
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1f, 0.8f);
    }

    /** Diệt Thiên Trảm: máu càng mất nhiều, cảnh giới càng cao thì càng mạnh. */
    @Override public void finisher(Player p) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_CHARGE, 1f, 1f);
        m.vfx().array(p.getLocation(), color(p), 6);
        m.later(p, 16, () -> m.vfx().swordRain(p, Material.NETHERITE_SWORD, color(p), 6));
        m.later(p, 30, () -> {
            m.cue(p, "finisher-hit");
            double missing = 1 - p.getHealth() / m.maxHealth(p);
            double dmg = m.power(p, "finisher") * (1 + missing * m.config().getDouble("skills.finisher.missing-hp-bonus"));
            m.vfx().slash(p, Material.REDSTONE_BLOCK, 7f, 1.5708f);
            for (LivingEntity e : m.targets(p, 6)) m.hit(p, e, dmg, true);
            m.vfx().particle(p.getLocation().add(0, 1, 0), Particle.SOUL_FIRE_FLAME, null, 80, 3);
            m.vfx().particle(p.getLocation().add(0, 1, 0), Particle.EXPLOSION, null, 6, 3);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.6f);
        });
    }

    @Override public double passiveRatio(Player p) { return m.rage(p); }
}
