package com.tutien.dongmau;

import org.bukkit.*;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import com.tutien.compat.Compat;

import java.util.*;
import java.util.function.Consumer;

/** Kỷ Băng Hà: đóng băng địa hình và sinh vật; đập khối băng để gây thương và chảy máu. */
final class KyBangHa implements Listener {
    private static final int GIAY = 10;

    private record Dong(LivingEntity e, BlockDisplay bang, boolean coAI, double them, Consumer<LivingEntity> giet) {}

    private final Plugin plugin;
    private final Map<Block, BlockData> khoiDong = new HashMap<>();
    private final Map<UUID, Dong> dong = new HashMap<>();

    private static final int CHO_PHAN = 30; // giây chờ bị đánh
    private final Map<UUID, Long> phanXa = new HashMap<>();
    private boolean dangPhan;

    KyBangHa(Plugin plugin) {
        this.plugin = plugin;
    }

    void thi(Player p, List<LivingEntity> mucTieu, double them, Consumer<LivingEntity> giet) {
        dongDat(p, 10);
        for (LivingEntity e : mucTieu) dongSinhVat(e, them, giet);
    }

    private void dongDat(Player p, int r) {
        Location tam = p.getLocation();
        List<Block> moi = new ArrayList<>();
        for (int x = -r; x <= r; x++)
            for (int y = -r; y <= r; y++)
                for (int z = -r; z <= r; z++) {
                    if (x * x + y * y + z * z > r * r) continue;
                    Block b = tam.clone().add(x, y, z).getBlock();
                    Material m = b.getType();
                    // chỉ đổi khối lộ ra ngoài cho đỡ lag; chừa bedrock và khối chứa đồ
                    if (!(m.isSolid() || b.isLiquid()) || (!b.isLiquid() && m.getHardness() < 0)
                            || khoiDong.containsKey(b) || !loRa(b) || b.getState() instanceof TileState || LuyenMau.laKhoi(b)) continue;
                    BlockBreakEvent ev = new BlockBreakEvent(b, p);
                    ev.setDropItems(false);
                    ev.setExpToDrop(0);
                    Bukkit.getPluginManager().callEvent(ev);
                    if (!ev.isCancelled()) moi.add(b);
                }
        for (Block b : moi) {
            khoiDong.put(b, b.getBlockData());
            b.setType(Math.random() < 0.3 ? Material.BLUE_ICE : Material.PACKED_ICE, false);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> moi.forEach(this::tra), GIAY * 20L);
    }

    private static boolean loRa(Block b) {
        for (var mat : new org.bukkit.block.BlockFace[]{org.bukkit.block.BlockFace.UP, org.bukkit.block.BlockFace.DOWN,
                org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH,
                org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST})
            if (!b.getRelative(mat).getType().isOccluding()) return true;
        return false;
    }

    private void tra(Block b) {
        BlockData cu = khoiDong.remove(b);
        if (cu != null) b.setBlockData(cu, false);
    }

    private void dongSinhVat(LivingEntity e, double them, Consumer<LivingEntity> giet) {
        if (dong.containsKey(e.getUniqueId())) return;
        BoundingBox h = e.getBoundingBox().expand(0.2);
        Location goc = new Location(e.getWorld(), h.getMinX(), h.getMinY(), h.getMinZ());
        BlockDisplay bang = e.getWorld().spawn(goc, BlockDisplay.class, d -> {
            d.setBlock(Material.ICE.createBlockData());
            d.setPersistent(false);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f((float) h.getWidthX(), (float) h.getHeight(), (float) h.getWidthZ()),
                    new Quaternionf()));
        });
        boolean coAI = e instanceof Mob mob && mob.hasAI();
        if (coAI) e.setAI(false);
        Dong d = new Dong(e, bang, coAI, them, giet);
        dong.put(e.getUniqueId(), d);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (dong.get(e.getUniqueId()) == d) tha(e.getUniqueId());
        }, GIAY * 20L);
    }

    private Dong tha(UUID id) {
        Dong d = dong.remove(id);
        if (d == null) return null;
        d.bang.remove();
        if (d.coAI) d.e.setAI(true);
        return d;
    }

    void huyPhanXa(Player p) {
        phanXa.remove(p.getUniqueId());
        gietPhan.remove(p.getUniqueId());
    }

    void batPhanXa(Player p, double them, Consumer<LivingEntity> giet) {
        themPhan.put(p.getUniqueId(), them);
        long han = System.currentTimeMillis() + CHO_PHAN * 1000L;
        phanXa.put(p.getUniqueId(), han);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 1.6f);
        Khoi.quanh(plugin, p, 6, 1.4, Material.LIGHT_BLUE_STAINED_GLASS, Color.AQUA, CHO_PHAN * 20,
                () -> Long.valueOf(han).equals(phanXa.get(p.getUniqueId())));
        new org.bukkit.scheduler.BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || !Long.valueOf(han).equals(phanXa.get(p.getUniqueId()))
                        || System.currentTimeMillis() > han) {
                    phanXa.remove(p.getUniqueId(), han);
                    cancel();
                    return;
                }
                t++;
                Location giua = p.getLocation().add(0, 1, 0);
                org.bukkit.util.Vector nhin = p.getLocation().getDirection().setY(0);
                if (nhin.lengthSquared() > 0.01) // khiên cổng trước mặt
                    Vfx.cong(giua.clone().add(nhin.normalize().multiply(1.3)), nhin, 0.9, t * 0.3,
                            Vfx.mau(60, 150, 255, 1f), Vfx.mau(200, 245, 255, 0.8f));
                Vfx.vong(giua, new org.bukkit.util.Vector(Math.sin(t * 0.1), 1, Math.cos(t * 0.1)), 1.3, t * 0.2,
                        Vfx.mau(150, 225, 255, 0.8f));
                if (t % 2 == 0) Vfx.tranDo(p.getLocation().add(0, 0.1, 0), 1.8, t * 0.1, 6,
                        Vfx.mau(60, 150, 255, 0.9f), Vfx.mau(190, 240, 255, 0.7f));
                for (int i = 0; i < 3; i++) { // khiên băng xoay quanh người
                    double a = t * 0.4 + i * Math.PI * 2 / 3;
                    p.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME,
                            p.getLocation().add(Math.cos(a), 1 + Math.sin(a * 0.5) * 0.7, Math.sin(a)), 1, 0, 0, 0, 0);
                }
            }
        }.runTaskTimer(plugin, 0L, 2L);
        this.gietPhan.put(p.getUniqueId(), giet);
    }

    private final Map<UUID, Consumer<LivingEntity>> gietPhan = new HashMap<>();
    private final Map<UUID, Double> themPhan = new HashMap<>();

    /** Phản Xạ Lạnh Giá: chặn đòn đầu tiên và trả nguyên sát thương cho kẻ đánh. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPhan(EntityDamageByEntityEvent e) {
        if (dangPhan || !(e.getEntity() instanceof Player p)
                || phanXa.getOrDefault(p.getUniqueId(), 0L) < System.currentTimeMillis()) return;
        Entity nguon = e.getDamager();
        if (nguon instanceof Projectile dan && dan.getShooter() instanceof Entity ban) nguon = ban;
        if (!(nguon instanceof LivingEntity ke) || ke == p || dong.containsKey(ke.getUniqueId())) return;
        double st = e.getDamage() + themPhan.getOrDefault(p.getUniqueId(), 0.0); // đòn gốc + luyện máu
        e.setCancelled(true);
        phanXa.remove(p.getUniqueId()); // chỉ phản một lần
        Consumer<LivingEntity> giet = gietPhan.remove(p.getUniqueId());
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 2f, 0.6f);
        p.getWorld().spawnParticle(Particle.EXPLOSION, p.getLocation().add(0, 1, 0), 2);
        p.sendActionBar("§b❄ Phản Xạ Lạnh Giá!");
        BangVfx.vaPhan(plugin, p);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (ke.isDead()) return;
            ke.getWorld().spawnParticle(Particle.SNOWFLAKE, ke.getLocation().add(0, 1, 0), 120, 0.4, 0.8, 0.4, 0.1);
            ke.setFreezeTicks(ke.getMaxFreezeTicks() + 100);
            ke.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOWNESS, 100, 3));
            ke.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.WEAKNESS, 100, 1));
            dangPhan = true; // tránh hai người cùng phản qua lại
            try {
                truMau(ke, p, st, giet);
            } finally {
                dangPhan = false;
            }
            chayMau(ke, p, giet);
        });
    }

    /** Đánh vào sinh vật đang đóng băng = đập nát khối băng. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDap(EntityDamageByEntityEvent e) {
        if (dong.containsKey(e.getDamager().getUniqueId())) { // đang đóng băng thì không đánh được
            e.setCancelled(true);
            return;
        }
        if (!(e.getDamager() instanceof Player) || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || !(e.getEntity() instanceof LivingEntity t)) return;
        Dong d = tha(t.getUniqueId());
        if (d == null) return;
        t.getWorld().spawnParticle(Particle.BLOCK, t.getLocation().add(0, 1, 0), 120, 0.4, 0.8, 0.4,
                Material.BLUE_ICE.createBlockData());
        t.getWorld().playSound(t.getLocation(), Sound.BLOCK_GLASS_BREAK, 2f, 0.6f);
        Player nguoiDap = (Player) e.getDamager();
        e.setDamage(0.1); // máu trừ theo %, không bị giáp giảm
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (e.isCancelled() || t.isDead()) return;
            AttributeInstance max = t.getAttribute(Compat.MAX_HEALTH);
            if (max == null) return;
            truMau(t, nguoiDap, max.getValue() * 0.3 + d.them, d.giet);
            chayMau(t, nguoiDap, d.giet);
        });
    }

    /** Chảy máu III: mất 1,5 máu mỗi giây trong 5 giây. */
    private void chayMau(LivingEntity t, Player p, Consumer<LivingEntity> giet) {
        new org.bukkit.scheduler.BukkitRunnable() {
            int lan = 0;

            @Override
            public void run() {
                if (++lan > 5 || t.isDead() || !t.isValid()) {
                    cancel();
                    return;
                }
                t.getWorld().spawnParticle(Particle.BLOCK, t.getLocation().add(0, t.getHeight() / 2, 0), 30,
                        0.2, 0.3, 0.2, Material.REDSTONE_BLOCK.createBlockData());
                truMau(t, p, 1.5, giet);
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    private void truMau(LivingEntity t, Player p, double luong, Consumer<LivingEntity> giet) {
        if (t.isDead()) return;
        if (t.getHealth() > luong) {
            t.setHealth(t.getHealth() - luong);
            t.playHurtAnimation(0);
            return;
        }
        t.setNoDamageTicks(0);
        t.damage(100000, p);
        if (t.isDead() && !(t instanceof Player)) giet.accept(t);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDi(PlayerMoveEvent e) {
        if (e instanceof PlayerTeleportEvent || !dong.containsKey(e.getPlayer().getUniqueId())) return;
        Location dung = e.getFrom().clone();
        dung.setYaw(e.getTo().getYaw());
        dung.setPitch(e.getTo().getPitch());
        e.setTo(dung);
    }

    @EventHandler
    public void onChet(EntityDeathEvent e) {
        tha(e.getEntity().getUniqueId());
    }

    @EventHandler
    public void onThoat(PlayerQuitEvent e) {
        tha(e.getPlayer().getUniqueId());
        phanXa.remove(e.getPlayer().getUniqueId());
        gietPhan.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDichChuyen(PlayerTeleportEvent e) {
        tha(e.getPlayer().getUniqueId());
    }

    // khối đã đóng băng không đào, nổ hay đẩy được, để khi tan trả đúng khối cũ
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDao(BlockBreakEvent e) {
        if (khoiDong.containsKey(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler
    public void onNo(EntityExplodeEvent e) {
        e.blockList().removeIf(khoiDong::containsKey);
    }

    @EventHandler
    public void onNoKhoi(BlockExplodeEvent e) {
        e.blockList().removeIf(khoiDong::containsKey);
    }

    @EventHandler
    public void onDay(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(khoiDong::containsKey)) e.setCancelled(true);
    }

    @EventHandler
    public void onKeo(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(khoiDong::containsKey)) e.setCancelled(true);
    }

    @EventHandler
    public void onTat(PluginDisableEvent e) {
        if (e.getPlugin() != plugin) return;
        new ArrayList<>(dong.keySet()).forEach(this::tha);
        new ArrayList<>(khoiDong.keySet()).forEach(this::tra);
    }
}
