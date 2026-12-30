package com.tutien.dongmau;

import com.tutien.TuTienPlugin;
import com.tutien.data.PlayerData;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Huyết mạch "Dòng Máu" - bản thử: Băng Giá, 4 kỹ năng chủ động + 4 bị động. */
public class DongMauManager implements Listener, CommandExecutor {

    private static final int CAP_MAX = 10;
    private static final String[] TEN = {"Hàn Băng Tiễn", "Sương Giá Tân Tinh", "Băng Giáp", "Tuyệt Đối Linh Độ",
            "Hàn Thể", "Băng Phong", "Tuyết Bộ", "Hàn Tâm"};
    private static final int[] MO_KHOA = {1, 2, 4, 6, 1, 3, 5, 7};
    private static final int[] HOI = {5, 12, 30, 60};
    private static final String[] MO_TA = {
            "Bắn băng xa 20 ô, gây sát thương và làm chậm 3 giây",
            "Nổ băng quanh mình 5 ô, làm chậm mạnh 4 giây",
            "Kháng Sát Thương II và máu ảo trong 8 giây",
            "Đóng băng mọi kẻ địch trong 8 ô suốt 4 giây",
            "Miễn rét cóng, giảm 30% sát thương lửa",
            "Đòn đánh thường có 20% làm chậm địch",
            "Chạy nhanh hơn trên tuyết và băng",
            "Máu dưới 30%: nhận máu ảo, làm chậm địch gần (hồi 60s)"};
    private static final int[] O_MENU = {10, 12, 14, 16, 28, 30, 32, 34};

    private static final class Menu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private final TuTienPlugin plugin;
    private final NamespacedKey key;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, long[]> hoi = new HashMap<>();
    private final Map<UUID, Long> hanTam = new HashMap<>();

    public DongMauManager(TuTienPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "bang_tam");
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 10L);
    }

    // ================= DỮ LIỆU =================

    private PlayerData data(Player p) { return plugin.getDataManager().get(p); }
    private boolean thucTinh(PlayerData d) { return d != null && d.getExtraBool("dm_bang", false); }
    private int cap(PlayerData d) { return Math.max(1, d.getExtraInt("dm_cap", 1)); }
    private boolean co(PlayerData d, int kyNang) { return thucTinh(d) && cap(d) >= MO_KHOA[kyNang]; }
    private int chon(PlayerData d) { return Math.max(0, Math.min(3, d.getExtraInt("dm_chon", 0))); }

    private void themExp(Player p, int exp) {
        PlayerData d = data(p);
        int cap = cap(d);
        if (cap >= CAP_MAX) return;
        int co = d.getExtraInt("dm_exp", 0) + exp;
        while (cap < CAP_MAX && co >= cap * 100) {
            co -= cap * 100;
            cap++;
            p.sendMessage("§b❄ Dòng máu Băng Giá lên cấp " + cap + "!");
        }
        d.setExtraInt("dm_cap", cap);
        d.setExtraInt("dm_exp", cap >= CAP_MAX ? 0 : co);
    }

    /** Các dòng thêm vào bảng thông tin bên phải. */
    public List<String> dongThongTin(PlayerData d) {
        if (!thucTinh(d)) return List.of();
        return List.of("§b❄ Dòng máu: §fBăng Giá", "§7Huyết mạch: §bcấp " + cap(d), "§7Chiêu: §f" + TEN[chon(d)]);
    }

    // ================= LỆNH =================

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        PlayerData d = data(p);
        switch (cmd.getName().toLowerCase()) {
            case "thuctinhdongmau" -> {
                if (thucTinh(d)) { p.sendMessage("§eBạn đã thức tỉnh rồi. Xem /menudongmau"); return true; }
                d.setExtraBool("dm_bang", true);
                d.setExtraInt("dm_cap", 1);
                d.setExtraInt("dm_exp", 0);
                dua(p);
                p.sendTitle("§b§lTHỨC TỈNH", "§fDòng máu Băng Giá", 10, 60, 20);
                p.playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
                p.sendMessage("§7Cầm §bBăng Tâm§7: chuột phải dùng chiêu, ngồi + chuột phải đổi chiêu.");
            }
            case "menudongmau" -> moMenu(p);
            case "testdongmau" -> {
                if (!p.hasPermission("tutien.admin")) { p.sendMessage("§cChỉ admin dùng được."); return true; }
                if (!thucTinh(d)) { p.sendMessage("§cHãy /thuctinhdongmau trước."); return true; }
                d.setExtraInt("dm_cap", CAP_MAX);
                d.setExtraInt("dm_exp", 0);
                hoi.remove(p.getUniqueId());
                p.sendMessage("§aĐã lên cấp 10, mở hết 8 kỹ năng.");
            }
            default -> { return false; }
        }
        return true;
    }

    // ================= MENU & VẬT PHẨM =================

    private ItemStack icon(Material m, String ten, List<String> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(ten);
        meta.setLore(lore);
        it.setItemMeta(meta);
        return it;
    }

    private ItemStack bangTam() {
        ItemStack it = icon(Material.PAPER, "§b❄ Băng Tâm", List.of("§7Chuột phải: dùng chiêu", "§7Ngồi + chuột phải: đổi chiêu"));
        ItemMeta meta = it.getItemMeta();
        meta.setCustomModelData(920001);
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(meta);
        return it;
    }

    private boolean laBangTam(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    private void dua(Player p) {
        for (ItemStack i : p.getInventory().getContents()) if (laBangTam(i)) return;
        if (!p.getInventory().addItem(bangTam()).isEmpty()) p.sendMessage("§cTúi đầy, lấy Băng Tâm sau trong /menudongmau.");
    }

    private void moMenu(Player p) {
        PlayerData d = data(p);
        if (!thucTinh(d)) { p.sendMessage("§eHãy thức tỉnh trước: /thuctinhdongmau"); return; }
        Menu menu = new Menu();
        menu.inv = Bukkit.createInventory(menu, 45, "§8Dòng Máu Băng Giá");
        for (int i = 0; i < 8; i++) {
            boolean mo = co(d, i);
            List<String> lore = new ArrayList<>();
            lore.add(i < 4 ? "§eChủ động §7· hồi " + HOI[i] + "s" : "§aBị động");
            lore.add("§7" + MO_TA[i]);
            lore.add(!mo ? "§cMở ở cấp " + MO_KHOA[i] : i >= 4 ? "§aĐang hoạt động" : chon(d) == i ? "§aĐang chọn" : "§eBấm để chọn");
            Material m = !mo ? Material.GRAY_DYE : i < 4 ? Material.BLUE_ICE : Material.SNOWBALL;
            menu.inv.setItem(O_MENU[i], icon(m, "§b" + TEN[i], lore));
        }
        menu.inv.setItem(40, bangTam());
        p.openInventory(menu.inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getRawSlot() == 40) { dua(p); return; }
        for (int i = 0; i < 4; i++) {
            if (e.getRawSlot() == O_MENU[i] && co(data(p), i)) {
                data(p).setExtraInt("dm_chon", i);
                moMenu(p);
                return;
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    // ================= CHỦ ĐỘNG =================

    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!laBangTam(e.getItem())) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        PlayerData d = data(p);
        if (!thucTinh(d)) return;
        int k = chon(d);
        if (p.isSneaking()) {
            do { k = (k + 1) % 4; } while (!co(d, k));
            d.setExtraInt("dm_chon", k);
            p.sendActionBar("§bChiêu: " + TEN[k]);
            return;
        }
        long now = System.currentTimeMillis();
        long[] cd = hoi.computeIfAbsent(p.getUniqueId(), u -> new long[4]);
        if (cd[k] > now) { p.sendActionBar("§cHồi chiêu " + ((cd[k] - now) / 1000 + 1) + "s"); return; }
        cd[k] = now + HOI[k] * 1000L;
        dungChieu(p, k, cap(d));
        p.sendActionBar("§b❄ " + TEN[k]);
    }

    private void dungChieu(Player p, int k, int cap) {
        World w = p.getWorld();
        switch (k) {
            case 0 -> {
                var hit = w.rayTrace(p.getEyeLocation(), p.getEyeLocation().getDirection(), 20,
                        FluidCollisionMode.NEVER, true, 0.5, en -> diChDuoc(p, en));
                double xa = hit == null ? 20 : hit.getHitPosition().distance(p.getEyeLocation().toVector());
                for (double i = 1; i < xa; i += 0.5)
                    w.spawnParticle(Particle.SNOWFLAKE, p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(i)), 2, 0, 0, 0, 0);
                if (hit != null && hit.getHitEntity() instanceof LivingEntity le) danh(p, le, 8 + 2 * cap, 2, 60);
                w.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT_FREEZE, 1f, 1.4f);
            }
            case 1 -> {
                w.spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 200, 2.5, 0.5, 2.5, 0.05);
                for (LivingEntity le : quanh(p, 5)) danh(p, le, 6 + cap, 3, 80);
                w.playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.8f);
            }
            case 2 -> {
                hieuUng(p, "resistance", 1, 160);
                hieuUng(p, "absorption", 1 + cap / 4, 160);
                w.spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 80, 0.5, 1, 0.5, 0.02);
                w.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.7f);
            }
            default -> {
                w.spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 600, 4, 1.5, 4, 0.02);
                for (LivingEntity le : quanh(p, 8)) danh(p, le, 15 + 3 * cap, 6, 80);
                w.playSound(p.getLocation(), Sound.ENTITY_WITHER_BREAK_BLOCK, 0.7f, 1.6f);
            }
        }
    }

    private boolean diChDuoc(Player p, Entity en) {
        if (en == p || !(en instanceof LivingEntity le) || en instanceof ArmorStand || le.isInvulnerable() || le.isDead()) return false;
        if (en instanceof Tameable t && p.equals(t.getOwner())) return false;
        if (en instanceof Player o) return p.getWorld().getPVP() && o.getGameMode() != GameMode.CREATIVE && o.getGameMode() != GameMode.SPECTATOR;
        return true;
    }

    private List<LivingEntity> quanh(Player p, double r) {
        List<LivingEntity> ds = new ArrayList<>();
        for (Entity en : p.getNearbyEntities(r, r, r)) if (diChDuoc(p, en)) ds.add((LivingEntity) en);
        return ds;
    }

    /** Chỉ gắn hiệu ứng khi sát thương thật sự trúng (tôn trọng vùng bảo vệ). */
    private void danh(Player p, LivingEntity le, double sat, int cham, int ticks) {
        double truoc = le.getHealth() + le.getAbsorptionAmount();
        le.damage(sat, p);
        if (le.getHealth() + le.getAbsorptionAmount() >= truoc) return;
        hieuUng(le, "slowness", cham, ticks);
        le.setFreezeTicks(Math.max(le.getFreezeTicks(), ticks));
    }

    private void hieuUng(LivingEntity le, String id, int amp, int ticks) {
        PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(id));
        if (type != null) le.addPotionEffect(new PotionEffect(type, ticks, amp));
    }

    // ================= BỊ ĐỘNG =================

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        PlayerData d = data(p);
        if (!thucTinh(d)) return;
        switch (e.getCause()) {
            case FREEZE -> e.setCancelled(true);
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> e.setDamage(e.getDamage() * 0.7);
            default -> { }
        }
        var max = p.getAttribute(com.tutien.compat.Compat.MAX_HEALTH);
        long now = System.currentTimeMillis();
        if (!e.isCancelled() && co(d, 7) && max != null && p.getHealth() - e.getFinalDamage() < max.getValue() * 0.3
                && hanTam.getOrDefault(p.getUniqueId(), 0L) <= now) {
            hanTam.put(p.getUniqueId(), now + 60_000);
            hieuUng(p, "absorption", 3, 160);
            for (LivingEntity le : quanh(p, 5)) hieuUng(le, "slowness", 3, 80);
            p.sendActionBar("§b❄ Hàn Tâm kích hoạt!");
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onHit(EntityDamageByEntityEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity le)) return;
        if (co(data(p), 5) && ThreadLocalRandom.current().nextInt(5) == 0) hieuUng(le, "slowness", 1, 60);
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        Player p = e.getEntity().getKiller();
        if (p == null || p == e.getEntity() || e.getEntity() instanceof ArmorStand || !thucTinh(data(p))) return;
        themExp(p, e.getEntity() instanceof Player ? 30 : 10);
    }

    // ================= THANH TIẾN TRÌNH =================

    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = data(p);
            if (d == null) continue;
            if (thucTinh(d) && co(d, 6)) {
                Block duoi = p.getLocation().subtract(0, 0.2, 0).getBlock();
                String ten = duoi.getType().name() + p.getLocation().getBlock().getType().name();
                if (ten.contains("SNOW") || ten.contains("ICE")) hieuUng(p, "speed", 1, 30);
            }
            long max = d.getMaxLinhKhi();
            long current = Math.max(0L, d.getLinhKhi());
            float progress = !d.isPhamNhan() && max > 0
                    ? (float) Math.min(1.0, (double) current / (double) max)
                    : 0f;
            int percent = Math.round(progress * 100);
            String dongMau = thucTinh(d)
                    ? "§b❄ Dòng máu: Băng Giá §7cấp " + cap(d)
                    : "§7Dòng máu: Chưa thức tỉnh";
            String tuVi = d.isPhamNhan()
                    ? "§8| §aTu vi: §7Phàm Nhân"
                    : "§8| §aTu vi: " + d.getRealmDisplay() + " §b" + gon(current) + "/" + gon(max) + " §e" + percent + "%";
            Component title = LegacyComponentSerializer.legacySection().deserialize(dongMau + " " + tuVi);
            BossBar.Color color = thucTinh(d) ? BossBar.Color.BLUE : BossBar.Color.GREEN;
            BossBar bar = bars.get(p.getUniqueId());
            if (bar == null) {
                bar = BossBar.bossBar(title, progress, color, BossBar.Overlay.NOTCHED_10);
                bars.put(p.getUniqueId(), bar);
                p.showBossBar(bar);
            } else {
                bar.name(title);
                bar.progress(progress);
                bar.color(color);
            }
        }
    }

    private String gon(long value) {
        if (value >= 1_000_000_000_000L) return String.format("%.1fT", value / 1_000_000_000_000.0);
        if (value >= 1_000_000_000L) return String.format("%.1fB", value / 1_000_000_000.0);
        if (value >= 1_000_000L) return String.format("%.1fM", value / 1_000_000.0);
        if (value >= 1_000L) return String.format("%.1fK", value / 1_000.0);
        return Long.toString(value);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        BossBar bar = bars.remove(e.getPlayer().getUniqueId());
        if (bar != null) e.getPlayer().hideBossBar(bar);
    }
}
