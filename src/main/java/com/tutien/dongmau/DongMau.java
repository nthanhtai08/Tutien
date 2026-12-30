package com.tutien.dongmau;

import com.tutien.TuTienPlugin;
import com.tutien.compat.Compat;
import org.bukkit.*;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** Huyết mạch (dòng máu), hệ độc lập với tu tiên. Hiện có: Băng Giá. */
public class DongMau implements Listener, CommandExecutor {

    private static final class Menu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final String[] TEN = {"Băng Tiễn", "Sương Bộc", "Băng Giáp", "Tuyệt Đối Linh Độ"};
    private static final int[] HOI = {5, 12, 25, 60};

    private final TuTienPlugin plugin;
    private final NamespacedKey key;
    private final Map<String, Long> hoiChieu = new HashMap<>();
    private final Map<UUID, Long> giap = new HashMap<>();
    private boolean dangDanh, trung;

    public DongMau(TuTienPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "dongmau");
    }

    private boolean coBang(Player p) {
        return "bang".equals(p.getPersistentDataContainer().get(key, PersistentDataType.STRING));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Chỉ dùng trong game."); return true; }
        if (cmd.getName().equalsIgnoreCase("menudongmau")) { moMenu(p); return true; }
        if (coBang(p)) { p.sendMessage("§cBạn đã thức tỉnh huyết mạch rồi. Xem /menudongmau"); return true; }
        p.getPersistentDataContainer().set(key, PersistentDataType.STRING, "bang");
        p.sendTitle("§b§lHUYẾT MẠCH BĂNG GIÁ", "§fMáu trong người bạn lạnh đi...", 10, 70, 20);
        p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 150, 0.8, 1, 0.8, 0.05);
        p.playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        p.sendMessage("§bDùng chiêu: §fcầm ô 1-4, giữ Shift + bấm F. Xem kỹ năng: §f/menudongmau");
        return true;
    }

    private void moMenu(Player p) {
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, 27, "§8Huyết Mạch Băng Giá");
        String an = coBang(p) ? "§aĐã thức tỉnh" : "§cChưa thức tỉnh: /thuctinhdongmau";
        dat(m, 1, Material.ICE, "§b[1] " + TEN[0], "Bắn tia băng 24 ô, 6 sát thương, làm chậm 3s", "Hồi 5s", an);
        dat(m, 3, Material.SNOWBALL, "§b[2] " + TEN[1], "Nổ sương quanh 5 ô, 5 sát thương, chậm nặng 3s", "Hồi 12s", an);
        dat(m, 5, Material.DIAMOND_CHESTPLATE, "§b[3] " + TEN[2], "8s giảm sát thương, máu ảo; kẻ đánh bạn bị chậm", "Hồi 25s", an);
        dat(m, 7, Material.BLUE_ICE, "§b[4] " + TEN[3], "Đóng băng quanh 8 ô trong 3s, 10 sát thương", "Hồi 60s", an);
        dat(m, 19, Material.PACKED_ICE, "§3Hàn Thể", "Miễn nhiễm tê cóng, giảm 50% sát thương lửa", "Bị động", an);
        dat(m, 21, Material.PRISMARINE_SHARD, "§3Băng Kích", "Đánh gần có 25% làm chậm địch 2s", "Bị động", an);
        dat(m, 23, Material.HEART_OF_THE_SEA, "§3Băng Tâm", "Máu dưới 30%: hồi phục và kháng 5s, hồi 60s", "Bị động", an);
        dat(m, 25, Material.LEATHER_BOOTS, "§3Tuyết Hành", "Chạy nhanh hơn trên tuyết và băng", "Bị động", an);
        p.openInventory(m.inv);
    }

    private void dat(Menu m, int slot, Material mat, String ten, String mota, String loai, String trangThai) {
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(ten);
        meta.setLore(List.of("§7" + mota, "§e" + loai, trangThai));
        it.setItemMeta(meta);
        m.inv.setItem(slot, it);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    // ================= CHỦ ĐỘNG =================

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        int o = p.getInventory().getHeldItemSlot();
        if (!p.isSneaking() || o > 3 || p.getGameMode() == GameMode.SPECTATOR || !coBang(p)) return;
        e.setCancelled(true);
        if (!san(p, "c" + o, HOI[o])) return;
        switch (o) {
            case 0 -> bangTien(p);
            case 1 -> { no(p, 5); for (LivingEntity t : quanh(p, 5)) danh(p, t, 5, 3, 3); }
            case 2 -> {
                giap.put(p.getUniqueId(), System.currentTimeMillis() + 8000);
                hieuUng(p, "resistance", 1, 8);
                hieuUng(p, "absorption", 1, 8);
                no(p, 1);
            }
            case 3 -> { no(p, 8); for (LivingEntity t : quanh(p, 8)) danh(p, t, 10, 6, 3); }
        }
        p.sendActionBar("§b" + TEN[o]);
    }

    /** true nếu chiêu đã hồi xong, đồng thời bắt đầu tính hồi chiêu mới. */
    private boolean san(Player p, String chieu, int giay) {
        String k = p.getUniqueId() + chieu;
        long now = System.currentTimeMillis(), den = hoiChieu.getOrDefault(k, 0L);
        if (den > now) {
            if (!chieu.equals("tam")) p.sendActionBar("§cHồi chiêu: " + ((den - now) / 1000 + 1) + "s");
            return false;
        }
        hoiChieu.put(k, now + giay * 1000L);
        return true;
    }

    private void bangTien(Player p) {
        Location dau = p.getEyeLocation();
        var huong = dau.getDirection();
        p.getWorld().playSound(dau, Sound.BLOCK_GLASS_BREAK, 1f, 1.6f);
        for (double d = 1; d <= 24; d += 0.5) {
            Location at = dau.clone().add(huong.clone().multiply(d));
            if (at.getBlock().getType().isSolid()) return;
            p.getWorld().spawnParticle(Particle.SNOWFLAKE, at, 2, 0.05, 0.05, 0.05, 0);
            for (Entity en : p.getWorld().getNearbyEntities(at, 0.6, 0.6, 0.6)) {
                if (en != p && en instanceof LivingEntity t && hopLe(t)) { danh(p, t, 6, 1, 3); return; }
            }
        }
    }

    private boolean hopLe(LivingEntity t) {
        return !(t instanceof ArmorStand) && !t.hasMetadata("NPC") && !t.isInvulnerable() && !t.isDead();
    }

    private List<LivingEntity> quanh(Player p, double r) {
        List<LivingEntity> ds = new ArrayList<>();
        for (Entity en : p.getNearbyEntities(r, r, r))
            if (en instanceof LivingEntity t && hopLe(t) && !(t instanceof Tameable pet && p.equals(pet.getOwner()))) ds.add(t);
        return ds;
    }

    /** Chỉ làm chậm khi sát thương không bị plugin bảo vệ vùng/PvP huỷ. */
    private void danh(Player p, LivingEntity t, double satThuong, int capCham, int giay) {
        dangDanh = true;
        trung = false;
        try { t.damage(satThuong, p); } finally { dangDanh = false; }
        if (!trung) return;
        hieuUng(t, "slowness", capCham, giay);
        t.setFreezeTicks(Math.min(t.getMaxFreezeTicks(), giay * 20));
    }

    private void no(Player p, int r) {
        p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 40 * r, r / 2.0, 0.6, r / 2.0, 0.02);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.8f);
    }

    private void hieuUng(LivingEntity t, String id, int amp, int giay) {
        PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(id));
        if (type != null) t.addPotionEffect(new PotionEffect(type, giay * 20, amp));
    }

    // ================= BỊ ĐỘNG =================

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHit(EntityDamageByEntityEvent e) {
        if (dangDanh) { trung = !e.isCancelled(); return; }
        if (e.isCancelled() || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (e.getDamager() instanceof Player p && e.getEntity() instanceof LivingEntity t
                && coBang(p) && Math.random() < 0.25) hieuUng(t, "slowness", 1, 2);
        if (e.getEntity() instanceof Player p && e.getDamager() instanceof LivingEntity kich
                && giap.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis()) hieuUng(kich, "slowness", 2, 2);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !coBang(p)) return;
        switch (e.getCause()) {
            case FREEZE -> { e.setCancelled(true); return; }
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> e.setDamage(e.getDamage() * 0.5);
            default -> { }
        }
        AttributeInstance max = p.getAttribute(Compat.MAX_HEALTH);
        double con = p.getHealth() - e.getFinalDamage();
        if (max != null && con > 0 && con < max.getValue() * 0.3 && san(p, "tam", 60)) {
            hieuUng(p, "regeneration", 1, 5);
            hieuUng(p, "resistance", 1, 5);
            p.sendActionBar("§bBăng Tâm hộ thể!");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (e.getTo() == null || e.getFrom().getBlock().equals(e.getTo().getBlock())) return;
        Player p = e.getPlayer();
        if (!coBang(p)) return;
        String duoi = e.getTo().clone().subtract(0, 0.2, 0).getBlock().getType().name();
        if (duoi.contains("ICE") || duoi.contains("SNOW") || e.getTo().getBlock().getType() == Material.SNOW)
            hieuUng(p, "speed", 1, 3);
    }
}
