package com.tutien.dongmau;

import com.tutien.compat.Compat;
import org.bukkit.*;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

/** Dòng máu Adrenaline: chiêu Bộc Phát và bị động Bản Năng Sinh Tồn. */
final class Adrenaline implements Listener {
    static final String ID = "adrenaline";
    private static final int GIAY = 30, HOI = 40, HOI_BI_DONG = 60;
    private static final double BAN_KINH = 4, SAT_THUONG = 3;

    private static final class Menu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private final Plugin plugin;
    private final NamespacedKey khoaMau, khoaDo;
    private final Map<UUID, Long> hoiChieu = new HashMap<>(), hoiBiDong = new HashMap<>();

    Adrenaline(Plugin plugin) {
        this.plugin = plugin;
        this.khoaMau = new NamespacedKey(plugin, "dongmau"); // chung khóa với các dòng máu khác
        this.khoaDo = new NamespacedKey(plugin, "adrenaline_chieu");
    }

    boolean co(Player p) {
        return ID.equals(p.getPersistentDataContainer().get(khoaMau, PersistentDataType.STRING));
    }

    void thucTinh(Player p) {
        p.getPersistentDataContainer().set(khoaMau, PersistentDataType.STRING, ID);
        p.sendTitle("§c§lHUYẾT MẠCH ADRENALINE", "§fTim bạn đập dồn dập...", 10, 70, 20);
        p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 1.2f);
        p.sendMessage("§cDùng /menudongmau để lấy chiêu Bộc Phát Adrenaline.");
    }

    private ItemStack vatPham() {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName("§c⚡ Bộc Phát Adrenaline");
        m.setLore(List.of("§7Trong " + GIAY + " giây: Tốc độ II, Sức mạnh II, Kháng I.",
                "§7Vòng đỏ đánh quái và người chơi quanh bạn.",
                "§7Sau đó kiệt sức 4 giây.", "§eChuột phải để dùng. Hồi chiêu: " + HOI + " giây",
                "§7Bị động: máu dưới 30% thì tăng tốc và hồi máu."));
        m.setCustomModelData(920030);
        m.getPersistentDataContainer().set(khoaDo, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    /** Gỡ hiệu ứng nếu đang bộc phát (vòng đỏ tự dừng khi mất dòng máu). */
    void thuHoi(Player p) {
        long hetBocPhat = hoiChieu.getOrDefault(p.getUniqueId(), 0L) - HOI * 1000L + GIAY * 1000L;
        if (hetBocPhat <= System.currentTimeMillis()) return;
        p.removePotionEffect(PotionEffectType.SPEED);
        p.removePotionEffect(PotionEffectType.STRENGTH);
        p.removePotionEffect(PotionEffectType.RESISTANCE);
    }

    boolean laChieu(ItemStack it) {
        return it != null && it.hasItemMeta()
                && it.getItemMeta().getPersistentDataContainer().has(khoaDo, PersistentDataType.BYTE);
    }

    void moMenu(Player p) {
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, 27, "§8Huyết Mạch Adrenaline");
        m.inv.setItem(13, vatPham());
        p.openInventory(m.inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu)) return;
        e.setCancelled(true);
        if (e.getRawSlot() != 13 || !(e.getWhoClicked() instanceof Player p) || !co(p)) return;
        for (ItemStack i : p.getInventory().getContents())
            if (laChieu(i)) {
                p.sendMessage("§eBạn đã có chiêu này trong túi.");
                return;
            }
        if (!p.getInventory().addItem(vatPham()).isEmpty()) p.sendMessage("§cTúi đồ đầy.");
    }

    @EventHandler
    public void onKeo(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    @EventHandler
    public void onDung(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !laChieu(e.getItem())
                || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!co(p)) {
            p.sendMessage("§cBạn không mang dòng máu Adrenaline.");
            return;
        }
        long now = System.currentTimeMillis(), den = hoiChieu.getOrDefault(p.getUniqueId(), 0L);
        if (den > now) {
            p.sendActionBar("§cHồi chiêu: " + ((den - now) / 1000 + 1) + "s");
            return;
        }
        hoiChieu.put(p.getUniqueId(), now + HOI * 1000L);
        hieuUng(p, PotionEffectType.SPEED, 1, GIAY);
        hieuUng(p, PotionEffectType.STRENGTH, 1, GIAY);
        hieuUng(p, PotionEffectType.RESISTANCE, 0, GIAY);
        p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 2f, 1.5f);
        p.sendActionBar("§c⚡ Adrenaline bộc phát!");
        Location dau = p.getLocation().add(0, 1, 0);
        p.getWorld().spawnParticle(Particle.EXPLOSION, dau, 1);
        p.getWorld().spawnParticle(Particle.FIREWORK, dau, 60, 0.2, 0.4, 0.2, 0.25);
        tanCong(p);
    }

    /** Trong lúc bộc phát: vòng đỏ đánh theo nhịp tim, sau đó kiệt sức. */
    private void tanCong(Player p) {
        Particle.DustOptions doTuoi = new Particle.DustOptions(Color.fromRGB(255, 45, 65), 1.4f);
        Particle.DustOptions vang = new Particle.DustOptions(Color.fromRGB(255, 215, 50), 1.2f);
        new BukkitRunnable() {
            int t = 0; // tick

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || !co(p)) {
                    cancel();
                    return;
                }
                if (t >= GIAY * 20) {
                    cancel();
                    p.getWorld().spawnParticle(Particle.FIREWORK, p.getLocation().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.1);
                    hieuUng(p, PotionEffectType.SLOWNESS, 0, 4);
                    hieuUng(p, PotionEffectType.WEAKNESS, 0, 4);
                    p.getWorld().spawnParticle(Particle.SMOKE, p.getLocation().add(0, 1.6, 0), 25, 0.3, 0.3, 0.3, 0.02);
                    p.sendActionBar("§7Kiệt sức...");
                    return;
                }
                Location chan = p.getLocation();
                World w = p.getWorld();
                w.spawnParticle(Particle.DUST, chan.clone().add(0, 1, 0), 4, 0.4, 0.6, 0.4, 0, doTuoi);
                w.spawnParticle(Particle.ELECTRIC_SPARK, chan.clone().add(0, 1, 0), 3, 0.5, 0.7, 0.5, 0.1);
                // hai dải xoắn đỏ - vàng quấn quanh người
                for (int i = 0; i < 2; i++) {
                    double g = t * 0.25 + i * Math.PI, cao = (t % 40) / 20.0;
                    w.spawnParticle(Particle.DUST, chan.clone().add(Math.cos(g) * 0.9, cao, Math.sin(g) * 0.9),
                            2, 0, 0, 0, 0, i == 0 ? doTuoi : vang);
                }
                w.spawnParticle(Particle.FLAME, chan.clone().add(0, 0.1, 0), 2, 0.25, 0.05, 0.25, 0.01);
                if (t % 60 == 0) { // cứ 3 giây bùng một đợt tia
                    w.spawnParticle(Particle.CRIT, chan.clone().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.6);
                    w.spawnParticle(Particle.ELECTRIC_SPARK, chan.clone().add(0, 2.2, 0), 30, 0.2, 0.2, 0.2, 0.8);
                }
                if (t % 20 == 0) p.sendActionBar("§c⚡ Adrenaline còn " + (GIAY - t / 20) + "s");
                int nhip = t % 12;
                if (nhip < 8) { // vòng lan ra tới bán kính đánh
                    double r = BAN_KINH * (nhip + 2) / 8.0;
                    for (int i = 0; i < 32; i++) {
                        double g = i * Math.PI / 16;
                        w.spawnParticle(Particle.DUST, chan.clone().add(Math.cos(g) * r, 0.2, Math.sin(g) * r),
                                1, 0, 0, 0, 0, doTuoi);
                    }
                }
                if (nhip == 0) danhQuanh(p);
                t += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    /** Đánh quái thù địch và người chơi quanh mình. Vùng cấm PvP vẫn được tôn trọng. */
    private void danhQuanh(Player p) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.5f, 1.4f);
        for (Entity en : p.getNearbyEntities(BAN_KINH, 2, BAN_KINH)) {
            if (!(en instanceof LivingEntity t) || t.isDead() || t.isInvulnerable() || t.hasMetadata("NPC")) continue;
            if (t instanceof Player o) {
                if (!p.getWorld().getPVP() || o.getGameMode() == GameMode.CREATIVE
                        || o.getGameMode() == GameMode.SPECTATOR) continue;
            } else if (!(t instanceof Enemy)) {
                continue; // không đánh dân làng, thú nuôi
            }
            if (p.getLocation().distanceSquared(t.getLocation()) > BAN_KINH * BAN_KINH) continue;
            double truoc = t.getHealth() + t.getAbsorptionAmount();
            t.damage(SAT_THUONG, p);
            if (t.getHealth() + t.getAbsorptionAmount() >= truoc) continue; // bị chặn hoặc đang miễn sát thương
            Vector day = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if (day.lengthSquared() > 0.01) t.setVelocity(day.normalize().multiply(0.5).setY(0.3));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBiThuong(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !co(p)) return;
        AttributeInstance max = p.getAttribute(Compat.MAX_HEALTH);
        double con = p.getHealth() - e.getFinalDamage();
        long now = System.currentTimeMillis();
        if (max == null || con <= 0 || con >= max.getValue() * 0.3
                || hoiBiDong.getOrDefault(p.getUniqueId(), 0L) > now) return;
        hoiBiDong.put(p.getUniqueId(), now + HOI_BI_DONG * 1000L);
        hieuUng(p, PotionEffectType.SPEED, 1, 5);
        hieuUng(p, PotionEffectType.REGENERATION, 0, 5);
        p.sendActionBar("§c⚡ Bản năng sinh tồn!");
    }

    private void hieuUng(Player p, PotionEffectType loai, int cap, int giay) {
        p.addPotionEffect(new PotionEffect(loai, giay * 20, cap));
    }

    @EventHandler
    public void onVut(PlayerDropItemEvent e) {
        if (laChieu(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    @EventHandler
    public void onChet(PlayerDeathEvent e) {
        e.getDrops().removeIf(this::laChieu);
    }

    @EventHandler
    public void onCheTao(PrepareItemCraftEvent e) {
        for (ItemStack i : e.getInventory().getMatrix())
            if (laChieu(i)) e.getInventory().setResult(null);
    }
}
