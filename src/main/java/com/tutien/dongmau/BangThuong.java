package com.tutien.dongmau;

import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** Băng Thương: cây thương băng bay, chạm địch hoặc tường thì gọi nổ. */
final class BangThuong {
    private BangThuong() {}

    static void phong(Plugin plugin, Player p, LivingEntity muc, int form,
                      Predicate<LivingEntity> hopLe, BiConsumer<Location, LivingEntity> trung) {
        Location dau = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(1.2));
        World w = dau.getWorld();
        float co = 1f + form * 0.45f;
        List<BlockDisplay> khoi = new ArrayList<>();
        Material ruot = form >= 2 ? Material.BLUE_ICE : Material.PACKED_ICE;
        khoi.add(manh(dau, ruot, 0, 0, -0.4f * co, 0.22f * co, 0.22f * co, 1.8f * co));       // thân
        khoi.add(manh(dau, Material.BLUE_ICE, 0, 0, 1.0f * co, 0.36f * co, 0.36f * co, 0.4f * co)); // đế mũi
        khoi.add(manh(dau, Material.ICE, 0, 0, 1.4f * co, 0.16f * co, 0.16f * co, 0.5f * co));     // mũi
        for (int i = 0; i < 4; i++) { // cánh đuôi
            float x = i < 2 ? (i == 0 ? 0.22f : -0.22f) : 0, y = i >= 2 ? (i == 2 ? 0.22f : -0.22f) : 0;
            khoi.add(manh(dau, Material.ICE, x * co, y * co, -0.6f * co, 0.1f * co, 0.1f * co, 0.6f * co));
        }
        w.playSound(dau, Sound.ITEM_TRIDENT_THROW, 1.2f, 0.7f);
        w.playSound(dau, Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);

        Particle.DustOptions xanh = new Particle.DustOptions(Color.fromRGB(70, 180, 255), 1.4f + form * 0.3f);
        double tocDo = 1.3 + form * 0.15;
        new BukkitRunnable() {
            Location at = dau;
            Vector v = dau.getDirection();
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || !p.getWorld().equals(w) || ++t > 30) {
                    no(at, null);
                    return;
                }
                if (muc != null && !muc.isDead() && muc.getWorld().equals(w)) {
                    Vector toi = muc.getLocation().add(0, muc.getHeight() / 2, 0).toVector().subtract(at.toVector());
                    if (toi.lengthSquared() > 0.01) v = toi.normalize();
                }
                RayTraceResult kq = w.rayTrace(at, v, tocDo, FluidCollisionMode.NEVER, true, 0.4 + form * 0.2,
                        e -> e != p && e instanceof LivingEntity l && hopLe.test(l));
                if (kq != null) {
                    no(kq.getHitPosition().toLocation(w),
                            kq.getHitEntity() instanceof LivingEntity l ? l : null);
                    return;
                }
                at = at.clone().add(v.clone().multiply(tocDo)).setDirection(v);
                for (BlockDisplay b : khoi) b.teleport(at);
                duoi();
            }

            /** Vệt xoắn nhiều sợi phía sau mũi thương. */
            private void duoi() {
                Vector u = v.clone().crossProduct(new Vector(0, 1, 0));
                if (u.lengthSquared() < 0.001) u = new Vector(1, 0, 0);
                u.normalize();
                Vector q = v.clone().crossProduct(u).normalize();
                int soi = 2 + form;
                for (double d = 0; d < tocDo; d += 0.25) {
                    Location tam = at.clone().subtract(v.clone().multiply(d));
                    for (int i = 0; i < soi; i++) {
                        double a = (t * tocDo - d) * 1.6 + i * Math.PI * 2 / soi, r = 0.4 + form * 0.2;
                        Location o = tam.clone().add(u.clone().multiply(Math.cos(a) * r))
                                .add(q.clone().multiply(Math.sin(a) * r));
                        w.spawnParticle(Particle.DUST, o, 1, 0, 0, 0, 0, xanh);
                    }
                }
                w.spawnParticle(Particle.SNOWFLAKE, at, 8 + form * 6, 0.2, 0.2, 0.2, 0.05);
                w.spawnParticle(Particle.END_ROD, at, 1 + form, 0.1, 0.1, 0.1, 0.03);
            }

            private void no(Location cho, LivingEntity dich) {
                khoi.forEach(BlockDisplay::remove);
                cancel();
                trung.accept(cho, dich);
            }
        }.runTaskTimer(plugin, 4L, 1L);
    }

    private static BlockDisplay manh(Location at, Material m, float x, float y, float z,
                                     float rong, float cao, float dai) {
        return at.getWorld().spawn(at, BlockDisplay.class, d -> {
            d.setBlock(m.createBlockData());
            d.setTransformation(new Transformation(new Vector3f(x - rong / 2, y - cao / 2, z),
                    new Quaternionf(), new Vector3f(rong, cao, dai), new Quaternionf()));
            d.setTeleportDuration(1);
            d.setPersistent(false);
        });
    }

    /** Vụ nổ băng: chớp nổ, mảnh vỡ, sóng xung kích lan ra và cầu tuyết. Không phá khối. */
    static void hieuUngNo(Plugin plugin, Location tam, double banKinh, int form) {
        World w = tam.getWorld();
        w.spawnParticle(form >= 2 ? Particle.EXPLOSION_EMITTER : Particle.EXPLOSION, tam, 1 + form);
        w.spawnParticle(Particle.SNOWFLAKE, tam, 150 + form * 120, 0.4, 0.4, 0.4, 0.35 + form * 0.08);
        w.spawnParticle(Particle.ITEM_SNOWBALL, tam, 60 + form * 40, banKinh / 3, 0.6, banKinh / 3, 0.2);
        w.spawnParticle(Particle.BLOCK, tam, 80 + form * 60, banKinh / 3, 0.5, banKinh / 3,
                Material.BLUE_ICE.createBlockData());
        w.spawnParticle(Particle.END_ROD, tam, 30 + form * 30, 0.2, 0.2, 0.2, 0.25 + form * 0.08);
        w.playSound(tam, Sound.ENTITY_GENERIC_EXPLODE, 1f + form * 0.3f, 1.3f - form * 0.15f);
        w.playSound(tam, Sound.BLOCK_GLASS_BREAK, 1.5f, 0.5f);
        Particle.DustOptions dam = new Particle.DustOptions(Color.fromRGB(60, 150, 255), 1.8f + form * 0.3f);
        Particle.DustOptions nhat = new Particle.DustOptions(Color.fromRGB(210, 248, 255), 1.4f + form * 0.2f);
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (++t > 8) {
                    cancel();
                    return;
                }
                double r = banKinh * t / 8.0;
                int n = (int) (20 + r * 9);
                for (int i = 0; i < n; i++) {
                    double a = i * Math.PI * 2 / n;
                    w.spawnParticle(Particle.DUST, tam.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r),
                            1, 0, 0, 0, 0, dam);
                    if (form >= 1) // vòng dọc thành quả cầu
                        w.spawnParticle(Particle.DUST, tam.clone().add(Math.cos(a) * r, Math.sin(a) * r, 0),
                                1, 0, 0, 0, 0, nhat);
                    if (form >= 2)
                        w.spawnParticle(Particle.DUST, tam.clone().add(0, Math.sin(a) * r, Math.cos(a) * r),
                                1, 0, 0, 0, 0, nhat);
                }
                w.spawnParticle(Particle.CLOUD, tam, 8 + form * 6, r / 2, 0.3, r / 2, 0.02);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
}
