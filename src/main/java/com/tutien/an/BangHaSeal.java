package com.tutien.an;

import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** Tích Hàn Khí: mỗi cộng dồn làm chậm, đầy thì đóng băng. Đòn mạnh "vỡ băng" tiêu cộng dồn để thêm sát thương. */
public final class BangHaSeal implements Seal {
    private record Chill(int stacks, long until, long immuneUntil) {}

    private final SealManager m;
    /** chủ Ấn -> (mục tiêu -> hàn khí). Riêng từng người để không tiêu cộng dồn của nhau. */
    private final Map<UUID, Map<UUID, Chill>> chills = new HashMap<>();

    BangHaSeal(SealManager m) { this.m = m; }

    private Color color(Player p) { return m.bridge().tier(p).color(); }

    private void chill(Player p, LivingEntity e, int add) {
        long now = System.currentTimeMillis();
        Map<UUID, Chill> map = chills.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
        if (map.size() > 200) map.values().removeIf(c -> c.until() < now && c.immuneUntil() < now);
        Chill old = map.get(e.getUniqueId());
        int stacks = old == null || old.until() < now ? 0 : old.stacks();
        long immune = old == null ? 0 : old.immuneUntil();
        int max = m.config().getInt("bang-ha.max-stacks");
        stacks = Math.min(max, stacks + add);
        e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, Math.min(2, stacks / 2)));
        e.setFreezeTicks(Math.min(e.getMaxFreezeTicks(), stacks * 30));
        if (stacks >= max && now > immune) {
            int ticks = m.config().getInt("bang-ha.freeze-ticks");
            if (e instanceof Player) ticks /= 2; // PvP: đóng băng ngắn hơn
            e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 6));
            e.setFreezeTicks(e.getMaxFreezeTicks() + ticks);
            immune = now + 8000; // chống khoá cứng liên tục
            m.vfx().burst(p, e.getLocation().add(0, 1, 0), Material.PACKED_ICE, 8);
        }
        map.put(e.getUniqueId(), new Chill(stacks, now + 6000, immune));
    }

    /** Lấy và xoá cộng dồn của một mục tiêu. */
    private int shatter(Player p, LivingEntity e) {
        Map<UUID, Chill> map = chills.get(p.getUniqueId());
        Chill c = map == null ? null : map.get(e.getUniqueId());
        if (c == null || c.until() < System.currentTimeMillis()) return 0;
        map.put(e.getUniqueId(), new Chill(0, c.until(), c.immuneUntil()));
        return c.stacks();
    }

    @Override public void onHit(Player p, LivingEntity t) { chill(p, t, 1); }

    @Override public void skill1(Player p) {
        if (!m.pay(p, "skill1")) return;
        m.cue(p, "skill1");
        for (LivingEntity e : m.cone(p, 5, 45))
            if (m.hit(p, e, m.power(p, "skill1"), false)) chill(p, e, 1); // +1 nữa ngoài onHit
        m.vfx().slash(p, Material.LIGHT_BLUE_STAINED_GLASS, 5f, 0.3f);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 1.4f);
    }

    /** Băng Liệt: nổ mảnh băng quanh mình, mạnh theo cộng dồn. */
    @Override public void combo2(Player p) {
        if (!m.pay(p, "combo2")) return;
        m.cue(p, "combo2");
        for (LivingEntity e : m.targets(p, 5)) {
            double bonus = 1 + shatter(p, e) * m.config().getDouble("bang-ha.shatter-per-stack");
            m.hit(p, e, m.power(p, "combo2") * bonus, false);
        }
        m.vfx().burst(p, p.getLocation().add(0, 1, 0), Material.BLUE_ICE, 16);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
    }

    /** Lãnh địa băng cố định tại chỗ thi triển, đánh mỗi giây. */
    @Override public void skill3(Player p) {
        if (!m.pay(p, "skill3")) return;
        m.cue(p, "charge");
        Location c = p.getLocation();
        double radius = m.config().getDouble("bang-ha.domain-radius");
        int seconds = m.config().getInt("bang-ha.domain-seconds");
        m.vfx().pillars(p, c, Material.PACKED_ICE, radius, 10, seconds * 20);
        for (int s = 0; s < seconds; s++) m.later(p, 1 + s * 20L, () -> {
            if (!p.getWorld().equals(c.getWorld())) return;
            m.vfx().array(c, color(p), radius);
            m.vfx().particle(c.clone().add(0, 1.5, 0), Particle.SNOWFLAKE, null, 40, radius / 2);
            for (LivingEntity e : m.targetsAt(p, c, radius)) m.hit(p, e, m.power(p, "skill3"), false);
        });
    }

    @Override public void finisher(Player p) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.7f, 1.4f);
        m.vfx().array(p.getLocation(), color(p), 7);
        m.later(p, 16, () -> m.vfx().swordRain(p, Material.DIAMOND_SWORD, color(p), 7));
        m.later(p, 30, () -> {
            m.cue(p, "finisher-hit");
            for (LivingEntity e : m.targets(p, 7)) {
                double bonus = 1 + shatter(p, e) * m.config().getDouble("bang-ha.shatter-per-stack");
                m.hit(p, e, m.power(p, "finisher") * bonus, true);
            }
            m.vfx().burst(p, p.getLocation().add(0, 1, 0), Material.BLUE_ICE, 24);
            p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.5f, 0.5f);
        });
    }

    @Override public void cleanup(UUID id) { chills.remove(id); }
}
