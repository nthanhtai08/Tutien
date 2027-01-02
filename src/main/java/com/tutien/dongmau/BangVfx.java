package com.tutien.dongmau;

import org.bukkit.Color;
import org.joml.Vector3f;
import org.joml.Quaternionf;
import org.bukkit.util.Transformation;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.Material;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.function.IntConsumer;

/** Hiệu ứng hạt của huyết mạch Băng Giá. Chỉ là hình ảnh, không gây sát thương. */
final class BangVfx {
    private static final Particle.DustOptions NHAT = new Particle.DustOptions(Color.fromRGB(190, 240, 255), 0.65f);
    private static final Particle.DustOptions DAM = new Particle.DustOptions(Color.fromRGB(60, 150, 255), 0.75f);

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

    private static void canhBang(Player p, Vector nhin, int form, int t) {
        Vector ngang = new Vector(-nhin.getZ(), 0, nhin.getX());
        Location lung = p.getLocation().add(0, 1.3, 0).subtract(nhin.clone().multiply(0.45));
        double vay = Math.sin(t * 0.4) * 0.25;
        for (int ben = -1; ben <= 1; ben += 2)
            for (int long_ = 0; long_ < 4 + form; long_++) {
                double dai = 2.4 - long_ * 0.25;
                Location dau = lung.clone().add(ngang.clone().multiply(ben * dai))
                        .add(0, 1.1 - long_ * 0.42 + vay, 0);
                Vfx.duong(lung, dau, 0.22, long_ % 2 == 0 ? NHAT : DAM);
            }
    }

    /** Lúc tụ và bắn Băng Tiễn: cổng lớn sau lưng, trận đồ dưới chân, hạt hút vào tay. */
    static void tuTien(Plugin plugin, Player p, int form) {
        chay(plugin, p, 15, t -> {
            Vector h = p.getLocation().getDirection().normalize();
            Location sau = p.getEyeLocation().subtract(h.clone().multiply(1.6));
            Vfx.cong(sau, h, 1.2 + form * 0.45 + t * 0.04, t * 0.35, DAM, NHAT);
            for (int i = 0; i < 2 + form; i++) { // cổng phụ bay quanh
                double g = t * 0.2 + i * Math.PI * 2 / (2 + form);
                Location o = sau.clone().add(Math.cos(g) * 2.6, Math.sin(g) * 1.6 + 0.4, Math.sin(g) * 0.4);
                Vfx.cong(o, h, 0.45, -t * 0.5, NHAT, DAM);
            }
            Vfx.tranDo(p.getLocation().add(0, 0.1, 0), 2.4 + form * 0.4, t * 0.15, 6, DAM, NHAT);
            Location tay = p.getEyeLocation().add(h.clone().multiply(1.3));
            for (int i = 0; i < 14; i++)
                Vfx.duong(tay.clone().add(Vfx.ngau(2), Vfx.ngau(2), Vfx.ngau(2)), tay, 0.9, NHAT);
        });
    }

    /** Điểm Băng Tiễn nổ: cầu băng giãn nở, tinh thể sáu cánh và cổng hút. */
    static void noTien(Plugin plugin, Location tam, double r, int form) {
        Hinh.no(plugin, tam, Hinh.SAO_BANG, Hinh.doiMat(Vfx.LEN), 0.2f, (float) (r * 1.6), 8);
        Khoi.no(plugin, tam, r * 1.1, 0.3f + form * 0.08f, 14 + form * 5, Material.PACKED_ICE, Color.AQUA, 14);
        Khoi.vong(plugin, tam, Vfx.LEN, 0.3, r * 1.5, 0.25f, Material.SEA_LANTERN, Color.AQUA, 12);
        Khoi.gai(plugin, tam.clone().add(0, -1, 0), r * 0.7, 8 + form * 2, 1.8 + form * 0.5, 0.4f, Material.BLUE_ICE, null, 24);
        Vfx.chay(plugin, 1, 14, t -> {
            double rr = r * (t + 1) / 14.0;
            Vfx.cau(tam, rr, t * 0.4, 90 + form * 30, t % 2 == 0 ? NHAT : DAM);
            Vfx.tranDo(tam, rr * 1.3, t * 0.2, 6, DAM, NHAT);
            for (int i = 0; i < 6; i++) {
                double g = i * Math.PI / 3;
                Vfx.duong(tam, tam.clone().add(Math.cos(g) * rr * 1.5, Math.sin(t * 0.3) * 0.5, Math.sin(g) * rr * 1.5), 0.3, NHAT);
            }
            tam.getWorld().spawnParticle(Particle.SNOWFLAKE, tam, 60, rr / 2, rr / 2, rr / 2, 0.15);
            tam.getWorld().spawnParticle(Particle.END_ROD, tam, 20, 0.2, 0.2, 0.2, 0.35);
        });
        Vfx.chay(plugin, 2, 10, t -> Vfx.cong(tam.clone().add(0, 0.2, 0), Vfx.LEN, r * 0.8, t * 0.5, DAM, NHAT));
    }

    /** Kỷ Băng Hà: đại trận bông tuyết, vòng băng quét, cột băng và cổng trời đổ tuyết. */
    static void kyBangHa(Plugin plugin, Player p, double r, int form) {
        Location nen = p.getLocation().add(0, 0.2, 0);
        for (int song = 1; song <= 3; song++) { // ba đợt gai băng lan ra
            int s = song;
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                Khoi.gai(plugin, nen, r * s / 3.2, 8 + s * 6, 1.2 + s * 0.7 + form * 0.4, 0.55f,
                        s == 2 ? Material.BLUE_ICE : Material.PACKED_ICE, null, 50 - s * 5);
                Khoi.vong(plugin, nen, Vfx.LEN, 0.5, r * s / 3.0, 0.3f, Material.SEA_LANTERN, Color.AQUA, 14);
            }, s * 5L - 5);
        }
        for (int i = 0; i < 12 + form * 4; i++) { // băng nhọn rơi từ trời
            Location duoi = nen.clone().add(Vfx.ngau(r * 0.8), 0, Vfx.ngau(r * 0.8));
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> Khoi.tia(plugin,
                    duoi.clone().add(0, 7, 0), duoi, 0.25f, Material.PACKED_ICE, Color.AQUA, 9), 2L + i * 2L);
        }
        Location tam = p.getLocation().add(0, 0.15, 0);
        chay(plugin, p, 30, t -> {
            double rr = r * Math.min(1, (t + 1) / 12.0);
            Vfx.tranDo(tam, rr, t * 0.07, 6 + form * 2, DAM, NHAT);
            Vfx.vong(tam.clone().add(0, 0.6, 0), Vfx.LEN, r * ((t % 10) + 1) / 10.0, 0, NHAT);
            Vfx.cong(tam.clone().add(0, 7 + form, 0), Vfx.LEN, 3 + form, t * 0.2, DAM, NHAT);
            for (int i = 0; i < 6 + form * 2; i++) {
                double g = i * Math.PI * 2 / (6 + form * 2) - t * 0.04;
                Location cot = tam.clone().add(Math.cos(g) * rr, 0, Math.sin(g) * rr);
                Vfx.duong(cot, cot.clone().add(0, 1.5 + form + Math.sin(t * 0.4 + i), 0), 0.35, DAM);
                cot.getWorld().spawnParticle(Particle.END_ROD, cot, 2, 0.1, 0.6, 0.1, 0.03);
            }
            tam.getWorld().spawnParticle(Particle.SNOWFLAKE, tam.clone().add(0, 4, 0), 150, rr / 2, 1.5, rr / 2, 0.03);
        });
    }

    /** Phản đòn thành công: khiên vỡ tung và trận đồ bùng lên. */
    static void vaPhan(Plugin plugin, Player p) {
        Location giuaNguoi = p.getLocation().add(0, 1, 0);
        Khoi.no(plugin, giuaNguoi, 3.5, 0.3f, 22, Material.LIGHT_BLUE_STAINED_GLASS, Color.AQUA, 14);
        Khoi.vong(plugin, giuaNguoi, Vfx.LEN, 0.5, 5, 0.25f, Material.SEA_LANTERN, Color.AQUA, 12);
        Location tam = p.getLocation().add(0, 1, 0);
        Vfx.chay(plugin, 1, 12, t -> {
            Vfx.cau(tam, 1 + t * 0.35, t * 0.5, 110, t % 2 == 0 ? NHAT : DAM);
            Vfx.tranDo(tam.clone().add(0, -0.9, 0), 1 + t * 0.4, t * 0.3, 6, DAM, NHAT);
            tam.getWorld().spawnParticle(Particle.BLOCK, tam, 30, 1, 1, 1, Material.BLUE_ICE.createBlockData());
        });
    }

    /** Vòng sương lan dần từ chân người thi triển. */
    static void song(Plugin plugin, Player p, double banKinh, int form) {
        Khoi.vong(plugin, p.getLocation().add(0, 0.3, 0), Vfx.LEN, 0.5, banKinh, 0.25f, Material.PACKED_ICE, Color.AQUA, 14);
        Location tam = p.getLocation().add(0, 0.2, 0);
        chay(plugin, p, 8, t -> {
            double r = banKinh * (t + 1) / 8.0;
            Vfx.tranDo(tam, r, t * 0.2, 6, DAM, NHAT);
            Vfx.cau(tam, r, t * 0.3, 60, NHAT);
            vong(tam, r, 0, NHAT);
            if (form >= 2) vong(tam.clone().add(0, 0.8, 0), r * 0.8, 0.2, DAM);
        });
    }

    /** Trái tim băng đập trên đầu và mảnh băng quay quanh người; tiến hóa càng cao càng lớn. */
    static void traiTim(Plugin plugin, Player p, int giay, int form) {
        long han = System.currentTimeMillis() + giay * 1000L;
        Khoi.quanh(plugin, p, 8 + form * 2, 1.3, Material.PACKED_ICE, Color.AQUA, giay * 20, () -> System.currentTimeMillis() < han);
        Khoi.gai(plugin, p.getLocation(), 1.6, 10, 1.6 + form * 0.4, 0.35f, Material.BLUE_ICE, null, 30);
        Particle.DustOptions to = new Particle.DustOptions(Color.fromRGB(80, 200, 255), 0.7f + form * 0.05f);
        chay(plugin, p, giay * 10, t -> {
            Location giua = p.getLocation().add(0, 1, 0);
            Vfx.cau(giua, 1.5 + form * 0.2, t * 0.2, 50 + form * 15, NHAT); // kén băng
            Vfx.tranDo(p.getLocation().add(0, 0.1, 0), 2.2 + form * 0.5, t * 0.1, 6, DAM, NHAT);
            Vector nhin = p.getLocation().getDirection().setY(0);
            if (nhin.lengthSquared() > 0.01) canhBang(p, nhin.normalize(), form, t);
            if (t % 3 == 0) Vfx.cong(p.getLocation().add(0, 4.6 + form * 0.4, 0), Vfx.LEN, 1.2 + form * 0.3, t * 0.25, DAM, NHAT);
            double co = (0.05 + form * 0.018) * (t % 10 < 2 ? 1.25 : 1.0); // nhịp đập
            double yaw = Math.toRadians(p.getLocation().getYaw());
            Location tam = p.getLocation().add(0, 3.0 + form * 0.25, 0);
            for (double k = 0; k < Math.PI * 2; k += 0.16) {
                double x = 16 * Math.pow(Math.sin(k), 3);
                double y = 13 * Math.cos(k) - 5 * Math.cos(2 * k) - 2 * Math.cos(3 * k) - Math.cos(4 * k);
                for (double lop = 1; lop > 0.3; lop -= form >= 2 ? 0.3 : 0.7)
                    dust(tam.clone().add(Math.cos(yaw) * x * co * lop, y * co * lop, Math.sin(yaw) * x * co * lop), to);
            }
            int manh = 4 + form * 3;
            for (int i = 0; i < manh; i++) {
                double a = t * 0.25 + i * Math.PI * 2 / manh;
                Location at = p.getLocation().add(Math.cos(a) * 1.3, 0.2 + (t * 0.1 + i * 0.4) % 2.2, Math.sin(a) * 1.3);
                dust(at, to);
                at.getWorld().spawnParticle(Particle.SNOWFLAKE, at, 1, 0.05, 0.05, 0.05, 0);
            }
            if (t % 10 == 0) {
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1.2f);
                vong(p.getLocation().add(0, 0.15, 0), 1.6 + form * 0.6, 0, to);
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
                    for (double y = 0; y < 1.5 + form * 1.5; y += 0.35) {
                        Location tru = tam.clone().add(Math.cos(a) * r, y, Math.sin(a) * r);
                        dust(tru, DAM);
                        if (form >= 3) tru.getWorld().spawnParticle(Particle.END_ROD, tru, 1, 0.1, 0.1, 0.1, 0);
                    }
            }
            tam.getWorld().spawnParticle(Particle.SNOWFLAKE, tam.clone().add(0, 3.5, 0),
                    60 + form * 20, r / 2, 0.3, r / 2, 0.01);
        });
    }

    /** Cột băng xoắn bay lên khi thức tỉnh hoặc tiến hóa. */
    static void thucTinh(Plugin plugin, Player p) {
        Hinh.tran(plugin, p.getLocation(), Hinh.TRAN_BANG, 10f, 50);
        Hinh.va(plugin, p.getLocation().add(0, 1, 0), Hinh.CHOP_BANG, Hinh.VONG_BANG, 0, 5f);
        Khoi.gai(plugin, p.getLocation(), 2.2, 12, 3, 0.5f, Material.PACKED_ICE, Color.AQUA, 35);
        Khoi.vong(plugin, p.getLocation().add(0, 0.3, 0), Vfx.LEN, 0.5, 5, 0.3f, Material.SEA_LANTERN, Color.AQUA, 16);
        chay(plugin, p, 25, t -> {
            Vfx.tranDo(p.getLocation().add(0, 0.1, 0), Math.min(4, 0.5 + t * 0.3), t * 0.12, 6, DAM, NHAT);
            if (t % 2 == 0) Vfx.cong(p.getLocation().add(0, 3.4, 0), Vfx.LEN, 1.8, t * 0.3, DAM, NHAT);
            Vfx.xoanOc(p.getLocation(), 2.0 - t * 0.05, 3.2, t * 0.4, 4, NHAT);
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
        double r = 1.0 + form * 0.4;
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

    /** Sương Bộc: mây sương dày nổ lan ra, không có thanh băng. */
    static void suongBoc(Plugin plugin, Player p, double banKinh, int form) {
        Location tam = p.getLocation().add(0, 0.6, 0);
        chay(plugin, p, 14, t -> {
            double r = banKinh * Math.min(1.0, (t + 1) / 8.0);
            int n = 36 + form * 16;
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n + t * 0.15;
                Location at = tam.clone().add(Math.cos(a) * r, Math.random() * (1.4 + form * 0.8), Math.sin(a) * r);
                at.getWorld().spawnParticle(Particle.CLOUD, at, 2, 0.25, 0.2, 0.25, 0.01);
                at.getWorld().spawnParticle(Particle.SNOWFLAKE, at, 2, 0.3, 0.4, 0.3, 0.03);
            }
            tam.getWorld().spawnParticle(Particle.ITEM_SNOWBALL, tam, 30, r / 2, 0.8, r / 2, 0.1);
        });
    }

    /** Gai băng trồi lên từ dưới chân mục tiêu rồi vỡ (chỉ để nhìn). */
    static void gaiBang(Plugin plugin, LivingEntity muc, int form) {
        Location chan = muc.getLocation();
        chan.setYaw(0);
        chan.setPitch(0);
        float cao = 2.2f + form * 1.0f, day = 0.3f + form * 0.15f;
        int so = 4 + form * 2;
        for (int i = 0; i < so; i++) {
            double a = i * Math.PI * 2 / so;
            Location goc = chan.clone().add(Math.cos(a) * (0.6 + form * 0.25), 0, Math.sin(a) * (0.6 + form * 0.25));
            BlockDisplay gai = chan.getWorld().spawn(goc, BlockDisplay.class, g -> {
                g.setBlock(Material.PACKED_ICE.createBlockData());
                g.setPersistent(false);
                g.setTransformation(khoi(0.1f, day));
            });
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                gai.setInterpolationDelay(0);
                gai.setInterpolationDuration(4);
                gai.setTransformation(khoi(cao, day));
            }, 2L);
            plugin.getServer().getScheduler().runTaskLater(plugin, gai::remove, 18L);
        }
        chan.getWorld().spawnParticle(Particle.BLOCK, chan, 60, 0.6, 0.3, 0.6, Material.BLUE_ICE.createBlockData());
        chan.getWorld().spawnParticle(Particle.SNOWFLAKE, chan.clone().add(0, 1, 0), 50, 0.5, 1, 0.5, 0.08);
        chan.getWorld().spawnParticle(Particle.END_ROD, chan.clone().add(0, 1, 0), 20, 0.3, 0.8, 0.3, 0.05);
    }

    private static Transformation khoi(float cao, float day) {
        return new Transformation(new Vector3f(-day / 2, 0, -day / 2), new Quaternionf(),
                new Vector3f(day, cao, day), new Quaternionf());
    }

    /** Băng Giáp phản đòn: tia băng nối thẳng tới kẻ tấn công. */
    static void tiaPhan(Player p, LivingEntity muc) {
        if (!p.getWorld().equals(muc.getWorld())) return;
        Location tu = p.getLocation().add(0, 1, 0);
        Vector v = muc.getLocation().add(0, 1, 0).toVector().subtract(tu.toVector());
        for (double d = 0; d < v.length(); d += 0.25) {
            Location at = tu.clone().add(v.clone().normalize().multiply(d));
            dust(at, DAM);
            at.getWorld().spawnParticle(Particle.END_ROD, at, 1, 0, 0, 0, 0);
        }
        kich(muc);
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
