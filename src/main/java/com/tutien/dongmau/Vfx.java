package com.tutien.dongmau;

import org.bukkit.*;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntConsumer;

/** Bộ hình hạt dùng chung cho mọi dòng máu: cổng xoáy, trận đồ, tia chớp, cầu, xoắn ốc. */
final class Vfx {
    private Vfx() {}

    /** Giảm xuống (ví dụ 0.5) nếu máy người chơi hoặc server bị giật. */
    static final double MAT_DO = 1.0;

    static Particle.DustOptions mau(int r, int g, int b, float co) {
        return new Particle.DustOptions(Color.fromRGB(r, g, b), co);
    }

    static double ngau(double r) {
        return ThreadLocalRandom.current().nextDouble(-r, r);
    }

    private static int so(double n) {
        return (int) Math.max(8, n * MAT_DO);
    }

    static void bui(Location l, Particle.DustOptions m) {
        l.getWorld().spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, m);
    }

    static void chay(Plugin plugin, int chuKy, int lan, IntConsumer ve) {
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (t >= lan) {
                    cancel();
                    return;
                }
                ve.accept(t++);
            }
        }.runTaskTimer(plugin, 0L, chuKy);
    }

    /** Hai trục vuông góc nằm trong mặt phẳng có pháp tuyến n. */
    private static Vector[] truc(Vector n) {
        Vector h = n.clone().normalize();
        Vector u = h.clone().crossProduct(new Vector(0, 1, 0));
        if (u.lengthSquared() < 0.001) u = new Vector(1, 0, 0);
        u.normalize();
        return new Vector[]{u, h.clone().crossProduct(u).normalize()};
    }

    private static Location diem(Location tam, Vector[] t, double goc, double r) {
        return tam.clone().add(t[0].clone().multiply(Math.cos(goc) * r)).add(t[1].clone().multiply(Math.sin(goc) * r));
    }

    static final Vector LEN = new Vector(0, 1, 0);

    static void vong(Location tam, Vector n, double r, double pha, Particle.DustOptions m) {
        float co = (float) (r / 0.41);
        Anh.hien(tam, Anh.vong(m.getColor()), Anh.mat(n, pha), co, co, 1, 3, false);
    }

    /** Trận đồ: hai vòng ngoài, ngôi sao xoay, vòng trong xoay ngược và các ký tự quanh viền. */
    static void tranDo(Location tam, double r, double pha, int canh, Particle.DustOptions a, Particle.DustOptions b) {
        float co = (float) (r * 2.08);
        Anh.hien(tam, Anh.tran(a.getColor()), Anh.mat(LEN, pha), co, co, 1, 3, false);
        tam.getWorld().spawnParticle(Particle.ENCHANT, tam, 8, r / 2, 0.1, r / 2, 0.2);
    }

    static void duong(Location tu, Location den, double buoc, Particle.DustOptions m) {
        Vector v = den.toVector().subtract(tu.toVector());
        double dai = v.length();
        if (dai < 0.01) return;
        v.multiply(1 / dai);
        for (double d = 0; d <= dai; d += buoc) bui(tu.clone().add(v.clone().multiply(d)), m);
    }

    /** Cổng không gian: viền kép, các nhánh xoáy cuốn vào tâm. */
    static void cong(Location tam, Vector n, double r, double pha, Particle.DustOptions vien, Particle.DustOptions xoay) {
        if (Anh.laBang(vien.getColor())) { // cổng băng: trận băng dựng đứng
            float co = (float) (r * 2.2);
            Anh.hien(tam, Anh.TRAN_BANG, Anh.mat(n, pha), co, co, 1, 3, false);
        } else { // texture cổng là elip nên kéo cao lên cho tròn
            Anh.hien(tam, Anh.laDo(vien.getColor()) ? Anh.CONG_DO : Anh.CONG_TIM, Anh.mat(n, 0),
                    (float) (r * 2.15), (float) (r * 5), 1, 3, false);
        }
    }

    /** Tia chớp gãy khúc có nhánh: lõi đậm, viền màu. */
    static void set(Location tu, Location den, double lech, Particle.DustOptions loi, Particle.DustOptions vien) {
        Anh.tiaSet(tu, den, Anh.set(vien.getColor()), 4);
    }

    static void cau(Location tam, double r, double pha, int sl, Particle.DustOptions m) {
        float co = (float) (r / 0.41);
        Anh.hien(tam, Anh.vong(m.getColor()), new org.joml.Quaternionf().rotationZ((float) pha), co, co, 1, 3, true);
    }

    static void xoanOc(Location goc, double r, double cao, double pha, int nhanh, Particle.DustOptions m) {
        for (int i = 0; i < nhanh; i++)
            for (int k = 0; k < so(18); k++) {
                double ti = k / (double) so(18), g = pha + i * Math.PI * 2 / nhanh + ti * 5;
                bui(goc.clone().add(Math.cos(g) * r * (1 - ti * 0.4), ti * cao, Math.sin(g) * r * (1 - ti * 0.4)), m);
            }
    }
}
