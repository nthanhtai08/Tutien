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
        return new Particle.DustOptions(Color.fromRGB(r, g, b), Math.min(co, 0.85f));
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
        Vector[] t = truc(n);
        int sl = so(r * 11);
        for (int i = 0; i < sl; i++) bui(diem(tam, t, pha + Math.PI * 2 * i / sl, r), m);
    }

    /** Trận đồ: hai vòng ngoài, ngôi sao xoay, vòng trong xoay ngược và các ký tự quanh viền. */
    static void tranDo(Location tam, double r, double pha, int canh, Particle.DustOptions a, Particle.DustOptions b) {
        Vector[] t = truc(LEN);
        vong(tam, LEN, r, pha, a);
        vong(tam, LEN, r * 0.86, -pha, b);
        vong(tam, LEN, r * 0.4, -pha * 1.7, a);
        for (int i = 0; i < canh; i++) {
            Location tu = diem(tam, t, pha + Math.PI * 2 * i / canh, r * 0.86);
            Location den = diem(tam, t, pha + Math.PI * 2 * (i + 2) / canh, r * 0.86);
            duong(tu, den, 0.4 / Math.max(0.4, MAT_DO), b);
            Location ky = diem(tam, t, -pha + Math.PI * 2 * (i + 0.5) / canh, r * 0.93);
            tam.getWorld().spawnParticle(Particle.ENCHANT, ky, 6, 0.1, 0.1, 0.1, 0.2);
            tam.getWorld().spawnParticle(Particle.END_ROD, ky, 1, 0, 0, 0, 0);
        }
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
        Vector[] t = truc(n);
        vong(tam, n, r, pha, vien);
        vong(tam, n, r * 1.12, -pha * 0.6, xoay);
        for (int nhanh = 0; nhanh < 5; nhanh++)
            for (int k = 0; k < so(12); k++) {
                double ti = k / (double) so(12);
                bui(diem(tam, t, pha * 2 + nhanh * Math.PI * 2 / 5 + ti * 3.4, r * (1 - ti)), ti < 0.5 ? vien : xoay);
            }
        tam.getWorld().spawnParticle(Particle.REVERSE_PORTAL, tam, so(14), r / 4, r / 4, r / 4, 0.06);
    }

    /** Tia chớp gãy khúc có nhánh: lõi đậm, viền màu. */
    static void set(Location tu, Location den, double lech, Particle.DustOptions loi, Particle.DustOptions vien) {
        Location truoc = tu.clone();
        Vector buoc = den.toVector().subtract(tu.toVector()).multiply(1.0 / 6);
        for (int i = 1; i <= 6; i++) {
            Location sau = tu.clone().add(buoc.clone().multiply(i));
            if (i < 6) sau.add(ngau(lech), ngau(lech), ngau(lech));
            duong(truoc, sau, 0.18, loi);
            duong(truoc.clone().add(ngau(0.12), ngau(0.12), ngau(0.12)), sau, 0.3, vien);
            if (i % 2 == 0 && i < 6)
                duong(sau, sau.clone().add(ngau(lech * 2), ngau(lech * 2), ngau(lech * 2)), 0.25, vien);
            truoc = sau;
        }
    }

    static void cau(Location tam, double r, double pha, int sl, Particle.DustOptions m) {
        int n = so(sl);
        for (int i = 0; i < n; i++) {
            double y = 1 - 2 * (i + 0.5) / n, vr = Math.sqrt(1 - y * y), g = i * 2.39996 + pha;
            bui(tam.clone().add(Math.cos(g) * vr * r, y * r, Math.sin(g) * vr * r), m);
        }
    }

    static void xoanOc(Location goc, double r, double cao, double pha, int nhanh, Particle.DustOptions m) {
        for (int i = 0; i < nhanh; i++)
            for (int k = 0; k < so(18); k++) {
                double ti = k / (double) so(18), g = pha + i * Math.PI * 2 / nhanh + ti * 5;
                bui(goc.clone().add(Math.cos(g) * r * (1 - ti * 0.4), ti * cao, Math.sin(g) * r * (1 - ti * 0.4)), m);
            }
    }
}
