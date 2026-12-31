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

    static final Particle.DustOptions DO = new Particle.DustOptions(Color.fromRGB(255, 30, 45), 1.6f);
    static final Particle.DustOptions MAU = new Particle.DustOptions(Color.fromRGB(140, 0, 10), 2.2f);
    static final Particle.DustOptions DEN = new Particle.DustOptions(Color.fromRGB(10, 0, 5), 2.0f);
    static final Particle.DustOptions VANG = new Particle.DustOptions(Color.fromRGB(255, 200, 40), 1.4f);
    static final Particle.DustOptions TRANG = new Particle.DustOptions(Color.fromRGB(255, 245, 235), 1.8f);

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
        World w = p.getWorld();
        Location goc = p.getLocation();
        w.spawnParticle(Particle.EXPLOSION_EMITTER, goc.clone().add(0, 1, 0), 1);
        w.spawnParticle(Particle.FIREWORK, goc.clone().add(0, 1, 0), 150, 0.3, 0.6, 0.3, 0.4);
        w.spawnParticle(Particle.LAVA, goc, 40, 1, 0.2, 1);
        songXungLuc(plugin, goc, 9);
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
        World w = p.getWorld();
        Location l = p.getLocation();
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

    /** Đoạn Hắc Thiểm thứ 1-4, càng về sau càng lớn. */
    static void hacThiem(Plugin plugin, Location tam, int doan) {
        World w = tam.getWorld();
        for (int i = 0; i < 4 + doan * 3; i++) tiaChop(tam, 1.5 + doan);
        w.spawnParticle(Particle.DUST, tam, 40 * doan, 0.3 * doan, 0.3 * doan, 0.3 * doan, 0, DEN);
        w.spawnParticle(Particle.CRIT, tam, 40 * doan, 0.2, 0.2, 0.2, 0.5 + doan * 0.2);
        w.spawnParticle(Particle.SQUID_INK, tam, 12 * doan, 0.2, 0.2, 0.2, 0.12 * doan);
        w.playSound(tam, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1f, 1.7f - doan * 0.25f);
        w.playSound(tam, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.5f, 0.6f);
        if (doan <= 2) { // trụ ép xuống
            for (double y = 3.5; y >= 0; y -= 0.35)
                vong(tam.clone().add(0, y - 0.8, 0), 0.6 + doan * 0.3, y % 0.7 < 0.35 ? DEN : DO);
        }
        if (doan == 3) {
            w.spawnParticle(Particle.EXPLOSION, tam, 6, 1.5, 0.5, 1.5);
            songXungLuc(plugin, tam.clone().add(0, -1, 0), 6);
        }
        if (doan == 4) {
            w.spawnParticle(Particle.EXPLOSION_EMITTER, tam, 3, 0.8, 0.5, 0.8);
            w.spawnParticle(Particle.SONIC_BOOM, tam, 3, 0.5, 0.5, 0.5);
            w.spawnParticle(Particle.FIREWORK, tam, 200, 0.2, 0.2, 0.2, 0.6);
            w.spawnParticle(Particle.FLAME, tam, 120, 0.2, 0.2, 0.2, 0.45);
            songXungLuc(plugin, tam.clone().add(0, -1, 0), 10);
            w.playSound(tam, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.6f);
        }
    }

    static void nhipTim(Player p, int t) {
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
        w.spawnParticle(Particle.HEART, l, 2, 0.6, 0.7, 0.6);
        w.spawnParticle(Particle.DUST, l, 12, 0.5, 0.8, 0.5, 0, MAU);
        w.spawnParticle(Particle.HAPPY_VILLAGER, l, 5, 0.5, 0.8, 0.5);
    }

    static void tuLuc(Player p, int t) {
        Location tay = p.getEyeLocation().add(p.getLocation().getDirection().multiply(0.9)).add(0, -0.4, 0);
        for (int i = 0; i < 10; i++) {
            Vector v = new Vector(ngau(1), ngau(1), ngau(1));
            p.getWorld().spawnParticle(Particle.DUST, tay.clone().add(v), 1, 0, 0, 0, 0, i % 2 == 0 ? VANG : TRANG);
        }
        p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, tay, 6, 0.2, 0.2, 0.2, 0.2);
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
        World w = tam.getWorld();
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
        Location l = p.getLocation().add(0, 1, 0);
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, l, 120, 0.4, 0.8, 0.4, 0.5);
        for (double y = 0; y <= 2; y += 0.4) vong(p.getLocation().add(0, y, 0), 1.1, VANG);
    }
}
