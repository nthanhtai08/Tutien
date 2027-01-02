package com.tutien.dongmau;

import com.tutien.PlatformUtil;
import org.bukkit.*;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Hiệu ứng bằng texture trong resource pack (ItemDisplay đá lửa + custom model data). */
final class Anh {
    private Anh() {}

    static final int CHOP_VANG = 940007, CHOP_BANG = 940008, CHOP_TIM = 940009;
    static final int VONG_TRANG = 940004, VONG_BANG = 940005, VONG_TIM = 940006;
    static final int TRAN_DO = 940020, TRAN_BANG = 940021, TRAN_VANG = 940022;
    static final int SET_DO = 940023, SET_VANG = 940024, SET_XANH = 940025;
    static final int CONG_TIM = 940027, CONG_DO = 940028, TIM = 940030;

    static final int NUT_DO = 940013, NUT_TIM = 940014;

    private static final int TOI_DA = 400;
    private static int dangCo;

    static boolean laDo(Color c) { return c.getRed() > 100 && c.getGreen() < 100 && c.getBlue() < 100; }
    static boolean laBang(Color c) { return c.getBlue() > 180 && c.getRed() < 220; }

    static int vong(Color c) { return laBang(c) ? VONG_BANG : laDo(c) ? VONG_TIM : VONG_TRANG; }
    static int tran(Color c) { return laBang(c) ? TRAN_BANG : laDo(c) ? TRAN_DO : TRAN_VANG; }
    static int chop(Color c) { return c != null && laBang(c) ? CHOP_BANG : c != null && laDo(c) ? CHOP_TIM : CHOP_VANG; }
    static int set(Color c) { return c != null && laBang(c) ? SET_XANH : c != null && laDo(c) ? SET_DO : SET_VANG; }

    private static Transformation dang(Quaternionf xoay, float rong, float cao) {
        return new Transformation(new Vector3f(), new Quaternionf(xoay), new Vector3f(rong, cao, rong), new Quaternionf());
    }

    /** Hiện một texture; nở từ tỉ lệ "tu" đến đủ cỡ rồi tự xóa sau "song" tick. */
    static void hien(Location l, int model, Quaternionf xoay, float rong, float cao,
                     float tu, int song, boolean huongVeNguoi) {
        if (dangCo >= TOI_DA) return;
        JavaPlugin plugin = JavaPlugin.getProvidingPlugin(Anh.class);
        ItemStack item = new ItemStack(Material.FLINT);
        ItemMeta meta = item.getItemMeta();
        meta.setCustomModelData(model);
        item.setItemMeta(meta);
        Location cho = new Location(l.getWorld(), l.getX(), l.getY(), l.getZ());
        ItemDisplay d = cho.getWorld().spawn(cho, ItemDisplay.class, e -> {
            e.setItemStack(item);
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(15, 15));
            if (huongVeNguoi) e.setBillboard(Display.Billboard.CENTER);
            e.setTransformation(dang(xoay, rong * tu, cao * tu));
        });
        dangCo++;
        // Bedrock không đọc được model này, ẩn đi để khỏi thấy cục đá lửa
        for (Player p : cho.getWorld().getPlayers())
            if (PlatformUtil.isBedrock(p)) p.hideEntity(plugin, d);
        var lich = plugin.getServer().getScheduler();
        if (tu < 1)
            lich.runTaskLater(plugin, () -> {
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(Math.max(1, song - 3));
                d.setTransformation(dang(xoay, rong, cao));
            }, 2L);
        lich.runTaskLater(plugin, () -> { d.remove(); dangCo--; }, song);
    }

    /** Xoay mặt phẳng texture sao cho pháp tuyến trùng n, rồi quay thêm "pha" quanh trục đó. */
    static Quaternionf mat(Vector n, double pha) {
        Vector h = n.clone().normalize();
        return new Quaternionf().rotationTo(0, 0, 1, (float) h.getX(), (float) h.getY(), (float) h.getZ())
                .rotateZ((float) pha);
    }

    /** Một tia sét nối hai điểm. */
    static void tiaSet(Location tu, Location den, int model, int song) {
        Vector v = tu.toVector().subtract(den.toVector());
        float dai = (float) v.length();
        if (dai < 0.2f) return;
        v.normalize();
        Quaternionf xoay = new Quaternionf().rotationTo(0, 1, 0, (float) v.getX(), (float) v.getY(), (float) v.getZ())
                .rotateY((float) Vfx.ngau(Math.PI));
        Location giua = den.clone().add(v.multiply(dai / 2));
        hien(giua, model, xoay, Math.max(0.8f, Math.min(3f, dai * 0.6f)), dai, 1, song, false);
    }
}
