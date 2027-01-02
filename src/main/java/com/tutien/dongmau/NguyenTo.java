package com.tutien.dongmau;

import org.bukkit.block.Block;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.PlayerInventory;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import com.tutien.compat.Compat;

import java.util.List;
import java.util.Locale;

/** Chiêu hệ Hỏa, Điện, Thiên Sứ, Phong. Lấy vật phẩm bằng /he (quyền tutien.admin), chuột phải để tung. */
final class NguyenTo implements Listener {
    private enum He {
        HOA("§c§lHỏa Thiên Thạch", Material.BLAZE_ROD, 15),
        DIEN("§e§lLôi Liên Hoàn", Material.LIGHTNING_ROD, 12),
        THIEN("§f§lThiên Sứ Giáng Trần", Material.FEATHER, 30),
        PHONG("§9§lCửu Thiên Thần Lôi", Material.PHANTOM_MEMBRANE, 15),
        CONG("§d§lVạn Môn Trận", Material.AMETHYST_SHARD, 25);

        final String ten;
        final Material vat;
        final int hoi;

        He(String ten, Material vat, int hoi) {
            this.ten = ten;
            this.vat = vat;
            this.hoi = hoi;
        }
    }

    private final Plugin plugin;
    private final NamespacedKey khoa;

    NguyenTo(Plugin plugin) {
        this.plugin = plugin;
        this.khoa = new NamespacedKey(plugin, "he_nguyen_to");
        this.khoaManh = new NamespacedKey(plugin, "he_manh");
        // Mỗi 5 phút, mỗi người chơi có 15% thấy một mảnh nằm trên mặt đất gần mình.
        Bukkit.getScheduler().runTaskTimer(plugin, this::raiManh, 6000L, 6000L);
    }

    private static final int SO_MANH = 32; // số mảnh cùng hệ để ghép 1 vật phẩm
    private final NamespacedKey khoaManh;

    private ItemStack taoDo(He he) {
        ItemStack vp = taoVat(he);
        ItemMeta m = vp.getItemMeta();
        m.setDisplayName(he.ten);
        m.getPersistentDataContainer().set(khoa, PersistentDataType.STRING, he.name());
        vp.setItemMeta(m);
        return vp;
    }

    private ItemStack taoManh(He he) {
        ItemStack vp = new ItemStack(Material.PRISMARINE_SHARD);
        ItemMeta m = vp.getItemMeta();
        m.setDisplayName("§fMảnh " + he.ten);
        m.setLore(List.of("§7Gom đủ " + SO_MANH + " mảnh rồi chuột phải để ghép."));
        m.setCustomModelData(930101 + he.ordinal());
        m.getPersistentDataContainer().set(khoaManh, PersistentDataType.STRING, he.name());
        vp.setItemMeta(m);
        return vp;
    }

    private ItemStack manhNgauNhien() {
        He[] ds = He.values();
        return taoManh(ds[ThreadLocalRandom.current().nextInt(ds.length)]);
    }

    private String heCuaManh(ItemStack i) {
        return i == null || !i.hasItemMeta() ? null
                : i.getItemMeta().getPersistentDataContainer().get(khoaManh, PersistentDataType.STRING);
    }

    /** Quái từ lồng spawn không rơi mảnh, tránh đứng một chỗ cày. */
    @EventHandler(ignoreCancelled = true)
    public void onSinh(CreatureSpawnEvent e) {
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER) e.getEntity().addScoreboardTag("tt_long_spawn");
    }

    @EventHandler
    public void onChet(EntityDeathEvent e) {
        LivingEntity quai = e.getEntity();
        if (!(quai instanceof Enemy) || quai.getKiller() == null || quai.getScoreboardTags().contains("tt_long_spawn")) return;
        if (ThreadLocalRandom.current().nextDouble() < 0.20) e.getDrops().add(manhNgauNhien());
    }

    private void raiManh() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Player p : Bukkit.getOnlinePlayers()) {
            World w = p.getWorld();
            if (p.getGameMode() != GameMode.SURVIVAL || w.getEnvironment() != World.Environment.NORMAL
                    || r.nextDouble() >= 0.15) continue;
            double goc = r.nextDouble(Math.PI * 2), xa = r.nextDouble(8, 20);
            int x = (int) Math.floor(p.getLocation().getX() + Math.cos(goc) * xa);
            int z = (int) Math.floor(p.getLocation().getZ() + Math.sin(goc) * xa);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            Block dat = w.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            if (!dat.getType().isSolid()) continue;
            w.dropItem(dat.getLocation().add(0.5, 1.2, 0.5), manhNgauNhien()).setGlowing(true);
            p.sendMessage("§bCó mảnh nguyên tố đang phát sáng trên mặt đất gần bạn!");
        }
    }

    @EventHandler
    public void onGhep(PlayerInteractEvent e) {
        String ten = heCuaManh(e.getItem());
        if (ten == null || e.getHand() != EquipmentSlot.HAND
                || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        PlayerInventory tui = p.getInventory();
        ItemStack[] o = tui.getStorageContents();
        int co = 0;
        for (ItemStack i : o) if (ten.equals(heCuaManh(i))) co += i.getAmount();
        if (co < SO_MANH) {
            p.sendMessage("§cBạn có " + co + "/" + SO_MANH + " mảnh.");
            return;
        }
        int can = SO_MANH;
        for (int n = 0; n < o.length && can > 0; n++) {
            if (!ten.equals(heCuaManh(o[n]))) continue;
            int lay = Math.min(can, o[n].getAmount());
            can -= lay;
            o[n].setAmount(o[n].getAmount() - lay);
        }
        tui.setStorageContents(o);
        He he = He.valueOf(ten);
        for (ItemStack du : tui.addItem(taoDo(he)).values()) p.getWorld().dropItem(p.getLocation(), du);
        p.sendMessage("§aĐã ghép thành công " + he.ten);
    }

    /** Không cho đem mảnh hoặc đồ hệ đi chế tạo kiểu thường. */
    @EventHandler
    public void onCheTao(PrepareItemCraftEvent e) {
        for (ItemStack i : e.getInventory().getMatrix()) {
            if (i != null && i.hasItemMeta() && (heCuaManh(i) != null
                    || i.getItemMeta().getPersistentDataContainer().has(khoa, PersistentDataType.STRING))) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler
    public void onLenh(PlayerCommandPreprocessEvent e) {
        String[] a = e.getMessage().toLowerCase(Locale.ROOT).split(" ");
        if (!a[0].equals("/he") || !e.getPlayer().hasPermission("tutien.admin")) return;
        e.setCancelled(true);
        for (He he : He.values()) {
            if (a.length > 1 && !a[1].equalsIgnoreCase(he.name())) continue;
            e.getPlayer().getInventory().addItem(taoDo(he));
        }
        e.getPlayer().sendMessage("§aDùng: /he [hoa|dien|thien|phong|cong]. Chuột phải để tung chiêu.");
    }

    @EventHandler
    public void onDung(PlayerInteractEvent e) {
        ItemStack vp = e.getItem();
        if (e.getHand() != EquipmentSlot.HAND || vp == null || !vp.hasItemMeta()
                || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        String ten = vp.getItemMeta().getPersistentDataContainer().get(khoa, PersistentDataType.STRING);
        if (ten == null) return;
        e.setCancelled(true);
        He he = He.valueOf(ten);
        Player p = e.getPlayer();
        if (p.hasCooldown(he.vat)) return;
        LivingEntity muc = chiDinh(p);
        if (he == He.PHONG && muc == null) {
            p.sendActionBar("§cHãy ngắm thẳng vào mục tiêu (tối đa 30 ô).");
            return;
        }
        ItemMeta ten2 = vp.getItemMeta();
        ten2.setDisplayName(he.ten); // cập nhật tên đồ cũ
        vp.setItemMeta(ten2);
        p.setCooldown(he.vat, he.hoi * 20);
        p.sendActionBar(he.ten + " §7· sát thương +" + Math.round((heSo(p) - 1) * 100) + "%");
        vongTran(p, he);
        switch (he) {
            case HOA -> hoa(p, muc);
            case DIEN -> dien(p, muc);
            case THIEN -> thien(p, muc);
            case PHONG -> thienLoi(p, muc);
            case CONG -> cong(p, muc);
        }
    }

    /** Vật phẩm hệ: texture lấy từ resource pack qua CustomModelData (930001-930005). */
    private static ItemStack taoVat(He he) {
        ItemStack vp = new ItemStack(he.vat);
        ItemMeta m = vp.getItemMeta();
        m.setCustomModelData(930001 + he.ordinal());
        vp.setItemMeta(m);
        return vp;
    }

    /** Trận đồ khối 3D nở ra dưới chân khi tung chiêu. */
    private void vongTran(Player p, He he) {
        Location tam = p.getLocation().add(0, 0.2, 0);
        int vong = switch (he) {
            case HOA -> Hinh.VONG_LUA;
            case DIEN, PHONG -> Hinh.VONG_LOI;
            case THIEN -> Hinh.VONG_3D;
            case CONG -> Hinh.CONG_TIM;
        };
        Hinh.no(plugin, tam, vong, Hinh.nam(0), 0.5f, 5f, 12);
        Hinh.no(plugin, tam.clone().add(0, 0.25, 0), vong, Hinh.nam(1), 0.3f, 3f, 16);
    }

    /** Hiện một model 3D xoay dần tại chỗ (hoặc bám theo "tam"), nở ra rồi thu lại. */
    private void xoay(java.util.function.Supplier<Location> tam, int model, float co, int tick, double tocDo) {
        // mây giữ đáy hướng xuống, cổng và vòng thì nằm ngang
        java.util.function.DoubleFunction<Quaternionf> huong =
                g -> model == Hinh.MAY_LOI ? new Quaternionf().rotationY((float) g) : Hinh.nam(g);
        ItemDisplay d = Hinh.tao(tam.get(), model, huong.apply(0), 0.2f);
        d.setTeleportDuration(2);
        Hinh.chay(plugin, tick, t -> {
            if (!d.isValid()) return false;
            if (t % 2 == 0) {
                d.teleport(tam.get());
                float s = t > tick - 8 ? co * Math.max(0.05f, (tick - t) / 8f) : co * Math.min(1f, 0.2f + t / 10f);
                Hinh.doi(d, huong.apply(t * tocDo), s, s, s, 2);
            }
            return true;
        }, d::remove);
    }

    private static Location phang(Location l) {
        l.setYaw(0);
        l.setPitch(0);
        return l;
    }

    // ===== CỨ ĐÁNH LÀ TĂNG SÁT THƯƠNG =====
    private static final double CONG_MOI_DON = 0.02, CONG_TOI_DA = 1.0;
    private static final long GIU_CHUOI = 10_000;
    private final java.util.Map<java.util.UUID, double[]> chuoi = new java.util.HashMap<>(); // {thưởng, lúc đánh cuối}

    private double heSo(Player p) {
        double[] c = chuoi.get(p.getUniqueId());
        return c == null || System.currentTimeMillis() - c[1] > GIU_CHUOI ? 1 : 1 + c[0];
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCongDon(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity t)
                || t instanceof ArmorStand || e.getDamage() <= 0) return;
        double thuong = Math.min(CONG_TOI_DA, heSo(p) - 1 + CONG_MOI_DON);
        chuoi.put(p.getUniqueId(), new double[]{thuong, System.currentTimeMillis()});
    }

    @EventHandler
    public void onRoi(PlayerQuitEvent e) {
        chuoi.remove(e.getPlayer().getUniqueId());
    }

    private static boolean hopLe(Player p, LivingEntity x) {
        if (x == p || x.isDead() || x instanceof ArmorStand || x.hasMetadata("NPC") || x.isInvulnerable()
                || (x instanceof Tameable t && p.equals(t.getOwner()))) return false;
        return !(x instanceof Player o) || (p.getWorld().getPVP() && o.getGameMode() != GameMode.CREATIVE
                && o.getGameMode() != GameMode.SPECTATOR);
    }

    /** Mục tiêu đang được ngắm, không xuyên tường. */
    private static LivingEntity chiDinh(Player p) {
        var hit = p.getWorld().rayTrace(p.getEyeLocation(), p.getEyeLocation().getDirection(), 30,
                FluidCollisionMode.NEVER, true, 0.6, x -> x instanceof LivingEntity l && hopLe(p, l));
        return hit != null && hit.getHitEntity() instanceof LivingEntity l ? l : null;
    }

    private void danh(Player p, LivingEntity x, double goc) {
        if (!p.isOnline() || x.isDead() || !x.getWorld().equals(p.getWorld())) return;
        x.setNoDamageTicks(0);
        x.damage(goc * heSo(p), p);
    }

    private void sau(long tick, Runnable r) {
        Bukkit.getScheduler().runTaskLater(plugin, r, tick);
    }

    // ===== CỬU THIÊN THẦN LÔI: 15 đạo sét dồn vào một mục tiêu =====
    private void thienLoi(Player p, LivingEntity muc) {
        World w = muc.getWorld();
        Location[] chanCuoi = {phang(muc.getLocation())}; // giữ vị trí cũ nếu mục tiêu biến mất
        java.util.function.Supplier<Location> chan = () -> {
            if (!muc.isDead() && muc.getWorld().equals(w)) chanCuoi[0] = phang(muc.getLocation());
            return chanCuoi[0].clone();
        };
        // mây sấm khối 3D thay cho khói
        xoay(() -> chan.get().add(0, 11.5, 0), Hinh.MAY_LOI, 7f, 75, 0.03);
        xoay(() -> chan.get().add(0, 10, 0), Hinh.CONG_TIM, 6f, 75, 0.18);
        xoay(() -> chan.get().add(0, 0.15, 0), Hinh.VONG_LOI, 5f, 75, -0.1);
        for (int i = 0; i < 15; i++) {
            int dao = i;
            sau(8 + i * 4L, () -> {
                if (muc.isDead() || !muc.getWorld().equals(w) || !p.isOnline()) return;
                Location dich = muc.getLocation().add(0, muc.getHeight() / 2, 0);
                Location tu = chan.get().add(Vfx.ngau(3), 10.5, Vfx.ngau(3));
                Hinh.noi(plugin, tu, dich, dao % 3 == 0 ? Hinh.SET_VANG : Hinh.SET_XANH, dao == 14 ? 6f : 2.6f, 6);
                Hinh.no(plugin, chan.get().add(0, 0.25, 0), Hinh.VONG_LOI, Hinh.nam(dao), 0.5f, 3f + dao % 3, 7);
                w.spawnParticle(Particle.ELECTRIC_SPARK, dich, 25, 0.3, 0.5, 0.3, 0.9);
                w.playSound(dich, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.5f, 1.2f);
                if (dao == 14) { // đạo cuối nổ lớn: sét chụm từ bốn phía
                    for (int k = 0; k < 4; k++) {
                        double a = k * Math.PI / 2;
                        Hinh.noi(plugin, chan.get().add(Math.cos(a) * 4, 10, Math.sin(a) * 4), dich, Hinh.SET_XANH, 3.5f, 10);
                    }
                    Hinh.va(plugin, dich, Hinh.CHOP_VANG, Hinh.VONG_LOI, Hinh.NUT_3D, 5f);
                    w.playSound(dich, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 4f, 0.5f);
                }
                danh(p, muc, dao == 14 ? 8 : 3);
            });
        }
    }

    /** 10 cổng 3D vây quanh người chơi, lần lượt bắn tinh thể vào địch. */
    private void cong(Player p, LivingEntity chon) {
        World w = p.getWorld();
        Location goc = p.getLocation();
        List<LivingEntity> dich = chon != null ? List.of(chon) : quanh(p, goc, 24);
        Location ngam = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(15));
        Location[] cua = new Location[10];
        ItemDisplay[] hinh = new ItemDisplay[10];
        Vector[] huong = new Vector[10];
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5;
            cua[i] = phang(goc.clone().add(Math.cos(a) * 5, 2.5 + (i % 2) * 2, Math.sin(a) * 5));
            huong[i] = new Vector(Math.cos(a), 0, Math.sin(a));
            hinh[i] = Hinh.tao(cua[i], Hinh.CONG_TIM, Hinh.doiMat(huong[i]), 0.1f);
        }
        w.playSound(goc, Sound.BLOCK_END_PORTAL_SPAWN, 1f, 1.6f);
        Hinh.chay(plugin, 100, t -> {
            if (!p.isOnline() || p.isDead() || !p.getWorld().equals(w)) return false;
            if (t % 2 == 1) // cổng mở dần, xoay quanh trục của nó, cuối cùng khép lại
                for (int i = 0; i < 10; i++) {
                    float s = 3f * Math.max(0.05f, Math.min(1f, Math.min(t / 18f, (100 - t) / 10f)));
                    Vector ngang = Hinh.vuongGoc(huong[i]);
                    Vector len = ngang.clone().crossProduct(huong[i]).normalize();
                    double g = t * 0.14 * (i % 2 == 0 ? 1 : -1);
                    Hinh.doi(hinh[i], Hinh.quay(len.clone().multiply(Math.cos(g)).add(ngang.clone().multiply(Math.sin(g))),
                            ngang.clone().multiply(Math.cos(g)).subtract(len.clone().multiply(Math.sin(g)))), s, s, s, 2);
                }
            if (t >= 25 && (t - 25) % 3 == 0 && (t - 25) / 3 < 20) {
                int lan = (t - 25) / 3, i = lan % 10;
                List<LivingEntity> song = dich.stream().filter(x -> !x.isDead() && x.getWorld().equals(w)).toList();
                LivingEntity muc = song.isEmpty() ? null : song.get(lan % song.size());
                ban(p, cua[i].clone(), muc, ngam);
            }
            return true;
        }, () -> {
            for (ItemDisplay d : hinh) d.remove();
        });
    }

    private void ban(Player p, Location tu, LivingEntity muc, Location ngam) {
        World w = tu.getWorld();
        w.playSound(tu, Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.5f, 1.4f);
        ItemDisplay dan = Hinh.tao(tu, Hinh.DAN_TIM, Hinh.nam(0), 1.4f);
        dan.setTeleportDuration(1);
        Location o = tu.clone();
        Hinh.chay(plugin, 31, t -> {
            Location den = muc != null && muc.getWorld().equals(w)
                    ? muc.getLocation().add(0, muc.getHeight() / 2, 0) : ngam;
            Vector v = den.toVector().subtract(o.toVector());
            if (v.length() <= 1.8 || t >= 30) {
                Hinh.va(plugin, o, Hinh.CHOP_KO, Hinh.VONG_LOI, 0, 2.2f);
                Hinh.vo(plugin, o, Hinh.DAN_TIM, 5, 2.2, 0.7f);
                w.playSound(o, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.5f);
                for (LivingEntity x : quanh(p, o, 2.5)) danh(p, x, 3);
                return false;
            }
            Vector buoc = v.normalize().multiply(1.5);
            o.add(buoc);
            dan.teleport(o);
            Hinh.doi(dan, Hinh.quay(buoc, Hinh.vuongGoc(buoc).rotateAroundAxis(buoc.clone().normalize(), t * 0.9)),
                    1.4f, 1.9f, 1.4f, 1);
            w.spawnParticle(Particle.END_ROD, o, 2, 0.05, 0.05, 0.05, 0);
            return true;
        }, dan::remove);
    }

    private static List<LivingEntity> quanh(Player p, Location tam, double r) {
        return tam.getWorld().getNearbyEntities(tam, r, r, r).stream()
                .filter(x -> x instanceof LivingEntity && x != p && !(x instanceof ArmorStand)
                        && hopLe(p, (LivingEntity) x))
                .map(x -> (LivingEntity) x).toList();
    }

    // ===== MƯA THIÊN THẠCH: 14 viên nhỏ rồi 1 viên khổng lồ =====
    private void hoa(Player p, LivingEntity muc) {
        var hit = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 30);
        Location diem = hit != null ? hit.getHitPosition().toLocation(p.getWorld())
                : p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(20));
        World w = p.getWorld();
        java.util.function.Supplier<Location> tam = () -> // bám theo mục tiêu nếu có
                phang(muc != null && !muc.isDead() && muc.getWorld().equals(w) ? muc.getLocation() : diem.clone());
        // cổng lửa 3D trên trời và trận lửa dưới đất
        xoay(() -> tam.get().add(0, 16, 0), Hinh.CONG_DO, 13f, 90, 0.16);
        xoay(() -> tam.get().add(0, 16.6, 0), Hinh.CONG_DO, 8f, 90, -0.24);
        xoay(() -> tam.get().add(0, 0.2, 0), Hinh.VONG_LUA, 12f, 90, 0.07);
        w.playSound(diem, Sound.BLOCK_PORTAL_TRIGGER, 0.6f, 1.6f);
        for (int i = 0; i < 15; i++) {
            boolean cuoi = i == 14;
            sau(10 + i * 4L + (cuoi ? 10 : 0), () -> {
                Location c = tam.get();
                if (!cuoi) c.add(Vfx.ngau(3.5), 0, Vfx.ngau(3.5));
                thienThach(p, c, cuoi);
            });
        }
    }

    private void thienThach(Player p, Location dich, boolean lon) {
        World w = dich.getWorld();
        float co = lon ? 5f : 2f;
        Vector lech = new Vector(Vfx.ngau(4), 16, Vfx.ngau(4));
        // trục +Y của model là đuôi lửa, trỏ ngược hướng rơi
        Location o = dich.clone().add(lech);
        ItemDisplay da = Hinh.tao(o, Hinh.CAU_LUA, Hinh.quay(lech, Hinh.vuongGoc(lech)), co);
        da.setTeleportDuration(1);
        w.playSound(o, Sound.ITEM_FIRECHARGE_USE, lon ? 4f : 1.5f, 0.6f);
        Hinh.chay(plugin, 13, t -> {
            if (t < 12) {
                Location vt = dich.clone().add(lech.clone().multiply(1 - (t + 1) / 12.0));
                da.teleport(vt);
                Vector ngang = Hinh.vuongGoc(lech).rotateAroundAxis(lech.clone().normalize(), t * 0.6);
                Hinh.doi(da, Hinh.quay(lech, ngang), co, co, co, 1);
                w.spawnParticle(Particle.FLAME, vt.add(lech.clone().multiply(0.05)), lon ? 8 : 3, 0.2, 0.2, 0.2, 0.02);
                return true;
            }
            da.remove();
            Location no = dich.clone().add(0, 0.6, 0);
            Hinh.va(plugin, no, Hinh.CHOP_VANG, Hinh.VONG_LUA, Hinh.NUT_DO, lon ? 7f : 2.6f);
            Hinh.vo(plugin, no, Hinh.CAU_LUA, lon ? 14 : 4, lon ? 6 : 2.5, lon ? 1.4f : 0.7f);
            if (lon) Hinh.no(plugin, dich.clone().add(0, 0.4, 0), Hinh.VONG_LUA, Hinh.nam(0), 1f, 18f, 12);
            w.spawnParticle(Particle.FLAME, dich, lon ? 80 : 20, 0.3, 0.3, 0.3, lon ? 0.6 : 0.25);
            w.spawnParticle(Particle.LAVA, dich, lon ? 20 : 4, 1, 0.3, 1);
            w.playSound(dich, Sound.ENTITY_GENERIC_EXPLODE, lon ? 4f : 1.5f, lon ? 0.5f : 1f);
            for (LivingEntity x : quanh(p, dich, lon ? 7 : 3)) {
                danh(p, x, lon ? 12 : 4);
                x.setFireTicks(100);
            }
            return false;
        }, da::remove);
    }

    // ===== LÔI LIÊN HOÀN: giật từ mục tiêu chỉ định sang 5 kẻ khác, 3 đợt =====
    private void dien(Player p, LivingEntity muc) {
        var hit = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 30);
        Location ngam = muc != null ? muc.getLocation()
                : hit != null ? hit.getHitPosition().toLocation(p.getWorld())
                : p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(15));
        List<LivingEntity> ds = new java.util.ArrayList<>(quanh(p, ngam, 12));
        if (muc != null) {
            ds.remove(muc);
            ds.add(0, muc);
        }
        List<LivingEntity> chon = ds.subList(0, Math.min(6, ds.size()));
        for (int dot = 0; dot < 3; dot++) {
            int d = dot;
            sau(dot * 8L, () -> {
                if (!p.isOnline() || !p.getWorld().equals(ngam.getWorld())) return;
                // luôn có sét giáng ở điểm ngắm và xung quanh, kể cả khi không có địch
                loiGiang(ngam, 0.35f);
                for (int i = 0; i < 3; i++) loiGiang(ngam.clone().add(Vfx.ngau(5), 0, Vfx.ngau(5)), 0.2f);
                Location truoc = p.getLocation().add(0, 1.2, 0);
                for (LivingEntity x : chon) {
                    if (x.isDead() || !x.getWorld().equals(p.getWorld())) continue;
                    Location giua = x.getLocation().add(0, x.getHeight() / 2, 0);
                    Hinh.noi(plugin, truoc, giua, Hinh.SET_VANG, 1.8f, 8);
                    Hinh.no(plugin, giua, Hinh.CHOP_VANG, Hinh.doiMat(Hinh.vuongGoc(giua.toVector().subtract(truoc.toVector()))),
                            0.4f, 2.2f, 6);
                    loiGiang(x.getLocation(), d == 2 ? 0.35f : 0.2f);
                    danh(p, x, 4);
                    x.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 4));
                    truoc = giua;
                }
            });
        }
    }

    /** Một đạo sét 3D to từ trời xuống, vòng điện và tiếng sấm. */
    private void loiGiang(Location dat, float day) {
        World w = dat.getWorld();
        Hinh.noi(plugin, dat.clone().add(Vfx.ngau(2), 14, Vfx.ngau(2)), dat, Hinh.SET_VANG, 2f + day * 10, 9);
        Hinh.no(plugin, dat.clone().add(0, 0.25, 0), Hinh.VONG_LOI, Hinh.nam(Vfx.ngau(3)), 0.4f, 2f + day * 10, 9);
        w.spawnParticle(Particle.ELECTRIC_SPARK, dat.clone().add(0, 0.5, 0), 20, 0.4, 0.4, 0.4, 0.7);
        w.playSound(dat, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.2f, 1.2f);
    }

    private void thien(Player p, LivingEntity muc) {
        var max = p.getAttribute(Compat.MAX_HEALTH);
        if (max != null) p.setHealth(Math.min(max.getValue(), p.getHealth() + 8));
        p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 200, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 200, 0));
        p.setVelocity(new Vector(0, 0.8, 0));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 2f, 1.5f);
        // 12 cột sáng 3D giáng xuống mục tiêu chỉ định (không có thì đánh mọi kẻ quanh mình)
        for (int i = 0; i < 12; i++) {
            int lan = i;
            sau(5 + i * 4L, () -> {
                if (!p.isOnline() || p.isDead()) return;
                List<LivingEntity> ds = muc != null ? List.of(muc) : quanh(p, p.getLocation(), 7);
                for (LivingEntity x : ds) {
                    if (x.isDead() || !x.getWorld().equals(p.getWorld())) continue;
                    Location chan = phang(x.getLocation());
                    Hinh.noi(plugin, chan.clone().add(0, 12, 0), chan, Hinh.COT_SANG, 2.2f, 7);
                    Hinh.no(plugin, chan.clone().add(0, 0.2, 0), Hinh.VONG_3D, Hinh.nam(lan), 0.4f, 3.5f, 8);
                    if (lan % 3 == 0) Hinh.no(plugin, chan.clone().add(0, 11, 0), Hinh.VONG_3D, Hinh.nam(-lan), 1f, 5f, 12);
                    x.getWorld().spawnParticle(Particle.END_ROD, chan.clone().add(0, 1, 0), 12, 0.3, 0.6, 0.3, 0.3);
                    danh(p, x, 3);
                    x.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0));
                }
            });
        }
        canhSau(p);
    }

    /** Đôi cánh khối 3D vỗ sau lưng và vòng hào quang trên đầu trong 5 giây. */
    private void canhSau(Player p) {
        World w = p.getWorld();
        Location l = phang(p.getLocation());
        ItemDisplay trai = Hinh.tao(l, Hinh.CANH_3D, Hinh.nam(0), 0.1f);
        ItemDisplay phai = Hinh.tao(l, Hinh.CANH_3D, Hinh.nam(0), 0.1f);
        ItemDisplay hao = Hinh.tao(l, Hinh.VONG_3D, Hinh.nam(0), 0.1f);
        for (ItemDisplay d : new ItemDisplay[]{trai, phai, hao}) d.setTeleportDuration(2);
        Hinh.chay(plugin, 100, t -> {
            if (!p.isOnline() || p.isDead() || !p.getWorld().equals(w)) return false;
            if (t % 2 != 0) return true;
            double yaw = Math.toRadians(p.getLocation().getYaw());
            Vector truoc = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
            Vector ben = new Vector(truoc.getZ(), 0, -truoc.getX());
            Location lung = phang(p.getLocation().add(0, 1.25, 0).subtract(truoc.clone().multiply(0.35)));
            double vo = 0.35 + Math.sin(t * 0.28) * 0.3; // góc cụp ra sau
            float s = 1.7f * Math.max(0.05f, Math.min(1f, Math.min(t / 10f, (100 - t) / 10f)));
            ItemDisplay[] doi = {trai, phai};
            for (int i = 0; i < 2; i++) {
                Vector x = ben.clone().multiply(i == 0 ? Math.cos(vo) : -Math.cos(vo))
                        .subtract(truoc.clone().multiply(Math.sin(vo)));
                doi[i].teleport(lung);
                // ItemDisplay vẽ xoay 180° quanh Y nên trục X của model phải đảo chiều
                Hinh.doi(doi[i], Hinh.quay(Hinh.LEN, x.multiply(-1)), s, s, s, 2);
            }
            hao.teleport(phang(p.getLocation().add(0, 2.35, 0)));
            Hinh.doi(hao, Hinh.nam(t * 0.08), s * 0.55f, s * 0.55f, s * 0.55f, 2);
            return true;
        }, () -> {
            trai.remove();
            phai.remove();
            hao.remove();
        });
    }
}
