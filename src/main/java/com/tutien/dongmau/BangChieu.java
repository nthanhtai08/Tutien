package com.tutien.dongmau;

import com.tutien.TuTienPlugin;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;

import java.util.*;

/** 4 chiêu chủ động mới của Băng Giá. */
final class BangChieu implements Listener {
    interface Danh { void danh(Player p, LivingEntity t, double st, int skill, int form); }

    private record DongBang(Vector vanToc, boolean trongLuc, boolean ai, int ngoi) {}

    private record Thuong(ItemDisplay hinh, double st, int form) {}

    private final TuTienPlugin plugin;
    private final Danh danh;
    private final Map<UUID, Thuong> cam = new HashMap<>();
    private final Map<Entity, DongBang> dong = new HashMap<>();

    BangChieu(TuTienPlugin plugin, Danh danh) {
        this.plugin = plugin;
        this.danh = danh;
    }

    private void cham(LivingEntity t, int tick, int cap) {
        t.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, tick, cap));
        t.setFreezeTicks(t.getMaxFreezeTicks() + tick);
    }

    // ---------- Chiêu 1: Nhát Chém Lạnh Giá ----------
    void chem(Player p, double st, int form) {
        Vector h = p.getLocation().getDirection().setY(0);
        if (h.lengthSquared() < 0.01) h = new Vector(0, 0, 1);
        Vector huong = h.normalize(), ngang = Hinh.vuongGoc(huong);
        Location goc = p.getLocation().add(0, 1.2, 0);
        float dai = 7f + form;
        ItemDisplay kiem = Hinh.tao(goc.clone().add(0, 2, 0), Hinh.KIEM_BANG, Hinh.quay(Hinh.LEN, ngang), 0.2f);
        Hinh.no(plugin, goc.clone().add(0, 3, 0), Hinh.BONG_TUYET, Hinh.doiMat(huong), 0.5f, 6f, 12);
        p.getWorld().playSound(goc, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 2f, 0.6f);
        Set<UUID> trung = new HashSet<>();
        Hinh.chay(plugin, 30, t -> {
            if (!p.isOnline() || p.isDead() || !p.getWorld().equals(goc.getWorld())) return false;
            if (t == 1) Hinh.doi(kiem, Hinh.quay(Hinh.LEN, ngang), dai, dai, dai, 7); // ngưng tụ
            if (t < 10) return true;
            if (t <= 18) { // quét từ phải sang trái, mũi kiếm chúc xuống dần
                double a = Math.toRadians(85 - (t - 10) * 21.25);
                Vector mui = huong.clone().multiply(Math.cos(a)).add(ngang.clone().multiply(Math.sin(a))).setY(-0.08).normalize();
                Vector canh = mui.clone().crossProduct(Hinh.LEN);
                Location tam = goc.clone().add(mui.clone().multiply(dai * 0.55));
                Hinh.toi(kiem, tam, 1);
                Hinh.doi(kiem, Hinh.quay(mui, canh), dai, dai, dai, 1);
                Location vet = goc.clone().add(mui.clone().multiply(dai * 0.75));
                ItemDisplay v = Hinh.tao(vet, Hinh.VET_BANG, Hinh.quay(mui, canh), dai * 0.7f);
                Hinh.bo(plugin, v, 9 + (t - 10));
                Hinh.va(plugin, goc.clone().add(mui.clone().multiply(dai)), Hinh.CHOP_BANG, Hinh.VONG_BANG, 0, 1f);
                goc.getWorld().playSound(vet, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 2f, 0.5f);
                for (LivingEntity e : Hinh.quanh(p, goc, dai + 1)) {
                    Vector toi = e.getLocation().toVector().subtract(goc.toVector()).setY(0);
                    if (toi.length() > dai + 1 || toi.lengthSquared() < 0.01 || toi.angle(mui.clone().setY(0)) > 0.45
                            || !trung.add(e.getUniqueId())) continue;
                    danh.danh(p, e, st, 0, form);
                    cham(e, 100 + form * 20, 2);
                    Hinh.va(plugin, e.getLocation().add(0, 1, 0), Hinh.CHOP_BANG, Hinh.VONG_BANG, 0, 2f);
                    e.getWorld().playSound(e.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.5f, 0.7f);
                }
            }
            return true;
        }, kiem::remove);
    }

    // ---------- Chiêu 2: Đóng Băng Khung Hình ----------
    void dongKhung(Player p, int form) {
        int giay = 5 + form;
        Location tam = p.getLocation().add(0, 1, 0);
        List<ItemDisplay> hinh = new ArrayList<>();
        Set<Entity> cuaToi = new HashSet<>();
        Hinh.no(plugin, tam, Hinh.VONG_BANG, Hinh.nam(0), 1f, 22f, 10);
        Hinh.no(plugin, tam, Hinh.KHUNG_BANG, Hinh.doiMat(p.getLocation().getDirection()), 1f, 14f, 8);
        for (int i = 0; i < 16; i++) { // tường khung băng bao quanh vùng
            double a = Math.PI * 2 * i / 16;
            Vector r = new Vector(Math.cos(a), 0, Math.sin(a));
            hinh.add(Hinh.tao(tam.clone().add(r.clone().multiply(10)).add(0, 1, 0), Hinh.KHUNG_BANG, Hinh.doiMat(r), 3.9f));
        }
        for (int i = 0; i < 14; i++) { // bông tuyết đứng yên giữa không trung
            Location l = tam.clone().add(Vfx.ngau(9), Vfx.ngau(2) + 1.5, Vfx.ngau(9));
            hinh.add(Hinh.tao(l, Hinh.BONG_TUYET, Hinh.doiMat(new Vector(Vfx.ngau(1), 0, Vfx.ngau(1) + 0.01)),
                    0.4f + (float) Math.abs(Vfx.ngau(0.6))));
        }
        hinh.add(Hinh.tao(p.getLocation().add(0, 0.05, 0), Hinh.BONG_TUYET, Hinh.nam(0), 12f));
        p.getWorld().playSound(tam, Sound.BLOCK_GLASS_BREAK, 2f, 0.4f);
        p.getWorld().playSound(tam, Sound.BLOCK_BEACON_DEACTIVATE, 2f, 1.6f);
        Hinh.chay(plugin, giay * 20, t -> {
            if (!p.isOnline() || p.isDead()) return false;
            for (Entity e : tam.getWorld().getNearbyEntities(tam, 10, 10, 10)) {
                if (e == p || e instanceof Display || e instanceof ArmorStand || e.hasMetadata("NPC") || dong.containsKey(e)
                        || e.getLocation().distanceSquared(tam) > 100) continue;
                if (e instanceof LivingEntity && !Hinh.hopLe(p, e)) continue;
                if (e instanceof Player o && !Hinh.hopLe(p, o)) continue;
                dong.put(e, new DongBang(e.getVelocity(), e.hasGravity(), e instanceof LivingEntity l && l.hasAI(),
                        e instanceof TNTPrimed tnt ? tnt.getFuseTicks() : 0));
                cuaToi.add(e);
                e.setGravity(false);
                if (e instanceof LivingEntity l && !(e instanceof Player)) l.setAI(false);
                hinh.add(Hinh.tao(e.getLocation().add(0, e.getHeight() / 2, 0), Hinh.KHUNG_BANG,
                        Hinh.doiMat(p.getLocation().toVector().subtract(e.getLocation().toVector()).setY(0.001)),
                        (float) Math.max(0.8, e.getHeight() + 0.4)));
            }
            for (Entity e : cuaToi) {
                if (!e.isValid()) continue;
                e.setVelocity(new Vector());
                if (e instanceof TNTPrimed tnt) tnt.setFuseTicks(dong.get(e).ngoi());
                if (e instanceof LivingEntity l) l.setFreezeTicks(l.getMaxFreezeTicks());
            }
            return true;
        }, () -> {
            cuaToi.forEach(this::ra);
            hinh.forEach(d -> {
                if (d.isValid()) Hinh.no(plugin, d.getLocation(), Hinh.CHOP_BANG, d.getTransformation().getLeftRotation(), 1.5f, 0.1f, 6);
                d.remove();
            });
            tam.getWorld().playSound(tam, Sound.BLOCK_GLASS_BREAK, 2f, 1.3f);
        });
    }

    private void ra(Entity e) {
        DongBang d = dong.remove(e);
        if (d == null) return;
        e.setGravity(d.trongLuc());
        if (e instanceof LivingEntity l && !(e instanceof Player)) l.setAI(d.ai());
        e.setVelocity(d.vanToc());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDi(PlayerMoveEvent e) {
        if (!dong.containsKey(e.getPlayer())) return;
        Location l = e.getFrom().clone();
        l.setYaw(e.getTo().getYaw());
        l.setPitch(e.getTo().getPitch());
        e.setTo(l);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onTuongTac(PlayerInteractEvent e) {
        if (dong.containsKey(e.getPlayer())) { e.setCancelled(true); return; }
        if (e.getAction() == Action.LEFT_CLICK_AIR || e.getAction() == Action.LEFT_CLICK_BLOCK) phong(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDanhDong(EntityDamageByEntityEvent e) {
        if (dong.containsKey(e.getDamager())) { e.setCancelled(true); return; }
        if (e.getDamager() instanceof Player p && cam.containsKey(p.getUniqueId())) {
            e.setCancelled(true);
            phong(p);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPha(BlockBreakEvent e) {
        if (dong.containsKey(e.getPlayer())) e.setCancelled(true);
    }

    // ---------- Chiêu 3: Thương Băng ----------
    void camThuong(Player p, double st, int form) {
        huy(p);
        ItemDisplay d = Hinh.tao(tayCam(p), Hinh.THUONG_BANG, Hinh.quay(p.getLocation().getDirection(), Hinh.vuongGoc(p.getLocation().getDirection())), 0.1f);
        cam.put(p.getUniqueId(), new Thuong(d, st, form));
        Hinh.no(plugin, tayCam(p), Hinh.BONG_TUYET, Hinh.doiMat(p.getLocation().getDirection()), 2.5f, 0.2f, 12);
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 2f, 0.6f);
        p.sendActionBar("§b❄ Thương đã tụ: bấm đánh để phóng");
        Hinh.chay(plugin, 300, t -> {
            Thuong th = cam.get(p.getUniqueId());
            if (th == null || th.hinh() != d || !p.isOnline() || p.isDead()) return false;
            if (!d.getWorld().equals(p.getWorld())) return false;
            Vector h = p.getEyeLocation().getDirection();
            Hinh.toi(d, tayCam(p), 2);
            float co = Math.min(3f, 0.2f + t * 0.25f);
            Hinh.doi(d, Hinh.quay(h, Hinh.vuongGoc(h)), co, co, co, 2);
            if (t % 12 == 0) Hinh.no(plugin, tayCam(p), Hinh.VONG_BANG, Hinh.doiMat(h), 0.2f, 1.2f, 8);
            return true;
        }, () -> {
            d.remove();
            Thuong th = cam.get(p.getUniqueId());
            if (th != null && th.hinh() == d) cam.remove(p.getUniqueId());
        });
    }

    private Location tayCam(Player p) {
        Vector h = p.getEyeLocation().getDirection();
        return p.getEyeLocation().add(Hinh.vuongGoc(h).multiply(0.7)).add(0, -0.35, 0).add(h.multiply(0.5));
    }

    private void huy(Player p) {
        Thuong th = cam.remove(p.getUniqueId());
        if (th != null) th.hinh().remove();
    }

    private void phong(Player p) {
        Thuong th = cam.remove(p.getUniqueId());
        if (th == null) return;
        th.hinh().remove();
        Location mat = p.getEyeLocation();
        Vector h = mat.getDirection().normalize();
        Location vt = mat.clone().add(h);
        Quaternionf q = Hinh.quay(h, Hinh.vuongGoc(h));
        ItemDisplay d = Hinh.tao(vt, Hinh.THUONG_BANG, q, 3.5f);
        p.getWorld().playSound(vt, Sound.ITEM_TRIDENT_THROW, 2f, 0.7f);
        Hinh.chay(plugin, 30, t -> {
            if (!p.isOnline() || !vt.getWorld().equals(p.getWorld())) return false;
            var hit = vt.getWorld().rayTrace(vt, h, 2.5, FluidCollisionMode.NEVER, true, 0.5, e -> Hinh.hopLe(p, e));
            if (hit != null) {
                Location cho = hit.getHitPosition().toLocation(vt.getWorld());
                ghim(p, cho, hit.getHitEntity() instanceof LivingEntity l ? l : null, th);
                return false;
            }
            vt.add(h.clone().multiply(2.5));
            Hinh.toi(d, vt, 1);
            Hinh.no(plugin, vt.clone(), Hinh.VONG_BANG, Hinh.doiMat(h), 0.4f, 2.2f, 6);
            return true;
        }, d::remove);
    }

    private void ghim(Player p, Location cho, LivingEntity t, Thuong th) {
        Location chan = t != null ? t.getLocation() : cho;
        var dat = chan.getWorld().rayTraceBlocks(chan.clone().add(0, 0.5, 0), new Vector(0, -1, 0), 20, FluidCollisionMode.NEVER, true);
        if (dat != null) chan = dat.getHitPosition().toLocation(chan.getWorld());
        Location nen = chan;
        if (t != null) {
            danh.danh(p, t, th.st(), 2, th.form());
            t.teleport(nen.clone().setDirection(t.getLocation().getDirection()));
            cham(t, 60, 6);
        }
        Vector xuong = new Vector(0.15, -1, 0.1).normalize();
        ItemDisplay giua = Hinh.tao(nen.clone().add(0, 1.4, 0), Hinh.THUONG_BANG, Hinh.quay(xuong, Hinh.vuongGoc(xuong)), 3.5f);
        Hinh.bo(plugin, giua, 50);
        Hinh.va(plugin, nen.clone().add(0, 0.3, 0), Hinh.CHOP_BANG, Hinh.VONG_BANG, 0, 3f);
        Hinh.no(plugin, nen.clone().add(0, 0.05, 0), Hinh.BONG_TUYET, Hinh.nam(0), 1f, 7f, 10);
        cho.getWorld().playSound(nen, Sound.ITEM_TRIDENT_HIT_GROUND, 2f, 0.6f);
        int n = 7 + th.form();
        for (int i = 0; i < n; i++) { // thương xung quanh hiện ra, ngắm, rồi lao vào
            double a = Math.PI * 2 * i / n;
            Location tu = nen.clone().add(Math.cos(a) * 4.5, 3 + Vfx.ngau(1), Math.sin(a) * 4.5);
            Location dich = nen.clone().add(0, 1, 0);
            Vector h = dich.toVector().subtract(tu.toVector()).normalize();
            int cho_ = 12 + i * 2;
            ItemDisplay d = Hinh.tao(tu, Hinh.THUONG_BANG, Hinh.quay(h, Hinh.vuongGoc(h)), 0.1f);
            Hinh.chay(plugin, cho_ + 6, tick -> {
                if (tick == 1) Hinh.doi(d, Hinh.quay(h, Hinh.vuongGoc(h)), 2.6f, 2.6f, 2.6f, 5);
                if (tick == cho_) Hinh.toi(d, dich.clone().subtract(h.clone().multiply(1.1)), 3);
                if (tick == cho_ + 3) {
                    Hinh.va(plugin, dich, Hinh.CHOP_BANG, Hinh.VONG_BANG, 0, 1.2f);
                    dich.getWorld().playSound(dich, Sound.BLOCK_GLASS_BREAK, 1f, 1.4f);
                    for (LivingEntity e : Hinh.quanh(p, dich, 2)) {
                        e.setNoDamageTicks(0);
                        danh.danh(p, e, th.st() * 0.2, 2, th.form());
                    }
                }
                return true;
            }, () -> Hinh.bo(plugin, d, 20));
        }
    }

    // ---------- Chiêu 4: Sự Tuyệt Vọng Của Băng Giá ----------
    void tuyetVong(Player p, double st, int form) {
        Location tam = p.getLocation();
        List<ItemDisplay> may = new ArrayList<>(), tuyet = new ArrayList<>();
        for (int i = 0; i < 70; i++) {
            Location l = tam.clone().add(Vfx.ngau(14), 0.3 + Math.random() * 7, Vfx.ngau(14));
            tuyet.add(Hinh.tao(l, Hinh.BONG_TUYET, Hinh.doiMat(new Vector(Vfx.ngau(1), Vfx.ngau(0.3), Vfx.ngau(1) + 0.01)),
                    0.25f + (float) Math.random() * 0.8f));
        }
        for (int i = 0; i < 5; i++)
            may.add(Hinh.tao(tam.clone().add(0, 9 + i * 0.3, 0), i % 2 == 0 ? Hinh.VONG_BANG : Hinh.BONG_TUYET, Hinh.nam(i), 12f + i * 5));
        p.getWorld().playSound(tam, Sound.ITEM_ELYTRA_FLYING, 2f, 0.5f);
        Hinh.chay(plugin, 100, t -> {
            if (!p.isOnline() || !tam.getWorld().equals(p.getWorld())) return false;
            if (t % 2 == 0) for (ItemDisplay d : tuyet) { // gió cuốn xoáy
                Vector r = d.getLocation().toVector().subtract(tam.toVector());
                double y = r.getY() - 0.35;
                r.rotateAroundY(0.14);
                r.setY(y < 0.2 ? 7 : y);
                Hinh.toi(d, tam.clone().add(r), 2);
            }
            if (t % 4 == 0) for (int i = 0; i < may.size(); i++)
                Hinh.doi(may.get(i), Hinh.nam(t * 0.05 * (i % 2 == 0 ? 1 : -1) + i), 12f + i * 5, 12f + i * 5, 12f + i * 5, 4);
            List<LivingEntity> ds = Hinh.quanh(p, tam, 15);
            if (t % 12 == 0) for (LivingEntity e : ds) {
                e.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 40, 0));
                cham(e, 30, 1);
                Location dich = e.getLocation().add(0, 1, 0);
                Location tu = dich.clone().add(Vfx.ngau(4), 6, Vfx.ngau(4));
                Vector h = dich.toVector().subtract(tu.toVector()).normalize();
                ItemDisplay th = Hinh.tao(tu, Hinh.THUONG_BANG, Hinh.quay(h, Hinh.vuongGoc(h)), 2.4f);
                Hinh.chay(plugin, 7, k -> {
                    if (k == 2) Hinh.toi(th, dich.clone().subtract(h.clone().multiply(0.8)), 4);
                    return true;
                }, () -> {
                    Hinh.va(plugin, dich, Hinh.CHOP_BANG, Hinh.VONG_BANG, 0, 1.2f);
                    if (p.isOnline() && Hinh.hopLe(p, e)) {
                        e.setNoDamageTicks(0);
                        danh.danh(p, e, st, 3, form);
                    }
                    Hinh.bo(plugin, th, 8);
                });
                dich.getWorld().playSound(dich, Sound.ITEM_TRIDENT_RIPTIDE_1, 0.7f, 1.6f);
            }
            return true;
        }, () -> {
            tuyet.forEach(Entity::remove);
            may.forEach(Entity::remove);
        });
    }

    @EventHandler
    public void onThoat(PlayerQuitEvent e) {
        huy(e.getPlayer());
        ra(e.getPlayer());
    }

    @EventHandler
    public void onTat(PluginDisableEvent e) {
        if (e.getPlugin() == plugin) new ArrayList<>(dong.keySet()).forEach(this::ra);
    }
}
