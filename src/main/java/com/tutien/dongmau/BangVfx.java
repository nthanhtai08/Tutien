package com.tutien.dongmau;

import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.function.IntConsumer;

/** Hiệu ứng hạt của huyết mạch Băng Giá. Chỉ là hình ảnh, không gây sát thương. */
final class BangVfx {
    private static final Particle.DustOptions NHAT = new Particle.DustOptions(Color.fromRGB(190, 240, 255), 1.1f);
    private static final Particle.DustOptions DAM = new Particle.DustOptions(Color.fromRGB(60, 150, 255), 1.5f);

    private BangVfx() {}

    /** Vệt xoắn quanh đường bay của Băng Tiễn; dạng càng cao càng nhiều sợi. */
    static void xoan(Location at, Vector huong, double d, int form) {
        Vector u = huong.clone().crossProduct(new Vector(0, 1, 0));
        if (u.lengthSquared() < 0.001) u = new Vector(1, 0, 0);
        u.normalize();
        Vector v = huong.clone().crossProduct(u).normalize();
        int soi = 2 + form / 2;
        for (int i = 0; i < soi; i++) {
            double a = d * 1.4 + i * Math.PI * 2 / soi;
            Vector o = u.clone().multiply(Math.cos(a) * 0.45).add(v.clone().multiply(Math.sin(a) * 0.45));
            dust(at.clone().add(o), i % 2 == 0 ? NHAT : DAM);
        }
    }

    /** Vòng sương lan dần từ chân người thi triển. */
    static void song(Plugin plugin, Player p, double banKinh, int form) {
        Location tam = p.getLocation().add(0, 0.2, 0);
        chay(plugin, p, 8, t -> {
            double r = banKinh * (t + 1) / 8.0;
            vong(tam, r, 0, NHAT);
            if (form >= 2) vong(tam.clone().add(0, 0.8, 0), r * 0.8, 0.2, DAM);
        });
    }

    /** Khiên băng: các mảnh quay quanh người trong suốt thời gian Băng Giáp. */
    static void khien(Plugin plugin, Player p, int giay, int form) {
        int manh = 3 + form;
        chay(plugin, p, giay * 10, t -> {
            for (int i = 0; i < manh; i++) {
                double a = t * 0.25 + i * Math.PI * 2 / manh;
                Location at = p.getLocation().add(Math.cos(a) * 0.9, 1 + Math.sin(t * 0.2 + i) * 0.4, Math.sin(a) * 0.9);
                dust(at, DAM);
                dust(at.add(0, 0.2, 0), NHAT);
            }
        });
    }

    /** Lĩnh vực tuyệt đối: trận đồ sáu cánh, viền xoay và tuyết rơi. */
    static void linhVuc(Plugin plugin, Player p, double banKinh, int form) {
        Location tam = p.getLocation().add(0, 0.15, 0);
        chay(plugin, p, 20, t -> {
            double r = banKinh * Math.min(1.0, (t + 1) / 8.0);
            double xoay = t * 0.08;
            vong(tam, r, xoay, DAM);
            for (int canh = 0; canh < 6; canh++) {
                double a = xoay + canh * Math.PI / 3;
                for (double d = 1; d <= r; d += 0.8)
                    dust(tam.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d), NHAT);
                if (form >= 1) // trụ băng mọc lên ở đầu mỗi cánh
                    dust(tam.clone().add(Math.cos(a) * r, t % 10 * 0.3, Math.sin(a) * r), NHAT);
            }
            tam.getWorld().spawnParticle(Particle.SNOWFLAKE, tam.clone().add(0, 3.5, 0),
                    15 + form * 8, r / 2, 0.3, r / 2, 0.01);
        });
    }

    /** Cột băng xoắn bay lên khi thức tỉnh hoặc tiến hóa. */
    static void thucTinh(Plugin plugin, Player p) {
        chay(plugin, p, 25, t -> {
            double y = t * 0.11;
            for (int i = 0; i < 3; i++) {
                double a = t * 0.5 + i * Math.PI * 2 / 3;
                Location at = p.getLocation().add(Math.cos(a) * 1.1, y, Math.sin(a) * 1.1);
                dust(at, i == 0 ? DAM : NHAT);
                p.getWorld().spawnParticle(Particle.END_ROD, at, 1, 0, 0, 0, 0);
            }
            if (t == 24) vong(p.getLocation().add(0, 2.7, 0), 1.6, 0, DAM);
        });
    }

    /** Băng Kích: gai băng đâm chéo vào mục tiêu. */
    static void kich(LivingEntity t) {
        Location tam = t.getLocation().add(0, 1, 0);
        for (double d = -0.6; d <= 0.6; d += 0.15) {
            dust(tam.clone().add(d, d, 0), NHAT);
            dust(tam.clone().add(0, -d, d), DAM);
        }
        t.getWorld().spawnParticle(Particle.SNOWFLAKE, tam, 12, 0.3, 0.4, 0.3, 0.08);
    }

    /** Hàn Thể: vòng băng ôm người khi chặn tê cóng hoặc giảm lửa. */
    static void hanThe(Player p) {
        vong(p.getLocation().add(0, 0.9, 0), 0.7, 0, NHAT);
    }

    /** Tuyết Hành: vệt tuyết dưới chân, ẩn khi người chơi đang tàng hình. */
    static void tuyetHanh(Player p) {
        if (p.isInvisible() || p.getGameMode() == GameMode.SPECTATOR) return;
        Location chan = p.getLocation().add(0, 0.1, 0);
        p.getWorld().spawnParticle(Particle.SNOWFLAKE, chan, 4, 0.25, 0.05, 0.25, 0.01);
        dust(chan, NHAT);
    }

    /** Cổng không gian: hai vòng xoáy ngược chiều, mặt cổng quay về hướng bắn. */
    static void cong(Plugin plugin, Location tam, Vector huong, int form) {
        Vector n = huong.clone().normalize();
        Vector u = n.clone().crossProduct(new Vector(0, 1, 0));
        if (u.lengthSquared() < 0.001) u = new Vector(1, 0, 0);
        u.normalize();
        Vector ngang = u, doc = n.clone().crossProduct(ngang).normalize();
        double r = 0.7 + form * 0.12;
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (t >= 9) {
                    cancel();
                    return;
                }
                double mo = Math.min(1.0, (t + 1) / 4.0) * r;
                for (int i = 0; i < 18; i++) {
                    double a = i * Math.PI * 2 / 18 + t * 0.3;
                    dust(tam.clone().add(ngang.clone().multiply(Math.cos(a) * mo))
                            .add(doc.clone().multiply(Math.sin(a) * mo)), DAM);
                    if (i % 2 == 0) {
                        double b = a - t * 0.6;
                        dust(tam.clone().add(ngang.clone().multiply(Math.cos(b) * mo * 0.55))
                                .add(doc.clone().multiply(Math.sin(b) * mo * 0.55)), NHAT);
                    }
                }
                tam.getWorld().spawnParticle(Particle.REVERSE_PORTAL, tam, 12, 0.2, 0.2, 0.2, 0.05);
                t++;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    private static void vong(Location tam, double r, double lech, Particle.DustOptions mau) {
        int n = (int) Math.max(16, r * 8);
        for (int i = 0; i < n; i++) {
            double a = lech + i * Math.PI * 2 / n;
            dust(tam.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r), mau);
        }
    }

    private static void dust(Location at, Particle.DustOptions mau) {
        at.getWorld().spawnParticle(Particle.DUST, at, 1, 0, 0, 0, 0, mau);
    }

    /** Chạy hiệu ứng mỗi 2 tick; dừng khi người chơi thoát, chết hoặc đổi thế giới. */
    private static void chay(Plugin plugin, Player p, int lan, IntConsumer ve) {
        var world = p.getWorld();
        new BukkitRunnable() {
            int t = 0;
            @Override
            public void run() {
                if (t >= lan || !p.isOnline() || p.isDead() || !p.getWorld().equals(world)) {
                    cancel();
                    return;
                }
                ve.accept(t++);
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }
}
