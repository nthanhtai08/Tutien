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

    private static final int TU = 30; // 1,5 giây

    /** Tụ mũi tên 1,5 giây (vẫn ngắm được) rồi bắn về đúng tâm ngắm. */
    static void phong(Plugin plugin, Player p, int form,
                      Predicate<LivingEntity> hopLe, BiConsumer<Location, LivingEntity> trung) {
        World w = p.getWorld();
        float co = 1f + form * 0.4f;
        List<Manh> ten = dungTen(viTriTu(p), form);
        Particle.DustOptions xanh = new Particle.DustOptions(Color.fromRGB(70, 180, 255), 1.3f + form * 0.3f);
        Particle.DustOptions trang = new Particle.DustOptions(Color.fromRGB(215, 250, 255), 1.0f + form * 0.2f);
        BangVfx.tuTien(plugin, p, form);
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
                camXuong(plugin, p, w, cho, dich, form, trung);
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
        double r = 3.2 + form * 0.9; // bán kính hố nổ
        int n = (int) Math.ceil(r), toiDa = 50 + form * 25;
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
                            || khoi.getState() instanceof TileState || LuyenMau.laKhoi(khoi)) continue;
                    // hỏi các plugin bảo vệ đất như khi người chơi tự đập
                    BlockBreakEvent ev = new BlockBreakEvent(khoi, p);
                    ev.setDropItems(false);
                    ev.setExpToDrop(0);
                    Bukkit.getPluginManager().callEvent(ev);
                    boolean matDat = !khoi.getRelative(0, 1, 0).getType().isSolid();
                    BlockData data = khoi.getBlockData();
                    if (!ev.isCancelled()) khoi.setType(Material.AIR);
                    else if (!matDat) continue;
                    if (ds.size() < toiDa && (matDat || rnd.nextInt(3) == 0)) {
                        ds.add(tam.getWorld().spawn(khoi.getLocation(), BlockDisplay.class, b -> {
                            b.setBlock(data);
                            b.setTeleportDuration(1);
                            b.setPersistent(false);
                        }));
                        van.add(new Vector(x / r * 0.3, rnd.nextDouble(0.6, 1.0 + form * 0.12), z / r * 0.3));
                    }
                }
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (++t > 40) {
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

    /** Cổng không gian xoay vòng: mở dần, có vòng ngoài, vòng trong và tay xoáy. */
    private static void cong(World w, Location tam, int t, int form) {
        double mo = Math.min(1, (t + 24) / 8.0), r = (3 + form * 0.8) * mo, quay = t * 0.25;
        Particle.DustOptions dam = new Particle.DustOptions(Color.fromRGB(40, 90, 255), 2f);
        Particle.DustOptions nhat = new Particle.DustOptions(Color.fromRGB(170, 240, 255), 1.5f);
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI / 20;
            w.spawnParticle(Particle.DUST, tam.clone().add(Math.cos(a + quay) * r, 0, Math.sin(a + quay) * r),
                    1, 0, 0, 0, 0, i % 5 == 0 ? nhat : dam, true);
            if (i % 2 == 0) // vòng trong quay ngược
                w.spawnParticle(Particle.SOUL_FIRE_FLAME,
                        tam.clone().add(Math.cos(a - quay) * r * 0.7, 0, Math.sin(a - quay) * r * 0.7),
                        1, 0, 0, 0, 0, null, true);
        }
        for (int tay = 0; tay < 4; tay++)
            for (double q = 0.1; q < 1; q += 0.1) {
                double a = tay * Math.PI / 2 + q * 3 + quay;
                w.spawnParticle(Particle.DUST, tam.clone().add(Math.cos(a) * r * q, 0, Math.sin(a) * r * q),
                        1, 0, 0, 0, 0, nhat, true);
            }
        w.spawnParticle(Particle.REVERSE_PORTAL, tam, 15, r / 3, 0.1, r / 3, 0.02, null, true);
    }

    /** 5 mũi băng từ cổng lao xuống: 4 mũi vây quanh, mũi lớn giữa kết liễu. */
    private static void camXuong(Plugin plugin, Player p, World w, Location cho, LivingEntity dich, int form,
                                 BiConsumer<Location, LivingEntity> trung) {
        float k = 1.8f + form * 0.6f;
        List<List<Manh>> mui = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Location dau = viTriMui(cho, i, form).add(0, 8 + 1.2 * k, 0);
            dau.setPitch(90); // mũi chúc xuống
            mui.add(dungTen(dau, form));
        }
        w.playSound(cho, Sound.BLOCK_PORTAL_TRIGGER, 1f, 1.6f);
        new BukkitRunnable() {
            int t = -24; // 24 tick đầu mở cổng
            Location diem = cho.clone();

            @Override
            public void run() {
                t++;
                if (t <= 13) {
                    if (dich != null && !dich.isDead() && dich.getWorld().equals(w))
                        diem = dich.getLocation().add(0, dich.getHeight() / 2, 0);
                    cong(w, diem.clone().add(0, 8 + 1.2 * k, 0), t, form);
                }
                for (int i = 0; i < 5; i++) {
                    int roi = t - i * 2; // mỗi mũi cách nhau 2 tick, mũi giữa (i = 4) cuối cùng
                    if (roi > 5) continue; // đã cắm xuống
                    float co = i == 4 ? k : k * 0.65f;
                    List<Manh> ten = mui.get(i);
                    double q = Math.max(0, roi) / 5.0;
                    Location o = viTriMui(diem, i, form).add(0, 8 * (1 - q * q) + 1.2 * co, 0);
                    o.setPitch(90);
                    ten.forEach(m -> m.d.teleport(o));
                    if (t == -23) ten.forEach(m -> m.dat(co));
                    if (roi == 0) w.playSound(o, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.5f, 0.6f + i * 0.1f);
                    if (roi > 0) {
                        w.spawnParticle(Particle.SOUL_FIRE_FLAME, o, 40, 0.4, 1.2, 0.4, 0.08);
                        w.spawnParticle(Particle.END_ROD, o.clone().add(0, co * 2, 0), 15, 0.2, 1.5, 0.2, 0.05);
                        w.spawnParticle(Particle.SNOWFLAKE, o, 25, 0.5, 1, 0.5, 0.1);
                    }
                    if (roi == 5) cham(i, viTriMui(diem, i, form), co);
                }
                if (t >= 50) { // vỡ tan
                    for (List<Manh> ten : mui) {
                        Location o = ten.get(0).d.getLocation();
                        w.spawnParticle(Particle.BLOCK, o, 100, 0.4, 1.5, 0.4, Material.BLUE_ICE.createBlockData());
                        ten.forEach(m -> m.d.remove());
                    }
                    w.playSound(diem, Sound.BLOCK_GLASS_BREAK, 2f, 0.7f);
                    cancel();
                }
            }

            private void cham(int i, Location dat, float co) {
                if (i == 4) { // cú kết: gây sát thương + nổ lớn
                    trung.accept(dat, dich);
                    w.strikeLightningEffect(dat);
                    w.spawnParticle(Particle.EXPLOSION_EMITTER, dat, 10, 3, 1, 3);
                    w.playSound(dat, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 3f, 0.5f);
                    w.playSound(dat, Sound.ENTITY_GENERIC_EXPLODE, 3f, 0.5f);
                    w.spawnParticle(Particle.SOUL_FIRE_FLAME, dat, 300, 0.3, 0.3, 0.3, 0.7);
                    w.spawnParticle(Particle.END_ROD, dat, 200, 0.3, 0.3, 0.3, 0.8);
                } else { // mũi phụ: chỉ phá khối và hiệu ứng, không cộng sát thương
                    if (p.isOnline() && p.getWorld().equals(w)) phaKhoi(plugin, p, dat, form);
                    w.spawnParticle(Particle.EXPLOSION_EMITTER, dat, 3, 1, 0.5, 1);
                    w.spawnParticle(Particle.SOUL_FIRE_FLAME, dat, 80, 0.2, 0.2, 0.2, 0.35);
                    w.spawnParticle(Particle.SNOWFLAKE, dat, 100, 0.3, 0.3, 0.3, 0.4);
                    w.playSound(dat, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 1.2f);
                }
                RayTraceResult day = w.rayTraceBlocks(dat, new Vector(0, -1, 0), 10, FluidCollisionMode.NEVER, true);
                Location o = day != null ? day.getHitPosition().toLocation(w) : dat.clone();
                o.add(0, 1.2 * co, 0);
                o.setPitch(90);
                mui.get(i).forEach(m -> m.d.teleport(o));
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Mũi 0..3 đứng quanh mục tiêu, mũi 4 ở chính giữa. */
    private static Location viTriMui(Location tam, int i, int form) {
        Location o = tam.clone();
        o.setYaw(0);
        o.setPitch(0);
        if (i < 4) {
            double a = i * Math.PI / 2 + Math.PI / 4, r = 2.2 + form * 0.4;
            o.add(Math.cos(a) * r, 0, Math.sin(a) * r);
        }
        return o;
    }

    /** Vụ nổ băng: chớp nổ, mảnh vỡ, sóng xung kích lan ra và cầu tuyết. Phá khối quanh tâm. */
    static void hieuUngNo(Plugin plugin, Player p, Location tam, double banKinh, int form) {
        BangVfx.noTien(plugin, tam, banKinh, form);
        World w = tam.getWorld();
        // phá từ mặt đất dưới chân mục tiêu, không phải giữa thân nó
        RayTraceResult dat = w.rayTraceBlocks(tam, new Vector(0, -1, 0), 6, FluidCollisionMode.NEVER, true);
        phaKhoi(plugin, p, dat != null ? dat.getHitPosition().toLocation(w) : tam, form);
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
