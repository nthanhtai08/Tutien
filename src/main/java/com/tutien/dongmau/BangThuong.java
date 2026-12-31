package com.tutien.dongmau;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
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
                for (int i = 0; i < 24; i++) { // trận băng xoay dưới chân
                    double a = i * Math.PI / 12 + t * 0.08, r = 1.2 + phan * (1 + form * 0.4);
                    w.spawnParticle(Particle.DUST, p.getLocation().add(Math.cos(a) * r, 0.1, Math.sin(a) * r),
                            1, 0, 0, 0, 0, i % 3 == 0 ? trang : xanh);
                }
                // kiểu Fuga: cung lửa giương ra, dây kéo dần về sau
                Vector huong = p.getEyeLocation().getDirection();
                Vector ngang = huong.clone().crossProduct(new Vector(0, 1, 0));
                if (ngang.lengthSquared() < 0.001) ngang = new Vector(1, 0, 0);
                ngang.normalize();
                Vector len = ngang.clone().crossProduct(huong).normalize();
                double dai = (1.2 + form * 0.3) * Math.min(1, phan * 1.5);
                Location keo = o.clone().subtract(huong.clone().multiply(0.5 + phan * 1.3));
                for (double k = -1; k <= 1; k += 0.1) {
                    Location canhCung = o.clone().add(len.clone().multiply(k * dai))
                            .add(huong.clone().multiply(0.6 - k * k * 0.9));
                    w.spawnParticle(Particle.SOUL_FIRE_FLAME, canhCung, 1, 0.02, 0.02, 0.02, 0.005);
                    if (t % 2 == 0) { // dây cung
                        Location dau = o.clone().add(len.clone().multiply(k * dai))
                                .subtract(huong.clone().multiply(0.3 * Math.abs(k)));
                        Vector veKeo = keo.toVector().subtract(o.toVector()).multiply(1 - Math.abs(k));
                        w.spawnParticle(Particle.DUST, dau.add(veKeo), 1, 0, 0, 0, 0, trang);
                    }
                }
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, keo, 3 + form, 0.1, 0.1, 0.1, 0.03);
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
                w.spawnParticle(Particle.EXPLOSION, o, 1);
                w.spawnParticle(Particle.SNOWFLAKE, o, 60 + form * 30, 0.2, 0.2, 0.2, 0.3);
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
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, at, 25 + form * 12, 0.25, 0.25, 0.25, 0.12);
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

    /** Phá khối thật quanh tâm nổ; khối bị phá văng lên thành mảnh vụn. */
    private static void phaKhoi(Plugin plugin, Player p, Location tam, int form) {
        var rnd = java.util.concurrent.ThreadLocalRandom.current();
        double r = 2.5 + form * 0.8; // bán kính hố nổ
        int n = (int) Math.ceil(r), toiDa = 20 + form * 10;
        List<BlockDisplay> ds = new ArrayList<>();
        List<Vector> van = new ArrayList<>();
        for (int x = -n; x <= n; x++)
            for (int y = -n; y <= n; y++)
                for (int z = -n; z <= n; z++) {
                    Block khoi = tam.clone().add(x, y, z).getBlock();
                    double xa = khoi.getLocation().add(0.5, 0.5, 0.5).distance(tam);
                    if (xa > r - rnd.nextDouble(0.8)) continue; // viền hố lởm chởm
                    float cung = khoi.getType().getHardness();
                    // bỏ qua khí, nước, lava, bedrock, obsidian và khối chứa đồ/dữ liệu
                    if (khoi.isEmpty() || khoi.isLiquid() || cung < 0 || cung >= 50
                            || khoi.getState() instanceof TileState) continue;
                    // hỏi các plugin bảo vệ đất như khi người chơi tự đập
                    BlockBreakEvent ev = new BlockBreakEvent(khoi, p);
                    ev.setDropItems(false);
                    ev.setExpToDrop(0);
                    Bukkit.getPluginManager().callEvent(ev);
                    if (ev.isCancelled()) continue;
                    BlockData data = khoi.getBlockData();
                    khoi.setType(Material.AIR);
                    if (ds.size() < toiDa && rnd.nextInt(3) == 0) {
                        ds.add(tam.getWorld().spawn(khoi.getLocation(), BlockDisplay.class, b -> {
                            b.setBlock(data);
                            b.setTeleportDuration(1);
                            b.setPersistent(false);
                        }));
                        van.add(new Vector(x / r * 0.3, rnd.nextDouble(0.4, 0.75 + form * 0.1), z / r * 0.3));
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

    /** Gai băng trồi lên quanh hố rồi tan (chỉ là hình ảnh). */
    private static void gaiBang(Plugin plugin, Location tam, double banKinh, int form) {
        List<BlockDisplay> ds = new ArrayList<>();
        int so = 8 + form * 3;
        for (int i = 0; i < so; i++) {
            double a = i * Math.PI * 2 / so, r = banKinh * (i % 2 == 0 ? 0.8 : 0.55);
            float cao = 1.2f + form * 0.5f + (i % 3) * 0.4f;
            Quaternionf nghieng = new Quaternionf().rotateY((float) -a).rotateZ(-0.35f);
            ds.add(tam.getWorld().spawn(tam.clone().add(Math.cos(a) * r, -0.5, Math.sin(a) * r),
                    BlockDisplay.class, b -> {
                        b.setBlock(Material.PACKED_ICE.createBlockData());
                        b.setBrightness(new Display.Brightness(15, 15));
                        b.setPersistent(false);
                        b.setTransformation(new Transformation(new Vector3f(), nghieng,
                                new Vector3f(0.35f, cao, 0.35f), new Quaternionf()));
                    }));
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (BlockDisplay d : ds) {
                d.getWorld().spawnParticle(Particle.BLOCK, d.getLocation(), 20, 0.2, 0.5, 0.2,
                        Material.PACKED_ICE.createBlockData());
                d.remove();
            }
            tam.getWorld().playSound(tam, Sound.BLOCK_GLASS_BREAK, 1.5f, 1.2f);
        }, 40L);
    }

    /** Vụ nổ băng: chớp nổ, mảnh vỡ, sóng xung kích lan ra và cầu tuyết. Phá khối quanh tâm. */
    static void hieuUngNo(Plugin plugin, Player p, Location tam, double banKinh, int form) {
        World w = tam.getWorld();
        phaKhoi(plugin, p, tam, form);
        gaiBang(plugin, tam, banKinh, form);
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
                for (double h = 0; h < t * (1 + form * 0.3); h += 0.35) { // cột lửa xoáy bốc lên
                    double a = h * 1.8 + t, rc = 0.5 + form * 0.25 + h * 0.08;
                    for (int i = 0; i < 3; i++)
                        w.spawnParticle(Particle.SOUL_FIRE_FLAME,
                                tam.clone().add(Math.cos(a + i * 2.1) * rc, h, Math.sin(a + i * 2.1) * rc),
                                2, 0.1, 0.1, 0.1, 0.02);
                }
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
