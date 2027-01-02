package com.tutien.dongmau;

import com.tutien.TuTienPlugin;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** 4 chiêu chủ động Băng Giá: Đóng Băng Khung Hình, Mũi Thương Băng Giá, Gai Băng, Khiên Băng. */
final class BangChieu implements Listener {
    interface Danh { void danh(Player p, LivingEntity t, double st, int skill, int form); }

    /** Trạng thái gốc của thực thể đang bị giữ. chu = các chiêu đang giữ nó, hết chu mới thả. */
    private static final class Khoa {
        Location cho;
        Vector vanToc;
        boolean trongLuc, ai, bay;
        int ngoi;
        final Set<Object> chu = new HashSet<>();
    }

    private static final class Khien {
        final List<ItemDisplay> la = new ArrayList<>();
        long mienDen;
    }

    private final TuTienPlugin plugin;
    private final Danh danh;
    private final Map<Entity, Khoa> khoa = new HashMap<>();
    private final Map<UUID, ItemDisplay> thuongCam = new HashMap<>();
    private final Map<UUID, Runnable> phongThuong = new HashMap<>();
    private final Map<UUID, Khien> khien = new HashMap<>();
    private boolean dangGay;

    BangChieu(TuTienPlugin plugin, Danh danh) {
        this.plugin = plugin;
        this.danh = danh;
        Bukkit.getScheduler().runTaskTimer(plugin, this::giuTick, 1L, 1L);
    }

    // ================= KHOÁ THỰC THỂ =================

    private void khoaLai(Entity e, Location cho, Object chu) {
        Khoa k = khoa.get(e);
        if (k == null) {
            k = new Khoa();
            k.vanToc = e.getVelocity();
            k.trongLuc = e.hasGravity();
            if (e instanceof LivingEntity l) k.ai = l.hasAI();
            if (e instanceof TNTPrimed tnt) k.ngoi = tnt.getFuseTicks();
            if (e instanceof Player p) {
                k.bay = p.getAllowFlight();
                p.setAllowFlight(true); // không bị kick vì lơ lửng
            }
            khoa.put(e, k);
            e.setGravity(false);
            if (e instanceof LivingEntity l && !(e instanceof Player)) l.setAI(false);
        }
        k.chu.add(chu);
        k.cho = cho.clone();
        e.setVelocity(new Vector());
    }

    private void moKhoa(Entity e, Object chu) {
        Khoa k = khoa.get(e);
        if (k == null) return;
        k.chu.remove(chu);
        if (k.chu.isEmpty()) tra(e);
    }

    private void tra(Entity e) {
        Khoa k = khoa.remove(e);
        if (k == null) return;
        e.setGravity(k.trongLuc);
        if (e instanceof LivingEntity l && !(e instanceof Player)) l.setAI(k.ai);
        if (e instanceof Player p) {
            p.setAllowFlight(k.bay);
            p.setFallDistance(0);
        }
        e.setVelocity(k.vanToc);
    }

    private void moChu(Object chu) {
        for (Entity e : new ArrayList<>(khoa.keySet())) moKhoa(e, chu);
    }

    private void giuTick() {
        if (khoa.isEmpty()) return;
        for (Entity e : new ArrayList<>(khoa.keySet())) {
            Khoa k = khoa.get(e);
            Location l = e.getLocation();
            // chết, biến mất, hoặc bị dịch chuyển đi xa (lệnh /tp) thì thả luôn
            if (!e.isValid() || e.isDead() || !l.getWorld().equals(k.cho.getWorld()) || l.distanceSquared(k.cho) > 64) {
                tra(e);
                continue;
            }
            e.setVelocity(new Vector());
            if (l.distanceSquared(k.cho) > 0.01) {
                Location ve = k.cho.clone();
                ve.setYaw(l.getYaw());
                ve.setPitch(l.getPitch());
                e.teleport(ve);
            }
            if (e instanceof TNTPrimed tnt) tnt.setFuseTicks(k.ngoi);
        }
    }

    private void gay(Player p, LivingEntity t, double st, int skill, int form) {
        t.setNoDamageTicks(0);
        dangGay = true;
        try { danh.danh(p, t, st, skill, form); } finally { dangGay = false; }
    }

    // ================= TIỆN ÍCH HÌNH =================

    private static void vun(Location l, Material m, int sl) {
        l.getWorld().spawnParticle(Particle.BLOCK, l, sl, 0.35, 0.35, 0.35, m.createBlockData());
    }

    private static Location matDat(Location l, double len, double xuong) {
        var hit = l.getWorld().rayTraceBlocks(l.clone().add(0, len, 0), new Vector(0, -1, 0), len + xuong,
                FluidCollisionMode.NEVER, true);
        return hit == null ? null : hit.getHitPosition().toLocation(l.getWorld());
    }

    /** Khối băng trong suốt (block vanilla) ôm lấy thực thể. */
    private BlockDisplay hopBang(Entity e) {
        float rong = (float) Math.max(0.6, e.getBoundingBox().getWidthX() + 0.3);
        float cao = (float) Math.max(0.6, e.getBoundingBox().getHeight() + 0.25);
        Location l = e.getLocation();
        l.setYaw(0);
        l.setPitch(0);
        return l.getWorld().spawn(l, BlockDisplay.class, d -> {
            d.setBlock(Material.ICE.createBlockData());
            d.setPersistent(false);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(new Vector3f(-rong / 2, -0.05f, -rong / 2), new Quaternionf(),
                    new Vector3f(rong, cao, rong), new Quaternionf()));
        });
    }

    // ================= CHIÊU 1: ĐÓNG BĂNG KHUNG HÌNH =================

    void dongKhung(Player p, int form) {
        Location tam = p.getLocation().add(0, 1, 0);
        int keoDai = (5 + form) * 20;
        Object chu = new Object();
        List<Display> hinh = new ArrayList<>();
        Map<Entity, Display> bao = new HashMap<>();

        ItemDisplay dongHo = Hinh.tao(tam.clone().add(0, 5, 0), Hinh.DONG_HO, Hinh.doiMat(p.getLocation().getDirection()), 0.2f);
        hinh.add(dongHo);
        Location san = matDat(tam, 1, 5);
        if (san != null) {
            ItemDisplay nen = Hinh.tao(san.clone().add(0, 0.08, 0), Hinh.TRAN_BANG, Hinh.nam(0), 1f);
            hinh.add(nen);
            Bukkit.getScheduler().runTaskLater(plugin, () -> Hinh.doi(nen, Hinh.nam(0), 20f, 20f, 20f, 10), 2L);
        }
        for (int i = 0; i < 8; i++) { // "khung hình": các vòng băng dựng đứng quanh rìa
            double a = Math.PI * 2 * i / 8;
            Vector ra = new Vector(Math.cos(a), 0, Math.sin(a));
            hinh.add(Hinh.tao(tam.clone().add(ra.clone().multiply(9.5)).add(0, 1.5, 0), Hinh.VONG_BANG, Hinh.doiMat(ra), 3.5f));
        }
        for (int i = 0; i < 14; i++) {
            Location chan = matDat(tam.clone().add(Vfx.ngau(7), 0, Vfx.ngau(7)), 2, 5);
            if (chan != null) hinh.add(Hinh.tao(chan.clone().add(0, 0.25, 0), Hinh.MANH_3D,
                    new Quaternionf().rotationXYZ((float) Vfx.ngau(0.5), (float) Vfx.ngau(3), (float) Vfx.ngau(0.5)), 0.8f));
        }
        for (int i = 0; i < 20; i++) { // gai băng mọc thành vành ngoài
            double a = Math.PI * 2 * i / 20;
            Location chan = matDat(tam.clone().add(Math.cos(a) * 10, 0, Math.sin(a) * 10), 2, 5);
            if (chan == null) continue;
            float co = i % 2 == 0 ? 1.4f : 0.9f;
            Vector nghieng = new Vector(Math.cos(a) * 0.25, 1, Math.sin(a) * 0.25).normalize();
            ItemDisplay g = Hinh.tao(chan.clone().add(0, 0.1, 0), i % 2 == 0 ? Hinh.GAI_A : Hinh.GAI_B,
                    Hinh.quay(nghieng, Hinh.vuongGoc(nghieng)), 0.1f);
            hinh.add(g);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Hinh.toi(g, chan.clone().add(nghieng.clone().multiply(co)), 5);
                Hinh.doi(g, Hinh.quay(nghieng, Hinh.vuongGoc(nghieng)), co, co, co, 5);
                vun(chan, Material.PACKED_ICE, 8);
            }, 2L + i / 2);
        }
        for (int i = 0; i < 40; i++) { // tuyết 3D đứng yên giữa không trung
            Location l = tam.clone().add(Vfx.ngau(8), Vfx.ngau(2) + 1.2, Vfx.ngau(8));
            hinh.add(Hinh.tao(l, Hinh.TUYET_3D, new Quaternionf().rotationXYZ((float) Vfx.ngau(3), (float) Vfx.ngau(3), 0),
                    0.15f + (float) Math.random() * 0.3f));
        }
        p.getWorld().playSound(tam, Sound.BLOCK_GLASS_BREAK, 2f, 0.4f);
        p.getWorld().playSound(tam, Sound.BLOCK_BEACON_DEACTIVATE, 2f, 1.6f);
        Hinh.chay(plugin, keoDai, t -> {
            if (!p.isOnline() || p.isDead() || !p.getWorld().equals(tam.getWorld())) return false;
            if (t == 2) Hinh.doi(dongHo, Hinh.doiMat(p.getLocation().getDirection()), 2.6f, 2.6f, 2.6f, 8);
            if (t <= 10) { // sóng sương lan ra
                for (int i = 0; i < 60; i++) {
                    double a = Math.PI * 2 * i / 60;
                    tam.getWorld().spawnParticle(Particle.SNOWFLAKE, tam.clone().add(Math.cos(a) * t, -0.8, Math.sin(a) * t),
                            1, 0, 0, 0, 0);
                }
            }
            if (t % 20 == 0) {
                tam.getWorld().playSound(tam, Sound.BLOCK_NOTE_BLOCK_HAT, 1.5f, 0.6f);
                for (int i = 0; i < 90; i++) {
                    double a = Math.PI * 2 * i / 90;
                    tam.getWorld().spawnParticle(Particle.DUST, tam.clone().add(Math.cos(a) * 10, -0.8, Math.sin(a) * 10),
                            1, 0, 0, 0, 0, new Particle.DustOptions(Color.fromRGB(150, 220, 255), 1.4f));
                }
            }
            // quét mỗi tick nên mũi tên, đồ ném, TNT bay vào sau cũng bị đứng lại
            for (Entity e : tam.getWorld().getNearbyEntities(tam, 10, 10, 10)) {
                if (e == p || bao.containsKey(e) || e instanceof Display || e instanceof ArmorStand || e instanceof Hanging
                        || e.hasMetadata("NPC") || e.getLocation().distanceSquared(tam) > 100) continue;
                if (e instanceof LivingEntity && !Hinh.hopLe(p, e)) continue;
                khoaLai(e, e.getLocation(), chu);
                Display d;
                if (e instanceof LivingEntity) d = hopBang(e);
                else d = Hinh.tao(e.getLocation(), Hinh.TUYET_3D, new Quaternionf(), 0.45f);
                bao.put(e, d);
                vun(e.getLocation().add(0, e.getHeight() / 2, 0), Material.ICE, 10);
            }
            bao.forEach((e, d) -> {
                if (!khoa.containsKey(e)) d.remove(); // chết hoặc bị dịch chuyển đi
                else if (e instanceof LivingEntity l) l.setFreezeTicks(l.getMaxFreezeTicks());
            });
            return true;
        }, () -> {
            moChu(chu);
            bao.forEach((e, d) -> {
                Location l = d.getLocation().add(0, e.getHeight() / 2, 0);
                Hinh.vo(plugin, l, Hinh.MANH_3D, 6, 1.6, 0.5f);
                vun(l, Material.ICE, 20);
                d.remove();
            });
            hinh.forEach(d -> {
                if (d.isValid()) Hinh.vo(plugin, d.getLocation(), Hinh.MANH_3D, 2, 1.2, 0.35f);
                d.remove();
            });
            tam.getWorld().playSound(tam, Sound.BLOCK_GLASS_BREAK, 2f, 1.3f);
        });
    }

    // ================= CHIÊU 2: MŨI THƯƠNG BĂNG GIÁ =================

    private static final float CO_THUONG = 0.9f; // dài khoảng 2,7 khối

    private Location tayCam(Player p) {
        Vector h = p.getEyeLocation().getDirection();
        return p.getEyeLocation().add(Hinh.vuongGoc(h).multiply(0.9)).add(0, -0.4, 0).add(h.multiply(0.4));
    }

    private static Quaternionf theo(Vector h) { return Hinh.quay(h, Hinh.vuongGoc(h)); }

    private void boThuong(UUID id) {
        ItemDisplay d = thuongCam.remove(id);
        if (d != null) d.remove();
        phongThuong.remove(id);
    }

    void camThuong(Player p, double st, int form) {
        boThuong(p.getUniqueId());
        ItemDisplay d = Hinh.tao(tayCam(p), Hinh.THUONG_3D, theo(p.getEyeLocation().getDirection()), 0.1f);
        thuongCam.put(p.getUniqueId(), d);
        phongThuong.put(p.getUniqueId(), () -> phong(p, st, form));
        for (int i = 0; i < 10; i++) { // mảnh băng tụ về tay
            Location tu = tayCam(p).add(Vfx.ngau(1.8), Vfx.ngau(1.4), Vfx.ngau(1.8));
            ItemDisplay m = Hinh.tao(tu, Hinh.MANH_3D, theo(tayCam(p).toVector().subtract(tu.toVector())), 0.4f);
            Bukkit.getScheduler().runTaskLater(plugin, () -> Hinh.toi(m, tayCam(p), 10), 2L);
            Hinh.bo(plugin, m, 13);
        }
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 2f, 0.6f);
        p.sendActionBar("§b❄ Thương đã ngưng tụ: bấm đánh để phóng");
        Hinh.chay(plugin, 300, t -> {
            if (thuongCam.get(p.getUniqueId()) != d || !p.isOnline() || p.isDead() || !d.getWorld().equals(p.getWorld()))
                return false;
            Vector h = p.getEyeLocation().getDirection();
            Hinh.toi(d, tayCam(p), 2);
            float co = Math.min(CO_THUONG, 0.1f + t * 0.06f);
            Hinh.doi(d, theo(h), co, co, co, 2);
            if (t % 5 == 0) d.getWorld().spawnParticle(Particle.SNOWFLAKE, d.getLocation(), 3, 0.2, 0.2, 0.2, 0.01);
            return true;
        }, () -> {
            d.remove();
            if (thuongCam.remove(p.getUniqueId(), d)) phongThuong.remove(p.getUniqueId());
        });
    }

    private void phong(Player p, double st, int form) {
        boThuong(p.getUniqueId());
        Location mat = p.getEyeLocation();
        Vector nhin = mat.getDirection().normalize();
        var ngam = p.getWorld().rayTrace(mat, nhin, 48, FluidCollisionMode.NEVER, true, 0.4, e -> Hinh.hopLe(p, e));
        Vector dich = ngam != null ? ngam.getHitPosition() : mat.toVector().add(nhin.clone().multiply(48));
        Location vt = tayCam(p);
        Vector h = dich.clone().subtract(vt.toVector()).normalize();
        double xa = dich.distance(vt.toVector());
        ItemDisplay d = Hinh.tao(vt, Hinh.THUONG_3D, theo(h), CO_THUONG);
        p.getWorld().playSound(vt, Sound.ITEM_TRIDENT_THROW, 2f, 0.7f);
        double[] da = {0};
        Hinh.chay(plugin, 20, t -> {
            if (!p.isOnline() || !vt.getWorld().equals(p.getWorld())) return false;
            double buoc = Math.min(3.5, xa - da[0] + 0.5);
            var hit = vt.getWorld().rayTrace(vt, h, buoc, FluidCollisionMode.NEVER, true, 0.6, e -> Hinh.hopLe(p, e));
            if (hit != null) {
                ghim(p, hit.getHitPosition().toLocation(vt.getWorld()),
                        hit.getHitEntity() instanceof LivingEntity l ? l : null, st, form);
                return false;
            }
            vt.add(h.clone().multiply(buoc));
            da[0] += buoc;
            Hinh.toi(d, vt, 1);
            Hinh.no(plugin, vt.clone(), Hinh.VONG_BANG, Hinh.doiMat(h), 0.3f, 1.8f, 5);
            Hinh.vo(plugin, vt.clone(), Hinh.MANH_3D, 2, 0.6, 0.25f);
            if (da[0] >= xa) {
                ghim(p, vt.clone(), null, st, form);
                return false;
            }
            return true;
        }, d::remove);
    }

    private void ghim(Player p, Location cham, LivingEntity t, double st, int form) {
        if (t == null) {
            Hinh.vo(plugin, cham, Hinh.MANH_3D, 14, 2.2, 0.6f);
            vun(cham, Material.PACKED_ICE, 40);
            cham.getWorld().playSound(cham, Sound.ITEM_TRIDENT_HIT_GROUND, 2f, 0.6f);
            for (LivingEntity e : Hinh.quanh(p, cham, 2.5)) gay(p, e, st * 0.6, 1, form);
            return;
        }
        Object chu = new Object();
        gay(p, t, st, 1, form);
        Location dat = matDat(t.getLocation(), 0.5, 24);
        Location nen = dat != null ? dat : t.getLocation();
        nen.setYaw(t.getLocation().getYaw());
        // boss lớn không bị đè xuống đất
        if (!t.isDead() && !(t instanceof EnderDragon || t instanceof Wither || t instanceof Warden)) khoaLai(t, nen, chu);
        List<ItemDisplay> cam = new ArrayList<>();
        Vector xuong = new Vector(0.25, -1, 0.15).normalize();
        double nua = 1.5 * CO_THUONG; // nửa chiều dài thương
        cam.add(Hinh.tao(nen.clone().subtract(xuong.clone().multiply(nua - 0.5)), Hinh.THUONG_3D, theo(xuong), CO_THUONG));
        Hinh.tran(plugin, nen, Hinh.TRAN_BANG, 5f, 60);
        Hinh.va(plugin, nen.clone().add(0, 0.4, 0), Hinh.CHOP_BANG, Hinh.VONG_BANG, 0, 2.2f);
        vun(nen, Material.PACKED_ICE, 50);
        nen.getWorld().playSound(nen, Sound.ITEM_TRIDENT_HIT_GROUND, 2f, 0.5f);
        Location than = nen.clone().add(0, 1, 0);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            Vector nghieng = new Vector(Math.cos(a) * 0.6, 1, Math.sin(a) * 0.6).normalize();
            ItemDisplay g = Hinh.tao(nen.clone().add(Math.cos(a) * 1.1, 0.2, Math.sin(a) * 1.1),
                    i % 2 == 0 ? Hinh.GAI_A : Hinh.GAI_B, Hinh.quay(nghieng, Hinh.vuongGoc(nghieng)), 0.55f);
            cam.add(g);
        }
        for (int i = 0; i < 6; i++) { // 6 thương y hệt: hiện ra, ngắm, đâm lần lượt
            double a = Math.PI * 2 * i / 6 + 0.4;
            Location tu = than.clone().add(Math.cos(a) * 4.5, 2.5 + (i % 2), Math.sin(a) * 4.5);
            Vector h = than.toVector().subtract(tu.toVector()).normalize();
            int hien = 6 + i * 5, dam = hien + 8;
            Hinh.chay(plugin, dam + 4, k -> {
                if (!p.isOnline()) return false;
                if (k == hien) {
                    ItemDisplay s = Hinh.tao(tu, Hinh.THUONG_3D, theo(h), 0.1f);
                    cam.add(s);
                    Bukkit.getScheduler().runTaskLater(plugin, () -> Hinh.doi(s, theo(h), CO_THUONG, CO_THUONG, CO_THUONG, 4), 2L);
                    Hinh.bo(plugin, s, 120);
                    Hinh.no(plugin, tu, Hinh.BONG_TUYET, Hinh.doiMat(h), 0.3f, 2.2f, 8);
                    tu.getWorld().playSound(tu, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.6f);
                    Bukkit.getScheduler().runTaskLater(plugin,
                            () -> Hinh.toi(s, than.clone().subtract(h.clone().multiply(nua - 0.4)), 3), 8L);
                }
                if (k == dam + 3) {
                    Hinh.va(plugin, than, Hinh.CHOP_BANG, Hinh.VONG_BANG, 0, 1.3f);
                    Hinh.vo(plugin, than, Hinh.MANH_3D, 6, 1.5, 0.35f);
                    than.getWorld().spawnParticle(Particle.SWEEP_ATTACK, than, 2, 0.3, 0.3, 0.3);
                    than.getWorld().playSound(than, Sound.ITEM_TRIDENT_HIT, 1.5f, 0.8f + (float) Math.random() * 0.5f);
                    for (LivingEntity e : Hinh.quanh(p, than, 1.6)) gay(p, e, st * 0.2, 1, form);
                }
                return true;
            }, () -> {});
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            moKhoa(t, chu);
            cam.forEach(s -> {
                if (s.isValid()) Hinh.vo(plugin, s.getLocation(), Hinh.MANH_3D, 4, 1.2, 0.4f);
                s.remove();
            });
            nen.getWorld().playSound(nen, Sound.BLOCK_GLASS_BREAK, 2f, 1.1f);
        }, 55L);
    }

    // ================= CHIÊU 3: GAI BĂNG =================

    void gaiBang(Player p, double st, int form) {
        Vector v = p.getLocation().getDirection().setY(0);
        if (v.lengthSquared() < 0.01) v = new Vector(0, 0, 1);
        Vector h = v.normalize(), ngang = Hinh.vuongGoc(h);
        Location goc = p.getLocation();
        Object chu = new Object();
        List<ItemDisplay> gai = new ArrayList<>();
        Set<LivingEntity> dinh = new HashSet<>();
        int keoDai = 100 + form * 20;
        double[] cao = {goc.getY()};
        boolean[] chan = {false};
        Hinh.chay(plugin, keoDai, t -> {
            if (!p.isOnline() || p.isDead() || !p.getWorld().equals(goc.getWorld())) return false;
            if (t < 15 && !chan[0]) { // mỗi tick mọc thêm một hàng, đủ 15 khối
                int d = t + 1;
                Location giua = goc.clone().add(h.clone().multiply(d));
                giua.setY(cao[0]);
                Location dat = matDat(giua, 1.3, 4);
                if (dat == null) chan[0] = true; // tường cao hoặc vực sâu
                else {
                    cao[0] = dat.getY();
                    Hinh.no(plugin, dat.clone().add(0, 0.1, 0), Hinh.VONG_BANG, Hinh.nam(d), 0.5f, 5f, 8);
                    if (d % 3 == 0) Hinh.tran(plugin, dat, Hinh.TRAN_BANG, 4.5f, keoDai - t);
                    Hinh.vo(plugin, dat.clone().add(0, 0.5, 0), Hinh.MANH_3D, 4, 2.2, 0.4f);
                    dat.getWorld().spawnParticle(Particle.CLOUD, dat, 10, 1.4, 0.2, 0.4, 0.02);
                    for (int s = -1; s <= 1; s++) {
                        Location cho = matDat(dat.clone().add(ngang.clone().multiply(s * 1.25 + Vfx.ngau(0.3)))
                                .add(h.clone().multiply(Vfx.ngau(0.3))), 1.3, 3);
                        if (cho != null) moc(gai, cho, h, ngang, s, d);
                    }
                    goc.getWorld().playSound(dat, Sound.BLOCK_GLASS_BREAK, 1.2f, 0.5f + d * 0.05f);
                    for (LivingEntity e : Hinh.quanh(p, dat, 2.4)) {
                        Vector r = e.getLocation().toVector().subtract(dat.toVector());
                        if (Math.abs(r.dot(ngang)) > 2 || Math.abs(r.dot(h)) > 0.9 || !dinh.add(e)) continue;
                        gay(p, e, st, 2, form);
                        if (e.isDead() || e instanceof EnderDragon || e instanceof Wither || e instanceof Warden) continue;
                        Location treo = e.getLocation();
                        treo.setY(dat.getY() + 1.2);
                        if (!treo.clone().add(0, 1, 0).getBlock().isPassable()) treo.setY(dat.getY());
                        khoaLai(e, treo, chu);
                        vun(treo.clone().add(0, 0.5, 0), Material.REDSTONE_BLOCK, 20);
                    }
                }
            }
            if (t % 10 == 0 && t > 0) { // cứa máu
                for (LivingEntity e : dinh) {
                    Khoa k = khoa.get(e);
                    if (k == null || !k.chu.contains(chu)) continue;
                    gay(p, e, st * 0.08, 2, form);
                    Location nguc = e.getLocation().add(0, e.getHeight() * 0.5, 0);
                    vun(nguc, Material.REDSTONE_BLOCK, 14);
                    Hinh.vo(plugin, nguc, Hinh.MAU_3D, 3, 0.7, 0.18f);
                }
            }
            if (t % 20 == 0) for (ItemDisplay g : gai)
                if (Math.random() < 0.25) g.getWorld().spawnParticle(Particle.SNOWFLAKE, g.getLocation(), 3, 0.3, 0.5, 0.3, 0.01);
            return true;
        }, () -> {
            moChu(chu);
            for (int i = 0; i < gai.size(); i++) {
                ItemDisplay g = gai.get(i);
                Location l = g.getLocation();
                if (i % 2 == 0) Hinh.vo(plugin, l, Hinh.MANH_3D, 4, 1.4, 0.5f);
                vun(l, Material.PACKED_ICE, 10);
                g.remove();
            }
            goc.getWorld().playSound(goc, Sound.BLOCK_GLASS_BREAK, 2f, 1.2f);
        });
    }

    private void moc(List<ItemDisplay> gai, Location cho, Vector h, Vector ngang, int ben, int d) {
        float co = (float) ((ben == 0 ? 1.1 : 0.7) + d * 0.05 + Math.random() * 0.3);
        Vector len = new Vector(0, 1, 0).add(h.clone().multiply(0.35)).add(ngang.clone().multiply(ben * 0.3)).normalize();
        Quaternionf q = Hinh.quay(len, ngang);
        ItemDisplay g = Hinh.tao(cho.clone().add(0, 0.05, 0), Math.random() < 0.5 ? Hinh.GAI_A : Hinh.GAI_B, q, 0.1f);
        gai.add(g);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Hinh.toi(g, cho.clone().add(len.clone().multiply(co * 0.95)), 3); // chân model nằm dưới tâm 1 đơn vị
            Hinh.doi(g, q, co, co, co, 3);
        }, 2L);
        vun(cho.clone().add(0, 0.2, 0), Material.PACKED_ICE, 12);
    }

    // ================= CHIÊU 4: KHIÊN BĂNG =================

    void khien(Player p, int form) {
        boKhien(p.getUniqueId());
        Khien k = new Khien();
        for (int i = 0; i < 3; i++) k.la.add(Hinh.tao(p.getLocation().add(0, 1, 0), Hinh.KHIEN_3D, new Quaternionf(), 0.1f));
        khien.put(p.getUniqueId(), k);
        Hinh.tran(plugin, p.getLocation(), Hinh.TRAN_BANG, 4f, 20);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_DIAMOND, 2f, 0.8f);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 2f, 1.2f);
        Hinh.chay(plugin, 600 + form * 100, t -> {
            if (khien.get(p.getUniqueId()) != k || k.la.isEmpty() || !p.isOnline() || p.isDead()) return false;
            if (!k.la.get(0).getWorld().equals(p.getWorld())) return false;
            if (t % 2 != 0) return true;
            int n = k.la.size();
            for (int i = 0; i < n; i++) {
                double a = t * 0.11 + Math.PI * 2 * i / n;
                Vector r = new Vector(Math.cos(a), 0, Math.sin(a));
                ItemDisplay la = k.la.get(i);
                Hinh.toi(la, p.getLocation().add(r.clone().multiply(1.35)).add(0, 1 + Math.sin(a * 2) * 0.1, 0), 2);
                Hinh.doi(la, Hinh.quay(Hinh.LEN, r.clone().crossProduct(Hinh.LEN)), 0.65f, 0.65f, 0.65f, 2);
                p.getWorld().spawnParticle(Particle.DUST, la.getLocation(), 2, 0.1, 0.35, 0.1, 0,
                        new Particle.DustOptions(Color.fromRGB(150, 225, 255), 0.8f));
                if (t % 10 == 0) p.getWorld().spawnParticle(Particle.SNOWFLAKE, la.getLocation(), 2, 0.15, 0.3, 0.15, 0.01);
            }
            return true;
        }, () -> {
            if (khien.remove(p.getUniqueId(), k)) k.la.forEach(Entity::remove);
        });
    }

    private void boKhien(UUID id) {
        Khien k = khien.remove(id);
        if (k != null) k.la.forEach(Entity::remove);
    }

    private void voKhien(Player p, Khien k) {
        ItemDisplay la = k.la.remove(k.la.size() - 1);
        Location l = la.getLocation();
        la.remove();
        Hinh.vo(plugin, l, Hinh.MANH_3D, 16, 2, 0.55f);
        Hinh.va(plugin, l, Hinh.CHOP_BANG, Hinh.VONG_BANG, 0, 1.4f);
        vun(l, Material.BLUE_ICE, 45);
        Hinh.vo(plugin, l, Hinh.TUYET_3D, 6, 2.5, 0.3f);
        Hinh.no(plugin, p.getLocation().add(0, 1, 0), Hinh.VONG_BANG, Hinh.nam(0), 1f, 6f, 10);
        l.getWorld().spawnParticle(Particle.ITEM, l, 30, 0.2, 0.3, 0.2, 0.18, new org.bukkit.inventory.ItemStack(Material.BLUE_ICE));
        p.getWorld().playSound(l, Sound.ITEM_SHIELD_BREAK, 1.5f, 1.2f);
        p.getWorld().playSound(l, Sound.BLOCK_GLASS_BREAK, 2f, 0.7f);
        p.sendActionBar("§b❄ Khiên băng vỡ, còn " + k.la.size());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDoKhien(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player p) || e.getDamage() <= 0) return;
        Khien k = khien.get(p.getUniqueId());
        if (k == null) return;
        long now = System.currentTimeMillis();
        if (now < k.mienDen) { e.setCancelled(true); return; } // một loạt đòn liền nhau chỉ tốn 1 khiên
        if (k.la.isEmpty()) return;
        e.setCancelled(true);
        k.mienDen = now + 500;
        voKhien(p, k);
        if (k.la.isEmpty()) Bukkit.getScheduler().runTaskLater(plugin, () -> khien.remove(p.getUniqueId(), k), 10L);
    }

    // ================= SỰ KIỆN =================

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDi(PlayerMoveEvent e) {
        if (!khoa.containsKey(e.getPlayer())) return;
        Location l = e.getFrom().clone();
        l.setYaw(e.getTo().getYaw());
        l.setPitch(e.getTo().getPitch());
        e.setTo(l);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onTuongTac(PlayerInteractEvent e) {
        if (khoa.containsKey(e.getPlayer())) { e.setCancelled(true); return; }
        if (e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK) {
            Runnable r = phongThuong.get(e.getPlayer().getUniqueId());
            if (r != null) r.run();
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDanh(EntityDamageByEntityEvent e) {
        if (dangGay) return;
        if (khoa.containsKey(e.getDamager())) { e.setCancelled(true); return; }
        if (e.getDamager() instanceof Player p && phongThuong.containsKey(p.getUniqueId())) {
            e.setCancelled(true);
            phongThuong.get(p.getUniqueId()).run();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPha(BlockBreakEvent e) {
        if (khoa.containsKey(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onNem(ProjectileLaunchEvent e) {
        if (e.getEntity().getShooter() instanceof Entity s && khoa.containsKey(s)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onNhat(EntityPickupItemEvent e) {
        if (khoa.containsKey(e.getItem()) || khoa.containsKey(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBo(PlayerDropItemEvent e) {
        if (khoa.containsKey(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onAn(PlayerItemConsumeEvent e) {
        if (khoa.containsKey(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void onThoat(PlayerQuitEvent e) {
        boThuong(e.getPlayer().getUniqueId());
        boKhien(e.getPlayer().getUniqueId());
        tra(e.getPlayer());
    }

    @EventHandler
    public void onTat(PluginDisableEvent e) {
        if (e.getPlugin() != plugin) return;
        new ArrayList<>(khoa.keySet()).forEach(this::tra);
        new ArrayList<>(khien.keySet()).forEach(this::boKhien);
        new ArrayList<>(thuongCam.keySet()).forEach(this::boThuong);
    }
}
