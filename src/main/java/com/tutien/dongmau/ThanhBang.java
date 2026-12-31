package com.tutien.dongmau;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Player;
import org.bukkit.entity.LivingEntity;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Thanh băng bay từ một điểm tới mục tiêu (đuổi theo) hoặc tới một vị trí. */
public final class ThanhBang {
    private static final double TOC_DO = 1.2; // ô mỗi tick

    private ThanhBang() {}

    /** Chỉ để nhìn: 3 cổng sau lưng, bắn vào địch đang ngắm. Không gây thêm sát thương. */
    public static void trinhDien(Plugin plugin, Player p) {
        Location mat = p.getEyeLocation();
        Vector truoc = mat.getDirection().setY(0);
        if (truoc.lengthSquared() < 0.001) truoc = new Vector(0, 0, 1);
        truoc.normalize();
        Vector ben = new Vector(-truoc.getZ(), 0, truoc.getX());
        var kq = p.getWorld().rayTrace(mat, mat.getDirection(), 24, FluidCollisionMode.NEVER, true, 0.6,
                en -> en != p && (en instanceof Enemy || en instanceof Player) && !en.hasMetadata("NPC"));
        LivingEntity muc = kq != null && kq.getHitEntity() instanceof LivingEntity l ? l : null;
        for (int i = -1; i <= 1; i++) {
            Location cua = mat.clone().subtract(truoc.clone().multiply(1.5))
                    .add(ben.clone().multiply(i * 1.8))
                    .add(0, i == 0 ? 1.8 : 0.7, 0);
            if (cua.getBlock().getType().isSolid()) continue;
            if (muc != null) phong(plugin, cua, muc, null, 1, null);
            else BangVfx.cong(plugin, cua, mat.getDirection(), 1);
        }
    }

    /** Mở cổng tại điểm xuất phát, 8 tick sau thanh băng bay ra. */
    static void phong(Plugin plugin, Location tu, LivingEntity mucTieu, Location diem, int form, Runnable trung) {
        Vector huong = dich(mucTieu, diem).toVector().subtract(tu.toVector());
        if (huong.lengthSquared() < 0.001) huong = new Vector(0, 1, 0);
        BangVfx.cong(plugin, tu, huong, form);
        tu.getWorld().playSound(tu, Sound.BLOCK_PORTAL_TRIGGER, 0.15f, 1.8f);
        plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> bay(plugin, tu, mucTieu, diem, form, trung), 8L);
    }

    private static void bay(Plugin plugin, Location tu, LivingEntity mucTieu, Location diem, int form, Runnable trung) {
        Vector dau = dich(mucTieu, diem).toVector().subtract(tu.toVector());
        if (dau.lengthSquared() < 0.001) dau = new Vector(0, 1, 0);
        Location batDau = tu.clone().setDirection(dau);
        BlockDisplay thanh = tu.getWorld().spawn(batDau, BlockDisplay.class, d -> {
            d.setBlock((form >= 2 ? Material.BLUE_ICE : Material.PACKED_ICE).createBlockData());
            float day = 0.14f + form * 0.03f, dai = 0.9f + form * 0.2f;
            d.setTransformation(new Transformation(new Vector3f(-day / 2, -day / 2, -dai / 2),
                    new Quaternionf(), new Vector3f(day, day, dai), new Quaternionf()));
            d.setTeleportDuration(1);
            d.setPersistent(false);
        });
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                Location at = thanh.getLocation();
                if (++t > 40 || !thanh.isValid() || (mucTieu != null
                        && (mucTieu.isDead() || !mucTieu.getWorld().equals(at.getWorld())))) {
                    ket();
                    return;
                }
                Location toi = dich(mucTieu, diem);
                Vector v = toi.toVector().subtract(at.toVector());
                if (v.length() <= TOC_DO) {
                    at.getWorld().spawnParticle(Particle.SNOWFLAKE, toi, 25, 0.25, 0.35, 0.25, 0.08);
                    at.getWorld().playSound(toi, Sound.BLOCK_GLASS_BREAK, 0.7f, 1.8f);
                    ket();
                    if (trung != null) trung.run();
                    return;
                }
                v.normalize();
                Location moi = at.clone().add(v.clone().multiply(TOC_DO)).setDirection(v);
                if (moi.getBlock().getType().isSolid()) { // đụng tường thì vỡ
                    ket();
                    return;
                }
                thanh.teleport(moi);
                BangVfx.xoan(moi, v, t * TOC_DO, form);
            }
            private void ket() {
                thanh.remove();
                cancel();
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private static Location dich(LivingEntity t, Location diem) {
        return t != null ? t.getLocation().add(0, t.getHeight() / 2, 0) : diem;
    }
}
