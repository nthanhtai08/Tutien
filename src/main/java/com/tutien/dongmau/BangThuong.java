package com.tutien.dongmau;

import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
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

    private static final int TU = 60; // 3 giây

    /** Tụ mũi tên 3 giây (vẫn ngắm được) rồi bắn về đúng tâm ngắm. */
    static void phong(Plugin plugin, Player p, int form,
                      Predicate<LivingEntity> hopLe, BiConsumer<Location, LivingEntity> trung) {
        World w = p.getWorld();
        float co = 1f + form * 0.4f;
        List<Manh> ten = dungTen(viTriTu(p), form);
        Particle.DustOptions xanh = new Particle.DustOptions(Color.fromRGB(70, 180, 255), 1.3f + form * 0.3f);
        Particle.DustOptions trang = new Particle.DustOptions(Color.fromRGB(215, 250, 255), 1.0f + form * 0.2f);
        new BukkitRunnable() {
            int t = 0;
            Location at;
            Vector v;
            LivingEntity muc;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || !p.getWorld().equals(w)) {
                    xoa();
                    return;
                }
                if (t < TU) tu();
                else bay();
                t++;
            }

            private void tu() {
                Location o = viTriTu(p);
                at = o;
                double phan = t / (double) TU;
                if (t % 2 == 0) {
                    float k = (float) (0.15 + 0.85 * phan) * co;
                    for (Manh m : ten) m.dat(k);
                }
                for (Manh m : ten) m.d.teleport(o);
                // các dòng khí xoáy cuộn vào mũi tên
                int dong = 4 + form * 2;
                for (int i = 0; i < dong; i++)
                    for (int j = 0; j < 5; j++) {
                        double q = ((t * 0.05 + j * 0.2) % 1.0); // 0 ở ngoài, 1 ở tâm
                        double r = (1 - q) * (3 + form * 0.8), a = i * Math.PI * 2 / dong + q * 5 + t * 0.1;
                        Location h = o.clone().add(Math.cos(a) * r, Math.sin(a * 2) * r * 0.4, Math.sin(a) * r);
                        w.spawnParticle(Particle.DUST, h, 1, 0, 0, 0, 0, j % 2 == 0 ? xanh : trang);
                        if (j == 0) w.spawnParticle(Particle.SNOWFLAKE, h, 1, 0, 0, 0, 0);
                    }
                w.spawnParticle(Particle.END_ROD, o, 1 + (int) (phan * (2 + form)), 0.1, 0.1, 0.1, 0.05);
                if (t % 10 == 0) w.playSound(o, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.5f, (float) (0.6 + phan));
                if (t == TU - 1) ban(o);
            }

            private void ban(Location o) {
                Location mat = p.getEyeLocation();
                RayTraceResult kq = w.rayTrace(mat, mat.getDirection(), 48, FluidCollisionMode.NEVER, true, 0.6,
                        e -> e != p && e instanceof LivingEntity l && hopLe.test(l));
                muc = kq != null && kq.getHitEntity() instanceof LivingEntity l ? l : null;
                Vector dich = kq != null ? kq.getHitPosition()
                        : mat.toVector().add(mat.getDirection().multiply(48));
                v = dich.subtract(o.toVector()).normalize();
                w.playSound(o, Sound.ITEM_TRIDENT_THROW, 2f, 0.6f);
                w.playSound(o, Sound.ENTITY_WITHER_SHOOT, 0.7f, 1.6f);
            }

            private void bay() {
                if (t > TU + 40) {
                    no(at, null);
                    return;
                }
                if (muc != null && !muc.isDead() && muc.getWorld().equals(w)) {
                    Vector toi = muc.getLocation().add(0, muc.getHeight() / 2, 0).toVector().subtract(at.toVector());
                    if (toi.lengthSquared() > 0.01) v = toi.normalize();
                }
                double tocDo = 1.4 + form * 0.15;
                RayTraceResult kq = w.rayTrace(at, v, tocDo + 0.5, FluidCollisionMode.NEVER, true, 0.5 + form * 0.2,
                        e -> e != p && e instanceof LivingEntity l && hopLe.test(l));
                if (kq != null) {
                    no(kq.getHitPosition().toLocation(w),
                            kq.getHitEntity() instanceof LivingEntity l ? l : null);
                    return;
                }
                at = at.clone().add(v.clone().multiply(tocDo)).setDirection(v);
                for (Manh m : ten) m.d.teleport(at);
                duoi(tocDo);
            }

            private void duoi(double tocDo) {
                Vector u = v.clone().crossProduct(new Vector(0, 1, 0));
                if (u.lengthSquared() < 0.001) u = new Vector(1, 0, 0);
                u.normalize();
                Vector q = v.clone().crossProduct(u).normalize();
                int soi = 3 + form;
                for (double k = 0; k < tocDo; k += 0.2) {
                    Location tam = at.clone().subtract(v.clone().multiply(k));
                    for (int i = 0; i < soi; i++) {
                        double a = (t * tocDo - k) * 1.5 + i * Math.PI * 2 / soi, r = 0.6 + form * 0.25;
                        Location h = tam.clone().add(u.clone().multiply(Math.cos(a) * r))
                                .add(q.clone().multiply(Math.sin(a) * r));
                        w.spawnParticle(Particle.DUST, h, 1, 0, 0, 0, 0, i % 2 == 0 ? xanh : trang);
                    }
                }
                w.spawnParticle(Particle.SNOWFLAKE, at, 12 + form * 8, 0.3, 0.3, 0.3, 0.08);
                w.spawnParticle(Particle.END_ROD, at, 3 + form * 2, 0.15, 0.15, 0.15, 0.04);
            }

            private void xoa() {
                ten.forEach(m -> m.d.remove());
                cancel();
            }

            private void no(Location cho, LivingEntity dich) {
                xoa();
                trung.accept(cho, dich);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private static Location viTriTu(Player p) {
        Location mat = p.getEyeLocation();
        return mat.clone().add(mat.getDirection().multiply(1.2)).add(0, 1.4, 0);
    }

    /** Một mảnh của mũi tên; tâm và kích thước tính theo hệ số phóng to. */
    private record Manh(BlockDisplay d, Vector3f tam, Quaternionf xoay, Vector3f co) {
        void dat(float k) {
            Vector3f s = new Vector3f(co).mul(k);
            Vector3f lech = xoay.transform(new Vector3f(s).mul(0.5f));
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(2);
            d.setTransformation(new Transformation(new Vector3f(tam).mul(k).sub(lech),
                    xoay, s, new Quaternionf()));
        }
    }

    private static List<Manh> dungTen(Location at, int form) {
        List<Manh> ds = new ArrayList<>();
        float nua = (float) (Math.PI / 4);
        them(ds, at, Material.BLUE_ICE, 0, 0, 0, new Quaternionf(), 0.1f, 0.1f, 2.4f);                 // lõi
        them(ds, at, Material.LIGHT_BLUE_STAINED_GLASS, 0, 0, 0, new Quaternionf(), 0.2f, 0.2f, 2.1f); // vỏ sáng
        them(ds, at, Material.PACKED_ICE, 0, 0, 1.35f, new Quaternionf().rotateY(nua), 0.5f, 0.07f, 0.5f);
        them(ds, at, Material.PACKED_ICE, 0, 0, 1.35f, new Quaternionf().rotateX(nua), 0.07f, 0.5f, 0.5f);
        them(ds, at, Material.SEA_LANTERN, 0, 0, 1.35f, new Quaternionf().rotateZ(nua), 0.16f, 0.16f, 0.3f);
        them(ds, at, Material.ICE, 0, 0, 1.75f, new Quaternionf().rotateZ(nua), 0.09f, 0.09f, 0.35f);  // mũi nhọn
        int canh = form >= 2 ? 6 : 4;
        for (int i = 0; i < canh; i++) { // cánh đuôi xòe
            float a = (float) (i * Math.PI * 2 / canh);
            them(ds, at, Material.ICE, (float) Math.cos(a) * 0.2f, (float) Math.sin(a) * 0.2f, -1.05f,
                    new Quaternionf().rotateZ(a).rotateY(0.5f), 0.34f, 0.04f, 0.5f);
        }
        return ds;
    }

    private static void them(List<Manh> ds, Location at, Material m, float x, float y, float z,
                             Quaternionf xoay, float rong, float cao, float dai) {
        BlockDisplay d = at.getWorld().spawn(at, BlockDisplay.class, b -> {
            b.setBlock(m.createBlockData());
            b.setBrightness(new Display.Brightness(15, 15));
            b.setTeleportDuration(1);
            b.setPersistent(false);
        });
        Manh manh = new Manh(d, new Vector3f(x, y, z), xoay, new Vector3f(rong, cao, dai));
        manh.dat(0.15f);
        ds.add(manh);
    }

    /** Khối bay tung tóe: chỉ là bản sao hình ảnh, địa hình không bị phá. */
    private static void vangKhoi(Plugin plugin, Location tam, double banKinh, int form) {
        List<BlockDisplay> ds = new ArrayList<>();
        List<Vector> van = new ArrayList<>();
        var rnd = java.util.concurrent.ThreadLocalRandom.current();
        for (int i = 0; i < 20 + form * 14; i++) {
            double x = rnd.nextDouble(-banKinh, banKinh), z = rnd.nextDouble(-banKinh, banKinh);
            for (int y = 2; y >= -3; y--) {
                var khoi = tam.clone().add(x, y, z).getBlock();
                if (!khoi.getType().isSolid() || khoi.getRelative(0, 1, 0).getType().isSolid()) continue;
                ds.add(tam.getWorld().spawn(khoi.getLocation().add(0, 1, 0), BlockDisplay.class, b -> {
                    b.setBlock(khoi.getBlockData());
                    b.setTeleportDuration(1);
                    b.setPersistent(false);
                }));
                van.add(new Vector(x / banKinh * 0.25, rnd.nextDouble(0.45, 0.8 + form * 0.12), z / banKinh * 0.25));
                break;
            }
        }
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (++t > 30) {
                    ds.forEach(BlockDisplay::remove);
                    cancel();
                    return;
                }
                for (int i = 0; i < ds.size(); i++) {
                    ds.get(i).teleport(ds.get(i).getLocation().add(van.get(i)));
                    van.get(i).setY(van.get(i).getY() - 0.06);
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    /** Vụ nổ băng: chớp nổ, mảnh vỡ, sóng xung kích lan ra và cầu tuyết. Không phá khối. */
    static void hieuUngNo(Plugin plugin, Location tam, double banKinh, int form) {
        World w = tam.getWorld();
        vangKhoi(plugin, tam, banKinh, form);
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
