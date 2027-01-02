package com.tutien.dongmau;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.function.IntPredicate;

/** VFX tự vẽ: ItemDisplay dùng model trong resource pack TuTien-VFX (models/gen_vfx_pack.py). */
final class Hinh {
    private Hinh() {}

    // Thứ tự phải khớp danh sách ds trong gen_vfx_pack.py
    static final int CAT_THE_GIOI = 940001, CAT_NHO = 940002, VET_BANG = 940003, VONG_TRANG = 940004,
            VONG_BANG = 940005, VONG_KO = 940006, CHOP_VANG = 940007, CHOP_BANG = 940008, CHOP_KO = 940009,
            BONG_TUYET = 940010, KHUNG_BANG = 940011, TAM_CHAN = 940012, NUT_DO = 940013, NUT_KO = 940014,
            KIEM_BANG = 940015, THUONG_BANG = 940016, TAY_MO = 940017, TAY_NAM = 940018, NAM_DAM = 940019,
            TRAN_DO = 940020, TRAN_BANG = 940021, TRAN_VANG = 940022, SET_DO = 940023, SET_VANG = 940024,
            SET_XANH = 940025, CAU_LUA = 940026, CONG_TIM = 940027, CONG_DO = 940028, CANH_VANG = 940029,
            TRAI_TIM = 940030, COT_SANG = 940031, PHU_VAN = 940032, VUOT_SANG = 940033,
            NGUYET_THUC = 940034, SAO_BANG = 940035;
    // Model khối 3D, sinh bởi models/gen_3d_pack.py
    static final int THUONG_3D = 940040, GAI_A = 940041, GAI_B = 940042, KHIEN_3D = 940043, MANH_3D = 940044,
            DONG_HO = 940045, TUYET_3D = 940046, TIM_3D = 940047, SET_3D = 940048, VONG_3D = 940049,
            MAU_3D = 940050, NUT_3D = 940051, TRAN_3D = 940052, NAM_3D = 940053;

    static final Vector LEN = new Vector(0, 1, 0);

    static Plugin pl() {
        return org.bukkit.plugin.java.JavaPlugin.getProvidingPlugin(Hinh.class);
    }

    /** Hạt đi kèm, chọn màu theo loại hình. */
    private static void hat(Location l, int model, int sl) {
        World w = l.getWorld();
        switch (model) {
            case VET_BANG, VONG_BANG, CHOP_BANG, BONG_TUYET, KHUNG_BANG, KIEM_BANG, THUONG_BANG, TRAN_BANG,
                    SAO_BANG, THUONG_3D, GAI_A, GAI_B, DONG_HO, TUYET_3D -> {
                w.spawnParticle(Particle.SNOWFLAKE, l, sl, 0.35, 0.35, 0.35, 0.04);
                w.spawnParticle(Particle.END_ROD, l, Math.max(1, sl / 4), 0.2, 0.2, 0.2, 0.05);
            }
            case KHIEN_3D, MANH_3D, MAU_3D -> { } // nhiều mảnh cùng lúc, không kèm hạt
            case TIM_3D, SET_3D, TRAN_3D, NUT_3D -> w.spawnParticle(Particle.DUST, l, sl, 0.4, 0.4, 0.4, 0,
                    new Particle.DustOptions(Color.fromRGB(220, 20, 35), 0.7f));
            case CAT_THE_GIOI, CAT_NHO, VONG_KO, CHOP_KO, TAM_CHAN, NUT_KO, TAY_MO, TAY_NAM, CONG_TIM,
                    PHU_VAN, NGUYET_THUC -> {
                w.spawnParticle(Particle.REVERSE_PORTAL, l, sl, 0.35, 0.35, 0.35, 0.06);
                w.spawnParticle(Particle.DUST, l, Math.max(1, sl / 2), 0.4, 0.4, 0.4, 0,
                        new Particle.DustOptions(Color.fromRGB(140, 50, 230), 0.65f));
            }
            default -> {
                w.spawnParticle(Particle.CRIT, l, sl, 0.35, 0.35, 0.35, 0.25);
                w.spawnParticle(Particle.ELECTRIC_SPARK, l, Math.max(1, sl / 3), 0.25, 0.25, 0.25, 0.15);
            }
        }
    }

    /** Chẩn đoán: dựng cả 14 model 3D trước mặt 20 giây và phát một viên đá lửa mẫu. */
    static void thu(Plugin pl, Player p) {
        Vector h = p.getLocation().getDirection().setY(0);
        if (h.lengthSquared() < 0.01) h = new Vector(0, 0, 1);
        h.normalize();
        Vector ngang = vuongGoc(h);
        for (int i = 0; i <= NAM_3D - THUONG_3D; i++) {
            Location l = p.getLocation().add(h.clone().multiply(i < 7 ? 5 : 8))
                    .add(ngang.clone().multiply((i % 7 - 3) * 2.2)).add(0, i < 7 ? 1.5 : 3.5, 0);
            bo(pl, tao(l, THUONG_3D + i, doiMat(h), 1f), 400);
        }
        p.getInventory().addItem(vat(THUONG_3D));
        p.sendMessage("§eĐá lửa vừa nhận phải hiện thành CÂY THƯƠNG. Nếu vẫn là đá lửa: resource pack chưa áp dụng.");
        p.sendMessage("§eNếu cầm thấy thương mà phía trước trống: có plugin đang xóa/ẩn ItemDisplay.");
    }

    static ItemStack vat(int model) {
        ItemStack it = new ItemStack(Material.FLINT);
        ItemMeta m = it.getItemMeta();
        m.setCustomModelData(model);
        it.setItemMeta(m);
        return it;
    }

    private static Location sach(Location l) {
        return new Location(l.getWorld(), l.getX(), l.getY(), l.getZ());
    }

    private static Vector3f f(Vector v) {
        return new Vector3f((float) v.getX(), (float) v.getY(), (float) v.getZ());
    }

    static Vector vuongGoc(Vector v) {
        Vector n = v.clone().crossProduct(LEN);
        if (n.lengthSquared() < 1e-4) n = new Vector(1, 0, 0);
        return n.normalize();
    }

    /** Quay model: trục Y của hình trỏ theo "len", trục X trỏ theo "ngang". */
    static Quaternionf quay(Vector len, Vector ngang) {
        Vector3f y = f(len).normalize();
        Vector3f x = f(ngang);
        x.sub(new Vector3f(y).mul(x.dot(y)));
        if (x.lengthSquared() < 1e-4f) x = f(vuongGoc(len));
        x.normalize();
        Vector3f z = new Vector3f(x).cross(y);
        return new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
    }

    /** Tấm nằm ngang trên mặt đất (cho texture dạng đứng như vòng, bông tuyết). */
    static Quaternionf nam(double goc) {
        return quay(new Vector(Math.cos(goc), 0, Math.sin(goc)), new Vector(-Math.sin(goc), 0, Math.cos(goc)));
    }

    /** Tấm đứng, mặt quay theo hướng h. */
    static Quaternionf doiMat(Vector h) {
        Vector ngang = vuongGoc(h);
        return quay(ngang.clone().crossProduct(h).normalize(), ngang);
    }

    private static Transformation dang(Quaternionf q, float x, float y, float z) {
        return new Transformation(new Vector3f(), new Quaternionf(q), new Vector3f(x, y, z), new Quaternionf());
    }

    static ItemDisplay tao(Location l, int model, Quaternionf q, float x, float y, float z) {
        return l.getWorld().spawn(sach(l), ItemDisplay.class, d -> {
            d.setItemStack(vat(model));
            d.setPersistent(false);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setViewRange(3f);
            d.setTransformation(dang(q, x, y, z));
        });
    }

    static ItemDisplay tao(Location l, int model, Quaternionf q, float co) {
        return tao(l, model, q, co, co, co);
    }

    static void doi(ItemDisplay d, Quaternionf q, float x, float y, float z, int tick) {
        if (!d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(tick);
        d.setTransformation(dang(q, x, y, z));
    }

    static void toi(ItemDisplay d, Location l, int tick) {
        if (!d.isValid()) return;
        d.setTeleportDuration(tick);
        d.teleport(sach(l));
        ItemStack it = d.getItemStack();
        if (it == null || !it.hasItemMeta()) return;
        int model = it.getItemMeta().getCustomModelData();
        // mảnh khiên và bông tuyết di chuyển liên tục nên không kéo vệt
        if (model != TAM_CHAN && model != BONG_TUYET && model != TUYET_3D) hat(l, model, 6);
    }

    static void bo(Plugin pl, Entity d, long sau) {
        pl.getServer().getScheduler().runTaskLater(pl, d::remove, sau);
    }

    /** Hình nở từ cỡ "tu" đến "den" trong "tick" rồi biến mất. */
    static void no(Plugin pl, Location l, int model, Quaternionf q, float tu, float den, int tick) {
        ItemDisplay d = tao(l, model, q, tu);
        hat(l, model, (int) Math.min(30, 4 + den * 3));
        pl.getServer().getScheduler().runTaskLater(pl, () -> doi(d, q, den, den, den, tick), 2L);
        bo(pl, d, tick + 3L);
    }

    /** Trận đồ nằm trên đất, xoay dần trong "tick". */
    static void tran(Plugin pl, Location l, int model, float co, int tick) {
        ItemDisplay d = tao(l.clone().add(0, 0.06, 0), model, nam(0), 0.3f);
        chay(pl, tick, t -> {
            if (t % 4 == 1) doi(d, nam(t * 0.06), co, co, co, 4);
            return true;
        }, d::remove);
    }

    /** Tia sét / cột sáng nối hai điểm. */
    static void noi(Plugin pl, Location tu, Location den, int model, float day, int song) {
        Vector v = den.toVector().subtract(tu.toVector());
        double dai = v.length();
        if (dai < 0.1) return;
        Location giua = tu.clone().add(v.clone().multiply(0.5));
        bo(pl, tao(giua, model, quay(v, vuongGoc(v)), day, (float) dai, day), song);
    }

    /** Va chạm: chớp sáng, hai vòng xung kích và vết nứt đất. */
    static void va(Plugin pl, Location l, int chop, int vong, int nut, float co) {
        Vector ngau = new Vector(Vfx.ngau(1), Vfx.ngau(1), Vfx.ngau(1) + 0.01);
        no(pl, l, chop, doiMat(ngau), co * 0.3f, co * 1.4f, 5);
        no(pl, l, chop, doiMat(vuongGoc(ngau)), co * 0.3f, co, 7);
        no(pl, l, vong, nam(Vfx.ngau(3)), co * 0.2f, co * 2f, 9);
        no(pl, l, vong, doiMat(ngau), co * 0.2f, co * 1.3f, 7);
        if (vong == VONG_3D) { // đòn Adrenaline: máu văng + ấn đỏ dưới chân
            vo(pl, l, MAU_3D, (int) Math.min(18, 4 + co * 2), co * 0.8, 0.45f);
            tran(pl, l.clone().add(0, -0.9, 0), TRAN_3D, co * 1.5f, 16);
            l.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, l, 40, co * 0.4, co * 0.3, co * 0.4, 0,
                    new Particle.DustTransition(Color.fromRGB(255, 70, 50), Color.fromRGB(40, 0, 5), 1.4f));
        }
        if (nut > 0) {
            var dat = l.getWorld().rayTraceBlocks(l, new Vector(0, -1, 0), 4, FluidCollisionMode.NEVER, true);
            if (dat != null) {
                Location s = dat.getHitPosition().toLocation(l.getWorld()).add(0, 0.03 + Vfx.ngau(0.01), 0);
                Quaternionf q = new Quaternionf().rotationY((float) Vfx.ngau(3));
                ItemDisplay d = tao(s, nut, q, co * 1.6f);
                bo(pl, d, 40);
            }
        }
    }

    /** Mảnh khối 3D văng ra rồi nhỏ dần. */
    static void vo(Plugin pl, Location l, int model, int sl, double xa, float co) {
        for (int i = 0; i < sl; i++) {
            Vector h = new Vector(Vfx.ngau(1), Vfx.ngau(0.8) + 0.25, Vfx.ngau(1) + 0.01).normalize();
            Quaternionf q = quay(h, vuongGoc(h));
            ItemDisplay d = tao(l, model, q, co);
            Location den = l.clone().add(h.multiply(xa * (0.5 + Math.random() * 0.5)));
            pl.getServer().getScheduler().runTaskLater(pl, () -> {
                toi(d, den, 7);
                doi(d, q, co * 0.2f, co * 0.2f, co * 0.2f, 7);
            }, 2L);
            bo(pl, d, 10L);
        }
    }

    /** Chạy mỗi tick cho tới khi buoc trả về false hoặc hết "lan". */
    static void chay(Plugin pl, int lan, IntPredicate buoc, Runnable xong) {
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (t >= lan || !buoc.test(t++)) {
                    cancel();
                    xong.run();
                }
            }
        }.runTaskTimer(pl, 1L, 1L);
    }

    static boolean hopLe(Player p, Entity e) {
        if (!(e instanceof LivingEntity t) || e == p || t.isDead() || t.isInvulnerable()
                || t instanceof ArmorStand || t.hasMetadata("NPC")) return false;
        if (t instanceof Tameable pet && p.equals(pet.getOwner())) return false;
        return !(t instanceof Player o) || (p.getWorld().getPVP()
                && o.getGameMode() != GameMode.CREATIVE && o.getGameMode() != GameMode.SPECTATOR);
    }

    static java.util.List<LivingEntity> quanh(Player p, Location tam, double r) {
        java.util.List<LivingEntity> ds = new java.util.ArrayList<>();
        for (Entity e : tam.getWorld().getNearbyEntities(tam, r, r, r))
            if (hopLe(p, e)) ds.add((LivingEntity) e);
        return ds;
    }
}
