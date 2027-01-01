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

    /** Trận pháp nở ra dưới chân khi tung chiêu. */
    private void vongTran(Player p, He he) {
        int model = switch (he) {
            case HOA, DIEN, THIEN -> Hinh.TRAN_VANG;
            case PHONG -> Hinh.TRAN_BANG;
            case CONG -> Hinh.TRAN_DO;
        };
        Hinh.tran(plugin, p.getLocation(), model, 6f, 22);
        Hinh.no(plugin, p.getLocation().add(0, 0.1, 0), Hinh.VONG_TRANG, Hinh.nam(0), 0.5f, 8f, 10);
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
        Hinh.chay(plugin, 76, t -> { // mây lôi và trận đồ bám theo mục tiêu
            if (muc.isDead() || !muc.getWorld().equals(w)) return false;
            if (t % 12 == 0) {
                Hinh.tran(plugin, muc.getLocation(), Hinh.TRAN_BANG, 7f, 13);
                Hinh.no(plugin, muc.getLocation().add(0, 11, 0), Hinh.CONG_TIM, Hinh.nam(t * 0.1), 8f, 9f, 11);
            }
            return true;
        }, () -> {});
        for (int i = 0; i < 15; i++) {
            int dao = i;
            sau(8 + i * 4L, () -> {
                if (muc.isDead() || !muc.getWorld().equals(w) || !p.isOnline()) return;
                Location dich = muc.getLocation().add(0, muc.getHeight() / 2, 0);
                boolean cuoi = dao == 14;
                Hinh.noi(plugin, dich.clone().add(Vfx.ngau(3), 11, Vfx.ngau(3)), dich, Hinh.SET_XANH, cuoi ? 10f : 4f, 6);
                Hinh.va(plugin, dich, Hinh.CHOP_BANG, Hinh.VONG_BANG, cuoi ? Hinh.NUT_KO : 0, cuoi ? 7f : 2f);
                w.playSound(dich, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 2f, 1f);
                if (cuoi) w.playSound(dich, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 4f, 0.5f);
                danh(p, muc, cuoi ? 8 : 3);
            });
        }
    }

    /** 10 cổng vây quanh người chơi, lần lượt bắn đạn vào địch. */
    private void cong(Player p, LivingEntity chon) {
        World w = p.getWorld();
        Location goc = p.getLocation();
        List<LivingEntity> dich = chon != null ? List.of(chon) : quanh(p, goc, 24);
        Location ngam = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(15));
        Location[] cua = new Location[10];
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5;
            cua[i] = goc.clone().add(Math.cos(a) * 5, 2.5 + (i % 2) * 2, Math.sin(a) * 5);
        }
        w.playSound(goc, Sound.BLOCK_END_PORTAL_SPAWN, 1f, 1.6f);
        for (int i = 0; i < 10; i++) { // cổng xoáy mở ra, quay mặt vào giữa
            double a = i * Math.PI / 5;
            var q = Hinh.doiMat(new Vector(Math.cos(a), 0, Math.sin(a)));
            var d = Hinh.tao(cua[i], Hinh.CONG_TIM, q, 0.1f);
            sau(2 + i, () -> Hinh.doi(d, q, 2.8f, 2.8f, 2.8f, 10));
            Hinh.bo(plugin, d, 100);
        }
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (++t > 100 || !p.isOnline() || p.isDead() || !p.getWorld().equals(w)) {
                    cancel();
                    return;
                }
                if (t >= 25 && (t - 25) % 3 == 0 && (t - 25) / 3 < 20) {
                    int lan = (t - 25) / 3, i = lan % 10;
                    List<LivingEntity> song = dich.stream().filter(x -> !x.isDead() && x.getWorld().equals(w)).toList();
                    LivingEntity muc = song.isEmpty() ? null : song.get(lan % song.size());
                    ban(p, cua[i].clone(), muc, ngam);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void ban(Player p, Location tu, LivingEntity muc, Location ngam) {
        World w = tu.getWorld();
        w.playSound(tu, Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.5f, 1.4f);
        Vector dau = ngam.toVector().subtract(tu.toVector());
        var dan = Hinh.tao(tu, Hinh.CAT_NHO, Hinh.quay(dau, Hinh.vuongGoc(dau)), 2f);
        new BukkitRunnable() {
            int t = 0;
            final Location o = tu.clone();

            @Override
            public void run() {
                Location den = muc != null && muc.getWorld().equals(w)
                        ? muc.getLocation().add(0, muc.getHeight() / 2, 0) : ngam;
                Vector v = den.toVector().subtract(o.toVector());
                if (v.length() <= 1.8 || ++t > 30) {
                    dan.remove();
                    Hinh.va(plugin, o, Hinh.CHOP_KO, Hinh.VONG_KO, 0, 2f);
                    w.playSound(o, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.5f);
                    for (LivingEntity x : quanh(p, o, 2.5)) {
                        danh(p, x, 3);
                    }
                    cancel();
                    return;
                }
                Vector buoc = v.normalize().multiply(1.5);
                o.add(buoc);
                Hinh.toi(dan, o, 1);
                Hinh.doi(dan, Hinh.quay(buoc, Hinh.vuongGoc(buoc)), 2f, 2f, 2f, 1);
                Hinh.no(plugin, o, Hinh.CHOP_KO, Hinh.doiMat(buoc), 0.8f, 0.1f, 4);
            }
        }.runTaskTimer(plugin, 0L, 1L);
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
                muc != null && !muc.isDead() && muc.getWorld().equals(w) ? muc.getLocation() : diem.clone();
        Hinh.chay(plugin, 80, t -> {
            if (t % 12 == 0) {
                Location c = tam.get();
                Hinh.tran(plugin, c, Hinh.TRAN_VANG, 12f, 13);
                Hinh.no(plugin, c.clone().add(0, 16, 0), Hinh.CONG_DO, Hinh.nam(t * 0.1), 12f, 13f, 11);
            }
            return true;
        }, () -> {});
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
        float co = lon ? 6f : 2.4f;
        Vector lech = new Vector(Vfx.ngau(6), 16, Vfx.ngau(6));
        Location dau = dich.clone().add(lech);
        var a = Hinh.tao(dau, Hinh.CAU_LUA, Hinh.doiMat(new Vector(1, 0, 0)), co);
        var b = Hinh.tao(dau, Hinh.CAU_LUA, Hinh.doiMat(new Vector(0, 0, 1)), co);
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (++t <= 12) {
                    Location o = dich.clone().add(lech.clone().multiply(1 - t / 12.0));
                    Hinh.toi(a, o, 1);
                    Hinh.toi(b, o, 1);
                    Hinh.no(plugin, o.clone().add(lech.clone().multiply(0.07)), Hinh.CAU_LUA, Hinh.doiMat(lech), co * 0.7f, 0.1f, 5);
                    return;
                }
                a.remove();
                b.remove();
                Hinh.va(plugin, dich.clone().add(0, 0.5, 0), Hinh.CHOP_VANG, Hinh.VONG_TRANG, Hinh.NUT_DO, co);
                Hinh.no(plugin, dich.clone().add(0, 1, 0), Hinh.CAU_LUA, Hinh.doiMat(new Vector(Vfx.ngau(1), 0, 1)), co * 0.5f, co * 1.6f, 7);
                w.playSound(dich, Sound.ENTITY_GENERIC_EXPLODE, lon ? 4f : 1.5f, lon ? 0.5f : 1f);
                for (LivingEntity x : quanh(p, dich, lon ? 7 : 3)) {
                    danh(p, x, lon ? 12 : 4);
                    x.setFireTicks(100);
                }
                cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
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
                    Hinh.noi(plugin, truoc, giua, Hinh.SET_VANG, 2.5f, 8);
                    loiGiang(x.getLocation(), d == 2 ? 0.35f : 0.2f);
                    danh(p, x, 4);
                    x.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 4));
                    truoc = giua;
                }
            });
        }
    }

    /** Một đạo sét to từ trời xuống: tia khối, vòng xung kích, tia lửa điện và tiếng sấm. */
    /** Một đạo sét to từ trời xuống. */
    private void loiGiang(Location dat, float day) {
        World w = dat.getWorld();
        Hinh.noi(plugin, dat.clone().add(Vfx.ngau(2), 14, Vfx.ngau(2)), dat, Hinh.SET_VANG, day * 18, 7);
        Hinh.va(plugin, dat.clone().add(0, 0.3, 0), Hinh.CHOP_VANG, Hinh.VONG_TRANG, 0, 1 + day * 6);
        w.playSound(dat, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.5f, 1.2f);
    }

    private void thien(Player p, LivingEntity muc) {
        var max = p.getAttribute(Compat.MAX_HEALTH);
        if (max != null) p.setHealth(Math.min(max.getValue(), p.getHealth() + 8));
        p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 200, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 200, 0));
        p.setVelocity(new Vector(0, 0.8, 0));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 2f, 1.5f);
        // 12 cột sáng giáng xuống mục tiêu chỉ định (không có thì đánh mọi kẻ quanh mình)
        for (int i = 0; i < 12; i++)
            sau(5 + i * 4L, () -> {
                if (!p.isOnline() || p.isDead()) return;
                List<LivingEntity> ds = muc != null ? List.of(muc) : quanh(p, p.getLocation(), 7);
                for (LivingEntity x : ds) {
                    if (x.isDead() || !x.getWorld().equals(p.getWorld())) continue;
                    Location chan = x.getLocation(), troi = chan.clone().add(0, 12, 0);
                    Hinh.noi(plugin, troi, chan, Hinh.COT_SANG, 3.5f, 7);
                    Hinh.tran(plugin, chan, Hinh.TRAN_VANG, 4.5f, 8);
                    Hinh.va(plugin, chan.clone().add(0, 1, 0), Hinh.CHOP_VANG, Hinh.VONG_TRANG, 0, 1.5f);
                    danh(p, x, 3);
                    x.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0));
                }
            });
        var canh = Hinh.tao(p.getLocation().add(0, 1.4, 0), Hinh.CANH_VANG, Hinh.doiMat(p.getLocation().getDirection().setY(0.001)), 0.2f);
        Hinh.chay(plugin, 200, t -> { // đôi cánh sau lưng, vỗ nhẹ
            if (!p.isOnline() || p.isDead() || !canh.getWorld().equals(p.getWorld())) return false;
            double yaw = Math.toRadians(p.getLocation().getYaw());
            Vector nhin = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
            Hinh.toi(canh, p.getLocation().add(0, 1.4, 0).subtract(nhin.clone().multiply(0.4)), 2);
            if (t % 2 == 0) {
                float rong = 3.6f + (float) Math.sin(t * 0.25) * 0.6f;
                Hinh.doi(canh, Hinh.doiMat(nhin), rong, 3.6f, 3.6f, 2);
            }
            return true;
        }, canh::remove);
    }
}
