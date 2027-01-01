package com.tutien.dongmau;

import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** VFX khối 3D phát sáng bằng BlockDisplay: tia sét, vòng xung kích, gai, mảnh vỡ. Chỉ để nhìn. */
final class Khoi {
    private Khoi() {}

    /** Giới hạn số khối cùng lúc để không làm lag máy người chơi. */
    private static final int TOI_DA = 1500;
    private static int dangCo;

    private static Location goc(Location l) {
        return new Location(l.getWorld(), l.getX(), l.getY(), l.getZ());
    }

    private static BlockDisplay tao(Location l, Material m, Color vien, Transformation t) {
        return l.getWorld().spawn(goc(l), BlockDisplay.class, d -> {
            d.setBlock(m.createBlockData());
            d.setPersistent(false);
            d.setBrightness(new Display.Brightness(15, 15));
            if (vien != null) {
                d.setGlowing(true);
                d.setGlowColorOverride(vien);
            }
            d.setTransformation(t);
        });
    }

    /** Tạo khối, chuyển mượt từ dáng đầu sang dáng cuối rồi tự xóa. */
    private static void dien(Plugin plugin, Location l, Material m, Color vien,
                             Transformation dau, Transformation cuoi, int chuyen, int song) {
        if (dangCo >= TOI_DA) return;
        dangCo++;
        BlockDisplay d = tao(l, m, vien, dau);
        var lich = plugin.getServer().getScheduler();
        if (cuoi != null)
            lich.runTaskLater(plugin, () -> {
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(chuyen);
                d.setTransformation(cuoi);
            }, 2L);
        lich.runTaskLater(plugin, () -> {
            d.remove();
            dangCo--;
        }, song);
    }

    /** Thanh dày "day" nối hai điểm a, b (tính từ vị trí thực thể). */
    private static Transformation thanh(Vector a, Vector b, float day) {
        Vector v = b.clone().subtract(a);
        float dai = (float) Math.max(0.01, v.length());
        Quaternionf q = new Quaternionf().rotationTo(0, 0, 1,
                (float) (v.getX() / dai), (float) (v.getY() / dai), (float) (v.getZ() / dai));
        Vector3f dich = q.transform(new Vector3f(-day / 2, -day / 2, 0))
                .add((float) a.getX(), (float) a.getY(), (float) a.getZ());
        return new Transformation(dich, q, new Vector3f(day, day, dai), new Quaternionf());
    }

    private static final Vector O = new Vector(0, 0, 0);

    static void tia(Plugin plugin, Location tu, Location den, float day, Material m, Color vien, int song) {
        Vector v = den.toVector().subtract(tu.toVector());
        dien(plugin, tu, m, vien, thanh(O, v, day), thanh(O, v, day * 0.15f), Math.max(1, song - 3), song);
    }

    /** Tia sét gãy khúc: lõi đặc, vỏ kính bao ngoài, có nhánh phụ. */
    static void set(Plugin plugin, Location tu, Location den, float day, Material loi, Material vo, Color vien, int song) {
        Anh.tiaSet(tu, den, Anh.set(vien), song);
    }

    /** Vòng xung kích nở từ r0 đến r1 trong mặt phẳng có pháp tuyến n. */
    static void vong(Plugin plugin, Location tam, Vector n, double r0, double r1, float day,
                     Material m, Color vien, int song) {
        Vector h = n.clone().normalize();
        Vector u = h.clone().crossProduct(new Vector(0, 1, 0));
        if (u.lengthSquared() < 0.001) u = new Vector(1, 0, 0);
        u.normalize();
        Vector v = h.clone().crossProduct(u).normalize();
        int sl = (int) Math.max(12, Math.min(32, r1 * 5));
        for (int i = 0; i < sl; i++) {
        int model = vien == null ? Anh.VONG_TRANG : Anh.vong(vien);
        float co = (float) (r1 / 0.41);
        Anh.hien(tam, model, Anh.mat(n, 0), co, co, (float) Math.max(0.05, r0 / r1), song, false);
    }
    }

    /** Gai nhọn phóng ra mọi hướng từ một điểm. */
    static void no(Plugin plugin, Location tam, double dai, float day, int sl, Material m, Color vien, int song) {
        float co = (float) (dai * 2.4);
        Anh.hien(tam, Anh.chop(vien), new org.joml.Quaternionf(), co, co, 0.25f, Math.max(5, song - 4), true);
    }

    /** Vành gai trồi lên từ mặt đất, nghiêng ra ngoài. */
    static void gai(Plugin plugin, Location tam, double r, int sl, double cao, float day,
                    Material m, Color vien, int song) {
        // Vết nứt nằm sát đất dưới vành gai đỏ
        if (vien != null && Anh.laDo(vien)) {
            float co = (float) (r * 3);
            Anh.hien(tam.clone().add(0, 0.05, 0), Anh.NUT_DO, Anh.mat(Vfx.LEN, Vfx.ngau(Math.PI)),
                    co, co, 0.35f, Math.max(20, song), false);
        }
        for (int i = 0; i < sl; i++) {
            double a = Math.PI * 2 * i / sl + Vfx.ngau(0.15);
            Location l = tam.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r);
            Vector dinh = new Vector(Math.cos(a) * cao * 0.35, cao * (1 + Vfx.ngau(0.3)), Math.sin(a) * cao * 0.35);
            dien(plugin, l, m, vien, thanh(O, dinh.clone().multiply(0.05), day),
                    thanh(O, dinh, day * 0.75f), 4, song);
        }
    }

    /** Vòm kín: kính đen, gân đen, viền đỏ phát sáng. Người gọi tự xóa các khối trả về. */
    static List<BlockDisplay> vom(Plugin plugin, Location tam, double r) {
        List<BlockDisplay> ds = new ArrayList<>();
        Location t = goc(tam);
        int manh = 20, tang = 5;
        double buoc = Math.PI / 2 / tang;
        for (int j = 0; j < tang; j++) {
            double ngang = (j + 0.5) * buoc;
            float rong = (float) (2 * Math.PI * r * Math.cos(j * buoc) / manh);
            float cao = (float) (r * buoc * 1.03);
            for (int i = 0; i < manh; i++) {
                double yaw = Math.PI * 2 * (i + 0.5) / manh;
                Quaternionf q = new Quaternionf().rotationY((float) yaw).rotateX((float) -ngang);
                Vector3f c = new Vector3f((float) (Math.sin(yaw) * Math.cos(ngang) * r),
                        (float) (Math.sin(ngang) * r), (float) (Math.cos(yaw) * Math.cos(ngang) * r));
                ds.add(tao(t, Material.BLACK_STAINED_GLASS, null, new Transformation(
                        q.transform(new Vector3f(-rong / 2, -cao / 2, 0)).add(c), q,
                        new Vector3f(rong, cao, 0.05f), new Quaternionf())));
            }
        }
        for (int i = 0; i < 8; i++) { // gân kinh tuyến
            double g = Math.PI * i / 4;
            for (int j = 0; j < 8; j++) {
                double a = Math.PI / 2 * j / 8, b = Math.PI / 2 * (j + 1) / 8;
                ds.add(tao(t, Material.BLACK_CONCRETE, null, thanh(
                        new Vector(Math.cos(a) * Math.cos(g), Math.sin(a), Math.cos(a) * Math.sin(g)).multiply(r),
                        new Vector(Math.cos(b) * Math.cos(g), Math.sin(b), Math.cos(b) * Math.sin(g)).multiply(r),
                        0.18f)));
            }
        }
        for (int i = 0; i < 40; i++) { // viền đỏ dưới chân
            double a = Math.PI * i / 20, b = Math.PI * (i + 1) / 20;
            ds.add(tao(t.clone().add(0, 0.15, 0), Material.REDSTONE_BLOCK, Color.RED, thanh(
                    new Vector(Math.cos(a) * r, 0, Math.sin(a) * r),
                    new Vector(Math.cos(b) * r, 0, Math.sin(b) * r), 0.3f)));
        }
        return ds;
    }

    /** Các mảnh tinh thể bay quanh người chơi cho đến khi hết điều kiện hoặc hết giờ. */
    static void quanh(Plugin plugin, Player p, int sl, double r, Material m, Color vien,
                      int toiDaTick, BooleanSupplier con) {
        List<BlockDisplay> ds = new ArrayList<>();
        World w = p.getWorld();
        Transformation dang = thanh(new Vector(0, -0.45, 0), new Vector(0, 0.45, 0), 0.22f);
        for (int i = 0; i < sl; i++) {
            BlockDisplay d = tao(p.getLocation().add(0, 1, 0), m, vien, dang);
            d.setTeleportDuration(2);
            ds.add(d);
        }
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if ((t += 2) > toiDaTick || !p.isOnline() || p.isDead() || !p.getWorld().equals(w)
                        || !con.getAsBoolean()) {
                    ds.forEach(BlockDisplay::remove);
                    cancel();
                    return;
                }
                for (int i = 0; i < ds.size(); i++) {
                    double a = t * 0.12 + Math.PI * 2 * i / ds.size();
                    ds.get(i).teleport(goc(p.getLocation())
                            .add(Math.cos(a) * r, 1 + Math.sin(a * 2) * 0.35, Math.sin(a) * r));
                }
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }
}
