package com.tutien.dongmau;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

/** Hiệu ứng hạt của huyết mạch Adrenaline. Chỉ là hình ảnh, không gây sát thương. */
final class AdrenalineVfx {
    private AdrenalineVfx() {}

    static final Particle.DustOptions DO = new Particle.DustOptions(Color.fromRGB(255, 30, 45), 0.75f);
    static final Particle.DustOptions MAU = new Particle.DustOptions(Color.fromRGB(140, 0, 10), 0.7f);
    static final Particle.DustOptions DEN = new Particle.DustOptions(Color.fromRGB(10, 0, 5), 0.62f);
    static final Particle.DustOptions VANG = new Particle.DustOptions(Color.fromRGB(255, 200, 40), 0.72f);
    static final Particle.DustOptions TRANG = new Particle.DustOptions(Color.fromRGB(255, 245, 235), 0.68f);

    private static double ngau(double r) {
        return ThreadLocalRandom.current().nextDouble(-r, r);
    }

    static void vong(Location tam, double r, Particle.DustOptions mau) {
        int n = (int) Math.max(24, r * 14);
        for (int i = 0; i < n; i++) {
            double g = Math.PI * 2 * i / n;
            tam.getWorld().spawnParticle(Particle.DUST, tam.clone().add(Math.cos(g) * r, 0, Math.sin(g) * r),
                    1, 0.05, 0.05, 0.05, 0, mau);
        }
    }

    /** Vòng xung lực lan dần ra ngoài, cuốn theo mảnh đất. */
    static void songXungLuc(Plugin plugin, Location tam, double banKinh) {
        Hinh.no(plugin, tam.clone().add(0, 0.15, 0), Hinh.VONG_3D, Hinh.nam(0), 1f, (float) (banKinh * 2.3), 9);
        new BukkitRunnable() {
            double r = 0.8;

            @Override
            public void run() {
                if (r > banKinh) {
                    cancel();
                    return;
                }
                World w = tam.getWorld();
                Location nen = tam.clone().add(0, 0.2, 0);
                vong(nen, r, DO);
                vong(nen.clone().add(0, 0.5, 0), r * 0.9, DEN);
                vong(nen.clone().add(0, 1.1, 0), r * 0.75, VANG);
                Material dat = tam.clone().add(0, -0.5, 0).getBlock().getType();
                for (int i = 0; i < 16; i++) {
                    double g = Math.PI * i / 8;
                    Location l = nen.clone().add(Math.cos(g) * r, 0, Math.sin(g) * r);
                    w.spawnParticle(Particle.CLOUD, l, 2, 0.2, 0.1, 0.2, 0.08);
                    if (dat.isSolid()) w.spawnParticle(Particle.BLOCK, l, 6, 0.3, 0.3, 0.3, dat.createBlockData());
                }
                r += 1.1;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Lúc thức tỉnh: cột máu bốc lên, xoắn ốc, nổ và xung lực. */
    static void thucTinh(Plugin plugin, Player p) {
        var pl_ = Hinh.pl();
        Hinh.tran(pl_, p.getLocation(), Hinh.TRAN_3D, 11f, 50);
        Hinh.noi(pl_, p.getLocation().add(0, 18, 0), p.getLocation(), Hinh.SET_3D, 7f, 14);
        Hinh.va(pl_, p.getLocation().add(0, 1, 0), Hinh.CHOP_VANG, Hinh.VONG_3D, Hinh.NUT_3D, 6f);
        World w = p.getWorld();
        Location goc = p.getLocation();
        w.spawnParticle(Particle.EXPLOSION_EMITTER, goc.clone().add(0, 1, 0), 1);
        w.spawnParticle(Particle.FIREWORK, goc.clone().add(0, 1, 0), 150, 0.3, 0.6, 0.3, 0.4);
        w.spawnParticle(Particle.LAVA, goc, 40, 1, 0.2, 1);
        songXungLuc(plugin, goc, 9);
        Hinh.vo(plugin, goc.clone().add(0, 1, 0), Hinh.MAU_3D, 28, 4.5, 0.7f);
        for (int i = 0; i < 8; i++) { // gai máu trồi quanh người
            double g = Math.PI * i / 4;
            Location chan = goc.clone().add(Math.cos(g) * 2.6, 0.1, Math.sin(g) * 2.6);
            Khoi.gai(plugin, chan, 0.5, 3, 1.8, 0.2f, Material.REDSTONE_BLOCK, Color.fromRGB(255, 0, 25), 22);
        }
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || t > 24) {
                    cancel();
                    return;
                }
                Location l = p.getLocation();
                for (int i = 0; i < 4; i++) {
                    double g = t * 0.45 + i * Math.PI / 2, r = 1.8 - t * 0.05;
                    for (int k = 0; k < 5; k++)
                        w.spawnParticle(Particle.DUST, l.clone().add(Math.cos(g - k * 0.15) * r, t * 0.18 - k * 0.1,
                                Math.sin(g - k * 0.15) * r), 2, 0.05, 0.05, 0.05, 0, i % 2 == 0 ? DO : DEN);
                }
                w.spawnParticle(Particle.DUST, l.clone().add(0, t * 0.3, 0), 25, 0.35, 0.4, 0.35, 0, MAU);
                w.spawnParticle(Particle.FLAME, l, 20, 0.6, 0.1, 0.6, 0.12);
                w.spawnParticle(Particle.ELECTRIC_SPARK, l.clone().add(0, 1, 0), 20, 0.6, 1, 0.6, 0.5);
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** Hào quang khi đang thức tỉnh. */
    static void haoQuang(Player p, int t) {
        if (t % 6 == 0) {
            Location a_ = p.getLocation().add(Vfx.ngau(0.9), 0.1, Vfx.ngau(0.9));
            Hinh.noi(Hinh.pl(), a_, a_.clone().add(0, 2.2, 0), Hinh.SET_3D, 0.8f, 4);
        }
        World w = p.getWorld();
        Location l = p.getLocation();
        for (int i = 0; i < 14; i++) { // lửa khí đỏ bốc lên quanh người
            double g = Vfx.ngau(Math.PI), r = 0.5 + Math.abs(Vfx.ngau(0.35));
            Location chan = l.clone().add(Math.cos(g) * r, Math.abs(Vfx.ngau(0.5)), Math.sin(g) * r);
            Vfx.duong(chan, chan.clone().add(0, 0.5 + Math.abs(Vfx.ngau(1.2)), 0), 0.22, i % 4 == 0 ? MAU : DO);
        }
        Vfx.tranDo(l.clone().add(0, 0.08, 0), 1.9, t * 0.09, 5, DO, DEN);
        Vfx.vong(l.clone().add(0, 1, 0), new Vector(Math.sin(t * 0.12), 0.7, Math.cos(t * 0.12)), 1.25, t * 0.3, MAU);
        if (t % 8 == 0)
            Vfx.set(l.clone().add(0, 1.2, 0), l.clone().add(Vfx.ngau(2), Vfx.ngau(2) + 1, Vfx.ngau(2)), 0.4,
                    Vfx.mau(5, 0, 0, 1.4f), DO);
        w.spawnParticle(Particle.DUST, l.clone().add(0, 1, 0), 14, 0.45, 0.7, 0.45, 0, DO);
        w.spawnParticle(Particle.DUST, l.clone().add(0, 1, 0), 6, 0.55, 0.8, 0.55, 0, DEN);
        w.spawnParticle(Particle.FLAME, l.clone().add(0, 0.1, 0), 6, 0.35, 0.05, 0.35, 0.03);
        w.spawnParticle(Particle.ELECTRIC_SPARK, l.clone().add(0, 1, 0), 8, 0.6, 0.9, 0.6, 0.15);
        for (int i = 0; i < 3; i++) {
            double g = t * 0.3 + i * Math.PI * 2 / 3;
            w.spawnParticle(Particle.DUST, l.clone().add(Math.cos(g), (t % 40) / 18.0, Math.sin(g)),
                    3, 0.04, 0.04, 0.04, 0, VANG);
        }
    }

    /** Tia chớp gãy khúc đen - đỏ. */
    private static void tiaChop(Location tam, double dai) {
        Vector huong = new Vector(ngau(1), ngau(0.8), ngau(1));
        if (huong.lengthSquared() < 0.01) huong = new Vector(1, 0, 0);
        huong.normalize().multiply(dai / 5);
        Location truoc = tam.clone();
        for (int doan = 0; doan < 5; doan++) {
            Location sau = truoc.clone().add(huong).add(ngau(0.4), ngau(0.4), ngau(0.4));
            Vector buoc = sau.toVector().subtract(truoc.toVector()).multiply(1.0 / 5);
            Location l = truoc.clone();
            for (int k = 0; k < 5; k++) {
                l.add(buoc);
                l.getWorld().spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, DEN);
                l.getWorld().spawnParticle(Particle.DUST, l, 1, 0.07, 0.07, 0.07, 0, DO);
            }
            truoc = sau;
        }
    }

    private static final Particle.DustOptions LOI = Vfx.mau(5, 0, 0, 0.72f);
    private static final Particle.DustOptions VIEN = Vfx.mau(255, 10, 30, 0.58f);

    private static final Color DO_VIEN = Color.fromRGB(255, 0, 25);

    /** Vệt nắm đấm lao từ vai tới điểm chạm, đổi tay theo từng đoạn. */
    static void nam(Plugin plugin, Player p, Location cham, int doan) {
        Vector h = p.getLocation().getDirection().setY(0);
        if (h.lengthSquared() < 0.01) h = new Vector(0, 0, 1);
        h.normalize();
        double ben = doan % 2 == 0 ? -0.5 : 0.5;
        Location vai = p.getLocation().add(-h.getZ() * ben, 1.3, h.getX() * ben);
        for (int i = 0; i < 3; i++)
            Khoi.tia(plugin, vai.clone().add(Vfx.ngau(0.2), Vfx.ngau(0.2), Vfx.ngau(0.2)), cham, 0.07f,
                    i == 0 ? Material.BLACK_CONCRETE : Material.REDSTONE_BLOCK, DO_VIEN, 5);
    }

    /** Bốn đoạn Hắc Thiểm, mỗi đoạn một hình riêng: nổ gai, chém chữ X, cột giáng, đại bùng nổ. */
    static void hacThiem(Plugin plugin, Location tam, int doan) {
        Hinh.va(plugin, tam, Hinh.CHOP_VANG, Hinh.VONG_3D, doan >= 3 ? Hinh.NUT_3D : 0, 1.5f + doan);
        World w = tam.getWorld();
        Material den = Material.BLACK_CONCRETE, doDam = Material.REDSTONE_BLOCK;
        Vector nhin = new Vector(Vfx.ngau(0.4), 0.15, 1);
        Location chan = tam.clone().add(0, -0.9, 0);
        Khoi.no(plugin, tam, 0.9 + doan * 0.5, 0.1f + doan * 0.03f, 6 + doan * 4, den, DO_VIEN, 7 + doan);
        switch (doan) {
            case 1 -> Khoi.vong(plugin, chan, Vfx.LEN, 0.2, 2, 0.14f, doDam, DO_VIEN, 9);
            case 2 -> {
                for (int i = -1; i <= 1; i += 2)
                    Khoi.set(plugin, tam.clone().add(-2, 1.8 * i, Vfx.ngau(1)), tam.clone().add(2, -1.8 * i, Vfx.ngau(1)),
                            0.18f, den, Material.RED_STAINED_GLASS, DO_VIEN, 9);
                Khoi.vong(plugin, tam, nhin, 0.3, 2.4, 0.14f, doDam, DO_VIEN, 10);
            }
            case 3 -> {
                Khoi.set(plugin, tam.clone().add(0, 8, 0), chan, 0.35f, den, Material.RED_STAINED_GLASS, DO_VIEN, 11);
                Khoi.gai(plugin, chan, 2.2, 10, 2.2, 0.35f, den, DO_VIEN, 16);
                Khoi.vong(plugin, chan, Vfx.LEN, 0.5, 5, 0.25f, doDam, DO_VIEN, 12);
            }
            default -> {
                for (int i = 0; i < 9; i++) {
                    double g = Math.PI * 2 * i / 9;
                    Khoi.set(plugin, tam, tam.clone().add(Math.cos(g) * 6, Vfx.ngau(2.5) + 1, Math.sin(g) * 6),
                            0.22f, den, Material.RED_STAINED_GLASS, DO_VIEN, 14);
                }
                Khoi.vong(plugin, chan, Vfx.LEN, 0.5, 8, 0.35f, doDam, DO_VIEN, 16);
                Khoi.vong(plugin, tam, nhin, 0.5, 5, 0.3f, den, DO_VIEN, 14);
                Khoi.gai(plugin, chan, 3.5, 16, 3, 0.45f, den, DO_VIEN, 22);
                w.spawnParticle(Particle.EXPLOSION_EMITTER, tam, 2, 0.5, 0.3, 0.5);
                w.spawnParticle(Particle.SONIC_BOOM, tam, 2, 0.4, 0.4, 0.4);
                w.playSound(tam, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.5f);
            }
        }
        w.spawnParticle(Particle.ELECTRIC_SPARK, tam, 12 * doan, 0.2, 0.2, 0.2, 0.6);
        w.spawnParticle(Particle.CRIT, tam, 20 * doan, 0.2, 0.2, 0.2, 0.6);
        Hinh.vo(plugin, tam, Hinh.MAU_3D, 6 + doan * 5, 1.2 + doan * 0.7, 0.35f + doan * 0.08f);
        Hinh.no(plugin, tam, Hinh.TIM_3D, Hinh.doiMat(nhin), 0.4f, 0.8f + doan * 0.4f, 5);
        Hinh.no(plugin, tam, Hinh.VUOT_SANG, Hinh.doiMat(nhin), 0.25f, 1.8f + doan * 0.2f, 6);
        w.playSound(tam, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.4f, 1.8f - doan * 0.3f);
        w.playSound(tam, Sound.ENTITY_PLAYER_ATTACK_CRIT, 2f, 0.5f);
    }

    /** Bá khí lúc thức tỉnh: cầu xung lực, sét đen đỏ phóng quanh, cổng máu dưới chân. */
    static void baKhi(Plugin plugin, Player p) {
        Hinh.chay(Hinh.pl(), 24, k -> {
            if (!p.isOnline()) return false;
            Location giua = p.getLocation().add(0, 1, 0);
            double g = Vfx.ngau(Math.PI), r = 1 + k * 0.35;
            Hinh.noi(Hinh.pl(), giua, giua.clone().add(Math.cos(g) * r, Vfx.ngau(2.5), Math.sin(g) * r), Hinh.SET_3D, 2f, 3);
            if (k % 6 == 0) Hinh.no(Hinh.pl(), giua, Hinh.CONG_DO, Hinh.doiMat(p.getLocation().getDirection()), 0.5f, 6f, 8);
            return true;
        }, () -> {});
        Vfx.chay(plugin, 1, 24, t -> {
            if (!p.isOnline()) return;
            Location l = p.getLocation(), giua = l.clone().add(0, 1, 0);
            double r = 0.5 + t * 0.42;
            Vfx.cau(giua, r, t * 0.2, 130, t % 3 == 0 ? VIEN : MAU);
            Vfx.tranDo(l.clone().add(0, 0.1, 0), Math.min(5, r), t * 0.15, 5, DO, DEN);
            Vfx.cong(l.clone().add(0, 0.2, 0), Vfx.LEN, 2.5, t * 0.4, MAU, DEN);
            for (int i = 0; i < 5; i++) {
                double g = Vfx.ngau(Math.PI);
                Vfx.set(giua, giua.clone().add(Math.cos(g) * r, Vfx.ngau(2.5), Math.sin(g) * r), 0.6, LOI, VIEN);
            }
        });
    }

    static void nhipTim(Player p, int t) {
        if (t % 10 == 0) {
            Hinh.no(Hinh.pl(), p.getLocation().add(0, 3, 0), Hinh.TIM_3D, Hinh.doiMat(p.getLocation().getDirection()), 1.6f, 0.9f, 5);
            Hinh.tran(Hinh.pl(), p.getLocation(), Hinh.TRAN_3D, 4.5f, 10);
        }
        World w = p.getWorld();
        Location l = p.getLocation().add(0, 1, 0);
        if (t % 10 == 0) { // trái tim đập trước ngực
            for (double a = 0; a < Math.PI * 2; a += 0.12) {
                double x = 16 * Math.pow(Math.sin(a), 3);
                double y = 13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a);
                Vector ngang = p.getLocation().getDirection().setY(0);
                if (ngang.lengthSquared() < 0.01) ngang = new Vector(0, 0, 1);
                ngang = new Vector(-ngang.getZ(), 0, ngang.getX()).normalize();
                w.spawnParticle(Particle.DUST, l.clone().add(ngang.multiply(x * 0.07)).add(0, y * 0.07 + 1.4, 0),
                        1, 0, 0, 0, 0, DO);
            }
            vong(p.getLocation().add(0, 0.2, 0), 1.6, DO);
            w.playSound(l, Sound.ENTITY_WARDEN_HEARTBEAT, 1.5f, 1.3f);
        }
        Vfx.xoanOc(p.getLocation(), 1.1, 2.3, t * 0.2, 2, DO);
        Vfx.vong(p.getLocation().add(0, 0.15, 0), Vfx.LEN, 0.4 + (t % 10) * 0.28, 0, MAU);
        Vfx.tranDo(p.getLocation().add(0, 0.1, 0), 2.4, t * 0.08, 6, DO, MAU);
        if (t % 6 == 0) Vfx.cong(p.getLocation().add(0, 3.6, 0), Vfx.LEN, 1.1, t * 0.2, DO, TRANG);
        w.spawnParticle(Particle.HEART, l, 2, 0.6, 0.7, 0.6);
        w.spawnParticle(Particle.DUST, l, 12, 0.5, 0.8, 0.5, 0, MAU);
        w.spawnParticle(Particle.HAPPY_VILLAGER, l, 5, 0.5, 0.8, 0.5);
    }

    static void tuLuc(Player p, int t) {
        Location nam_ = p.getEyeLocation().add(p.getEyeLocation().getDirection()).add(0, -0.4, 0);
        Hinh.no(Hinh.pl(), nam_, Hinh.VONG_3D, Hinh.doiMat(p.getEyeLocation().getDirection()), 2f, 0.2f, 6);
        Location tay = p.getEyeLocation().add(p.getLocation().getDirection().multiply(0.9)).add(0, -0.4, 0);
        for (int i = 0; i < 10; i++) {
            Vector v = new Vector(ngau(1), ngau(1), ngau(1));
            p.getWorld().spawnParticle(Particle.DUST, tay.clone().add(v), 1, 0, 0, 0, 0, i % 2 == 0 ? VANG : TRANG);
        }
        p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, tay, 6, 0.2, 0.2, 0.2, 0.2);
        Vector h = p.getLocation().getDirection().normalize();
        for (int i = 0; i < 3; i++) // ba cổng xếp dọc cánh tay
            Vfx.cong(tay.clone().add(h.clone().multiply(0.8 + i * 0.9)), h, 0.5 + i * 0.35,
                    t * (i % 2 == 0 ? 0.3 : -0.3), VANG, TRANG);
        Vfx.tranDo(p.getLocation().add(0, 0.1, 0), 2.6, t * 0.12, 8, VANG, TRANG);
    }

    /** Khoảnh khắc tung đấm: chớp trắng, vạch tốc độ, vòng nén khí và cột mây bị xé. */
    static void nghiemTuc(Plugin plugin, Location mat, Vector huong, int tamXa, double he) {
        { // nắm đấm khổng lồ, chạy cùng hiệu ứng hạt cũ
        World w = mat.getWorld();
        Vector h = huong.clone().normalize();
        Location dau = mat.clone().add(h.clone().multiply(1.8));
        var q = Hinh.quay(h, Hinh.vuongGoc(h));
        var doi = Hinh.doiMat(h);
        Hinh.no(plugin, dau, Hinh.CHOP_VANG, doi, 0.5f, (float) (9 * he), 5);
        Hinh.no(plugin, dau, Hinh.VONG_3D, doi, 6f, 0.3f, 4); // không khí bị hút vào
        float co = (float) (3.2 * he);
        var nam = Hinh.tao(mat.clone().subtract(h), Hinh.NAM_3D, q, 0.5f);
        var bong = Hinh.tao(mat.clone().subtract(h), Hinh.CAT_NHO, q, 0.5f); // sóng xé gió trước nắm đấm
        Location vt = mat.clone().add(h);
        double buoc = tamXa / 10.0;
        Hinh.chay(plugin, 12, t -> {
            if (t == 1) {
                Hinh.doi(nam, q, co, co, co, 4);
                Hinh.doi(bong, q, co * 2.6f, co * 2.6f, co * 2.6f, 5);
            }
            if (t < 2) return true;
            vt.add(h.clone().multiply(buoc));
            Hinh.toi(nam, vt, 1);
            Hinh.toi(bong, vt.clone().add(h.clone().multiply(co * 0.6)), 1);
            float r = (float) ((3 + t * 0.9) * he);
            Hinh.no(plugin, vt.clone(), Hinh.VONG_3D, doi, r * 0.3f, r * 1.4f, 8);
            for (int i = 0; i < 4; i++) { // vạch tốc độ
                Location a = vt.clone().add(Vfx.ngau(2.5 * he), Vfx.ngau(2 * he), Vfx.ngau(2.5 * he));
                var vach = Hinh.tao(a, Hinh.CHOP_VANG, q, 0.15f, 4f, 0.15f);
                Hinh.bo(plugin, vach, 4);
            }
            var dat = w.rayTraceBlocks(vt, new Vector(0, -1, 0), 6, org.bukkit.FluidCollisionMode.NEVER, true);
            if (dat != null) {
                Location s = dat.getHitPosition().toLocation(w).add(0, 0.05, 0);
                var nut = Hinh.tao(s, Hinh.NUT_3D, new org.joml.Quaternionf().rotationY((float) Vfx.ngau(3)), (float) (5 * he));
                Hinh.bo(plugin, nut, 50);
            }
            return true;
        }, () -> {
            nam.remove();
            bong.remove();
            Location cuoi = mat.clone().add(h.clone().multiply(tamXa));
            Hinh.va(plugin, cuoi, Hinh.CHOP_VANG, Hinh.VONG_3D, Hinh.NUT_3D, (float) (10 * he));
            for (int i = 0; i < 6; i++)
                Hinh.no(plugin, cuoi.clone().add(Vfx.ngau(4 * he), Vfx.ngau(3 * he), Vfx.ngau(4 * he)), Hinh.CHOP_VANG,
                        Hinh.doiMat(new Vector(Vfx.ngau(1), 0, Vfx.ngau(1) + 0.01)), 0.5f, (float) (5 * he), 6 + i);
            w.playSound(cuoi, Sound.ENTITY_GENERIC_EXPLODE, 4f, 0.5f);
        });
        }
        World w = mat.getWorld();
        Location dau = mat.clone().add(huong.clone().multiply(1.5));
        w.spawnParticle(Particle.EXPLOSION_EMITTER, dau, 3, 0.5, 0.5, 0.5);
        w.spawnParticle(Particle.END_ROD, dau, 220, 0.2, 0.2, 0.2, 0.8);
        Vfx.chay(plugin, 1, 16, t -> {
            for (int i = 0; i < 22; i++) { // vạch tốc độ
                Location a = mat.clone().add(huong.clone().multiply(Math.abs(Vfx.ngau(tamXa))))
                        .add(Vfx.ngau(3 * he), Vfx.ngau(3 * he), Vfx.ngau(3 * he));
                Vfx.duong(a, a.clone().add(huong.clone().multiply(3)), 0.35, TRANG);
            }
            for (int k = 1; k <= 4; k++) { // vòng nén khí giãn dần dọc đường đấm
                Location o = mat.clone().add(huong.clone().multiply(tamXa * k / 5.0));
                Vfx.vong(o, huong, (1 + t * 0.45) * he * (0.6 + k * 0.2), t * 0.2, k % 2 == 0 ? VANG : TRANG);
                if (t == k * 2) w.spawnParticle(Particle.SONIC_BOOM, o, 2, 0.5, 0.5, 0.5);
            }
            if (t < 6) Vfx.cong(mat.clone().add(huong.clone().multiply(2)), huong, 2.2 * he + t * 0.3, t * 0.6, VANG, TRANG);
        });
        // cú nổ cuối đường đấm
        Vfx.chay(plugin, tamXa / 2 + 1, 2, t -> {
            if (t == 0) return;
            Location cuoi = mat.clone().add(huong.clone().multiply(tamXa));
            w.spawnParticle(Particle.EXPLOSION_EMITTER, cuoi, 8, 3 * he, 3 * he, 3 * he);
            w.spawnParticle(Particle.CLOUD, cuoi, 300, 1, 1, 1, 0.8);
            w.playSound(cuoi, Sound.ENTITY_GENERIC_EXPLODE, 4f, 0.5f);
            Vfx.chay(plugin, 1, 10, i -> Vfx.cau(cuoi, 1 + i * he, i * 0.3, 160, i % 2 == 0 ? VANG : TRANG));
        });
    }

    /** Một lát cắt của sóng đấm: vòng vuông góc với hướng đấm. */
    static void latSongDam(Location tam, Vector huong, double r) {
        Vector a = huong.clone().crossProduct(new Vector(0, 1, 0));
        if (a.lengthSquared() < 0.01) a = new Vector(1, 0, 0);
        a.normalize();
        Vector b = huong.clone().crossProduct(a).normalize();
        World w = tam.getWorld();
        for (int i = 0; i < 36; i++) {
            double g = Math.PI * i / 18;
            Location l = tam.clone().add(a.clone().multiply(Math.cos(g) * r)).add(b.clone().multiply(Math.sin(g) * r));
            w.spawnParticle(Particle.DUST, l, 2, 0.15, 0.15, 0.15, 0, i % 3 == 0 ? VANG : TRANG);
            if (i % 3 == 0) w.spawnParticle(Particle.CLOUD, l, 2, 0.2, 0.2, 0.2, 0.1);
        }
        w.spawnParticle(Particle.EXPLOSION, tam, 3, r / 2, r / 2, r / 2);
        w.spawnParticle(Particle.FIREWORK, tam, 30, r / 2, r / 2, r / 2, 0.2);
        w.spawnParticle(Particle.LARGE_SMOKE, tam, 20, r / 2, r / 2, r / 2, 0.08);
    }

    /** Vòm cầu của Kẻ Săn Mồi (vẽ lại liên tục). */
    static void vom(Location tam, double r, int t) {
        if (t % 16 == 0) {
            Hinh.tran(Hinh.pl(), tam, Hinh.TRAN_3D, (float) (r * 1.8), 18);
            Hinh.no(Hinh.pl(), tam.clone().add(0, r * 0.75, 0), Hinh.CONG_DO, Hinh.nam(t * 0.05), (float) (r * 0.6), (float) (r * 0.7), 14);
        }
        World w = tam.getWorld();
        Vfx.tranDo(tam.clone().add(0, 0.2, 0), r * 0.75, t * 0.04, 5, DO, DEN);
        Vfx.cong(tam.clone().add(0, r * 0.7, 0), Vfx.LEN, r * 0.3, t * 0.12, MAU, DEN);
        for (int i = 0; i < 6; i++) { // kinh tuyến xoay
            double g = t * 0.03 + i * Math.PI / 3;
            for (double a = 0; a < Math.PI; a += 0.12)
                Vfx.bui(tam.clone().add(Math.cos(a) * r * Math.cos(g), Math.sin(a) * r, Math.cos(a) * r * Math.sin(g)), MAU);
        }
        if (t % 20 == 0) {
            double g = Vfx.ngau(Math.PI);
            Vfx.set(tam.clone().add(0, r * 0.7, 0), tam.clone().add(Math.cos(g) * r * 0.8, 0.2, Math.sin(g) * r * 0.8),
                    0.8, DEN, DO);
        }
        for (int tang = 0; tang <= 8; tang++) {
            double phi = Math.PI / 2 * tang / 8, rr = Math.cos(phi) * r, y = Math.sin(phi) * r;
            int n = (int) Math.max(6, rr * 5);
            for (int i = 0; i < n; i++) {
                double g = Math.PI * 2 * i / n + t * 0.02 * (tang % 2 == 0 ? 1 : -1);
                w.spawnParticle(Particle.DUST, tam.clone().add(Math.cos(g) * rr, y + 0.1, Math.sin(g) * rr),
                        1, 0, 0, 0, 0, tang % 3 == 0 ? DO : DEN);
            }
        }
        vong(tam.clone().add(0, 0.15, 0), r, MAU);
        vong(tam.clone().add(0, 0.15, 0), r * (0.2 + (t % 30) / 40.0), DO);
        w.spawnParticle(Particle.SMOKE, tam.clone().add(0, 0.3, 0), 60, r / 2, 0.1, r / 2, 0.01);
        w.spawnParticle(Particle.CRIMSON_SPORE, tam.clone().add(0, 2, 0), 80, r / 2, 1.5, r / 2);
        w.spawnParticle(Particle.SOUL_FIRE_FLAME, tam.clone().add(0, 0.2, 0), 15, r / 2, 0.05, r / 2, 0.02);
    }

    static void batTu(Player p) {
        Hinh.no(Hinh.pl(), p.getLocation().add(0, 0.1, 0), Hinh.TRAN_VANG, Hinh.nam(System.currentTimeMillis() / 400.0), 3.5f, 4f, 5);
        Location l = p.getLocation().add(0, 1, 0);
        for (int i = 0; i < 6; i++) { // hào quang khối vàng xoay trên đầu
            double g = System.currentTimeMillis() / 300.0 + Math.PI * i / 3;
            var khoi = Hinh.tao(l.clone().add(Math.cos(g) * 0.7, 1.35, Math.sin(g) * 0.7), Hinh.VONG_3D, Hinh.nam(g), 0.12f);
            Hinh.bo(Hinh.pl(), khoi, 5);
        }
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, l, 120, 0.4, 0.8, 0.4, 0.5);
        Vfx.cau(l, 1.4, System.currentTimeMillis() / 150.0, 90, VANG);
        Vfx.tranDo(p.getLocation().add(0, 0.1, 0), 2, System.currentTimeMillis() / 300.0, 6, VANG, TRANG);
        for (double y = 0; y <= 2; y += 0.4) vong(p.getLocation().add(0, y, 0), 1.1, VANG);
    }
}
