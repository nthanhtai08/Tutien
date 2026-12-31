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
        PHONG("§a§lCuồng Phong", Material.PHANTOM_MEMBRANE, 10),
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
        p.setCooldown(he.vat, he.hoi * 20);
        p.sendActionBar(he.ten);
        vongTran(p, he);
        switch (he) {
            case HOA -> hoa(p);
            case DIEN -> dien(p);
            case THIEN -> thien(p);
            case PHONG -> phong(p);
            case CONG -> cong(p);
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
        Color mau = switch (he) {
            case HOA -> Color.ORANGE;
            case DIEN -> Color.YELLOW;
            case THIEN -> Color.WHITE;
            case PHONG -> Color.LIME;
            case CONG -> Color.FUCHSIA;
        };
        Particle.DustOptions bui = new Particle.DustOptions(mau, 1.5f);
        Location tam = p.getLocation().add(0, 0.15, 0);
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (++t > 16) {
                    cancel();
                    return;
                }
                double r = t * 0.3;
                for (int i = 0; i < 36; i++) {
                    double a = i * Math.PI / 18 + t * 0.15;
                    double rr = i % 6 == 0 ? r * 0.6 : r; // điểm sao bên trong
                    tam.getWorld().spawnParticle(Particle.DUST,
                            tam.clone().add(Math.cos(a) * rr, 0, Math.sin(a) * rr), 1, 0, 0, 0, 0, bui);
                }
                tam.getWorld().spawnParticle(Particle.END_ROD, tam, 6, 0.6, 0.8, 0.6, 0.05);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /** 10 cổng vây quanh người chơi, lần lượt bắn đạn vào địch. */
    private void cong(Player p) {
        World w = p.getWorld();
        Location goc = p.getLocation();
        List<LivingEntity> dich = quanh(p, goc, 24);
        Location ngam = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(15));
        Location[] cua = new Location[10];
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5;
            cua[i] = goc.clone().add(Math.cos(a) * 5, 2.5 + (i % 2) * 2, Math.sin(a) * 5);
        }
        Particle.DustOptions tim = new Particle.DustOptions(Color.PURPLE, 1.6f);
        Particle.DustOptions ngoc = new Particle.DustOptions(Color.AQUA, 1.1f);
        w.playSound(goc, Sound.BLOCK_END_PORTAL_SPAWN, 1f, 1.6f);
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (++t > 90 || !p.isOnline() || p.isDead() || !p.getWorld().equals(w)) {
                    cancel();
                    return;
                }
                if (t % 2 == 0)
                    for (int i = 0; i < 10; i++) { // cổng đứng, quay mặt vào giữa
                        double a = i * Math.PI / 5, r = 1.3 * Math.min(1, t / 20.0);
                        Vector ngang = new Vector(-Math.sin(a), 0, Math.cos(a));
                        for (int j = 0; j < 14; j++) {
                            double g = j * Math.PI / 7 + t * 0.2;
                            double s = j % 2 == 0 ? r : r * 0.6;
                            w.spawnParticle(Particle.DUST, cua[i].clone()
                                    .add(ngang.clone().multiply(Math.cos(g) * s)).add(0, Math.sin(g) * s, 0),
                                    1, 0, 0, 0, 0, j % 2 == 0 ? tim : ngoc);
                        }
                        w.spawnParticle(Particle.REVERSE_PORTAL, cua[i], 4, 0.2, 0.2, 0.2, 0.02);
                    }
                if (t >= 25 && (t - 25) % 4 == 0 && (t - 25) / 4 < 10) {
                    int i = (t - 25) / 4;
                    List<LivingEntity> song = dich.stream().filter(x -> !x.isDead() && x.getWorld().equals(w)).toList();
                    LivingEntity muc = song.isEmpty() ? null : song.get(i % song.size());
                    ban(p, cua[i].clone(), muc, ngam, ngoc);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void ban(Player p, Location tu, LivingEntity muc, Location ngam, Particle.DustOptions bui) {
        World w = tu.getWorld();
        w.playSound(tu, Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1.5f, 1.4f);
        new BukkitRunnable() {
            int t = 0;
            final Location o = tu.clone();

            @Override
            public void run() {
                Location den = muc != null && muc.getWorld().equals(w)
                        ? muc.getLocation().add(0, muc.getHeight() / 2, 0) : ngam;
                Vector v = den.toVector().subtract(o.toVector());
                if (v.length() <= 1.8 || ++t > 30) {
                    w.spawnParticle(Particle.EXPLOSION, o, 3, 0.5, 0.5, 0.5);
                    w.spawnParticle(Particle.END_ROD, o, 50, 0.1, 0.1, 0.1, 0.4);
                    w.playSound(o, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.5f);
                    for (LivingEntity x : quanh(p, o, 2.5)) {
                        x.setNoDamageTicks(0);
                        x.damage(5, p);
                    }
                    cancel();
                    return;
                }
                Vector buoc = v.normalize().multiply(1.5);
                for (int k = 0; k < 5; k++) {
                    o.add(buoc.clone().multiply(0.2));
                    w.spawnParticle(Particle.DUST, o, 3, 0.1, 0.1, 0.1, 0, bui);
                    w.spawnParticle(Particle.END_ROD, o, 1, 0, 0, 0, 0);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private static List<LivingEntity> quanh(Player p, Location tam, double r) {
        return tam.getWorld().getNearbyEntities(tam, r, r, r).stream()
                .filter(x -> x instanceof LivingEntity && x != p && !(x instanceof ArmorStand)
                        && !(x instanceof Tameable t && p.equals(t.getOwner())))
                .map(x -> (LivingEntity) x).toList();
    }

    private void hoa(Player p) {
        var hit = p.getWorld().rayTraceBlocks(p.getEyeLocation(), p.getEyeLocation().getDirection(), 30);
        Location dich = hit != null ? hit.getHitPosition().toLocation(p.getWorld())
                : p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(20));
        World w = dich.getWorld();
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (++t <= 20) {
                    Location o = dich.clone().add((20 - t) * 0.4, (20 - t) * 0.9, 0);
                    w.spawnParticle(Particle.FLAME, o, 120, 0.8, 0.8, 0.8, 0.05);
                    w.spawnParticle(Particle.LAVA, o, 15, 0.5, 0.5, 0.5);
                    w.spawnParticle(Particle.LARGE_SMOKE, o, 20, 0.6, 0.6, 0.6, 0.02);
                    return;
                }
                w.spawnParticle(Particle.EXPLOSION_EMITTER, dich, 4, 2, 0.5, 2);
                w.spawnParticle(Particle.FLAME, dich, 400, 0.5, 0.5, 0.5, 0.6);
                w.playSound(dich, Sound.ENTITY_GENERIC_EXPLODE, 3f, 0.6f);
                for (LivingEntity x : quanh(p, dich, 6)) {
                    x.damage(14, p);
                    x.setFireTicks(100);
                }
                cancel();
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void dien(Player p) {
        Location truoc = p.getEyeLocation();
        int so = 0;
        for (LivingEntity x : quanh(p, p.getLocation(), 12)) {
            if (++so > 6) break;
            Location sau = x.getLocation().add(0, x.getHeight() / 2, 0);
            Vector v = sau.toVector().subtract(truoc.toVector());
            for (double k = 0; k < 1; k += 0.04)
                p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, truoc.clone().add(v.clone().multiply(k)),
                        3, 0.1, 0.1, 0.1, 0.02);
            x.getWorld().strikeLightningEffect(x.getLocation());
            x.damage(10, p);
            x.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 4));
            truoc = sau;
        }
    }

    private void thien(Player p) {
        var max = p.getAttribute(Compat.MAX_HEALTH);
        if (max != null) p.setHealth(Math.min(max.getValue(), p.getHealth() + 8));
        p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 200, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 200, 0));
        p.setVelocity(new Vector(0, 0.8, 0));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 2f, 1.5f);
        for (LivingEntity x : quanh(p, p.getLocation(), 7)) {
            x.damage(8, p);
            x.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0));
        }
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (++t > 100 || !p.isOnline() || p.isDead()) {
                    cancel();
                    return;
                }
                double yaw = Math.toRadians(p.getLocation().getYaw());
                Vector ngang = new Vector(Math.cos(yaw), 0, Math.sin(yaw));
                Location lung = p.getLocation().add(Math.sin(yaw) * 0.4, 1.3, -Math.cos(yaw) * 0.4);
                for (double k = 0.2; k <= 2.2; k += 0.2)
                    for (int ben = -1; ben <= 1; ben += 2) // hai cánh
                        p.getWorld().spawnParticle(Particle.END_ROD, lung.clone()
                                .add(ngang.clone().multiply(ben * k)).add(0, Math.sin(k * 1.6) * 0.8, 0), 1, 0, 0, 0, 0);
                for (int i = 0; i < 12; i++) { // hào quang
                    double a = i * Math.PI / 6;
                    p.getWorld().spawnParticle(Particle.WAX_OFF,
                            p.getLocation().add(Math.cos(a) * 0.5, 2.3, Math.sin(a) * 0.5), 1, 0, 0, 0, 0);
                }
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    private void phong(Player p) {
        Location tam = p.getLocation();
        for (LivingEntity x : quanh(p, tam, 7)) {
            x.damage(6, p);
            x.setVelocity(new Vector(0, 1.4, 0));
        }
        tam.getWorld().playSound(tam, Sound.ENTITY_PHANTOM_FLAP, 3f, 0.5f);
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (++t > 30) {
                    cancel();
                    return;
                }
                for (double h = 0; h < 8; h += 0.4) {
                    double a = h * 1.5 + t * 0.6, r = 1 + h * 0.5;
                    tam.getWorld().spawnParticle(Particle.CLOUD,
                            tam.clone().add(Math.cos(a) * r, h, Math.sin(a) * r), 2, 0.1, 0.1, 0.1, 0.01);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
}
