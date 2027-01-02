package com.tutien.item;

import com.tutien.TuTienPlugin;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/** Chỉ số trang bị tích hợp sẵn, thay cho MMOItems/MythicLib. */
public class ItemStatManager implements Listener, CommandExecutor, TabCompleter {
    /** id -> tên hiển thị */
    private static final Map<String, String> STATS = new LinkedHashMap<>();
    static {
        STATS.put("cong", "§cSát thương %");
        STATS.put("thu", "§9Giảm sát thương %");
        STATS.put("mau", "§aTim cộng thêm");
        STATS.put("tuluyen", "§bTốc độ tu luyện %");
    }

    private final TuTienPlugin plugin;
    private final Map<UUID, Double> lastHearts = new HashMap<>();

    public ItemStatManager(TuTienPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::refreshHealth, 40L, 40L);
    }

    private NamespacedKey key(String stat) { return new NamespacedKey(plugin, "item_" + stat); }

    /** Tổng chỉ số từ giáp và đồ cầm trên hai tay. */
    public double total(Player p, String stat) {
        double sum = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HAND, EquipmentSlot.OFF_HAND,
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack it = p.getInventory().getItem(slot);
            if (it == null || !it.hasItemMeta()) continue;
            // Giáp chỉ cầm trên tay thì không tính
            boolean hand = slot == EquipmentSlot.HAND || slot == EquipmentSlot.OFF_HAND;
            EquipmentSlot natural = it.getType().getEquipmentSlot();
            if (hand && natural != EquipmentSlot.HAND && natural != EquipmentSlot.OFF_HAND) continue;
            sum += it.getItemMeta().getPersistentDataContainer()
                    .getOrDefault(key(stat), PersistentDataType.DOUBLE, 0.0);
        }
        return sum;
    }

    private void refreshHealth() {
        lastHearts.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
        for (Player p : Bukkit.getOnlinePlayers()) {
            double hearts = total(p, "mau");
            Double old = lastHearts.put(p.getUniqueId(), hearts);
            if (p.isDead() || (old == null ? hearts == 0 : old == hearts)) continue;
            var data = plugin.getDataManager().get(p);
            if (data != null) plugin.getCombatListener().updatePlayerStats(p, data);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        Object src = e.getDamager() instanceof Projectile pr ? pr.getShooter() : e.getDamager();
        if (src instanceof Player a) e.setDamage(e.getDamage() * (1 + total(a, "cong") / 100.0));
        if (e.getEntity() instanceof Player v)
            e.setDamage(e.getDamage() * (1 - Math.min(80, total(v, "thu")) / 100.0));
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] args) {
        if (!(s instanceof Player p)) { s.sendMessage("Chỉ dùng trong game."); return true; }
        if (args.length != 2 || !STATS.containsKey(args[0].toLowerCase(Locale.ROOT))) {
            s.sendMessage("§e/ttitem <cong|thu|mau|tuluyen> <số> §7(0 để xóa)");
            return true;
        }
        String stat = args[0].toLowerCase(Locale.ROOT);
        double value;
        try { value = Double.parseDouble(args[1]); }
        catch (NumberFormatException ex) { s.sendMessage("§cSố không hợp lệ."); return true; }
        if (!(value >= 0 && value <= 1000)) { s.sendMessage("§cChỉ nhận từ 0 đến 1000."); return true; }
        ItemStack it = p.getInventory().getItemInMainHand();
        ItemMeta meta = it.getItemMeta();
        if (it.getType().isAir() || meta == null) { s.sendMessage("§cHãy cầm một vật phẩm."); return true; }

        var pdc = meta.getPersistentDataContainer();
        if (value == 0) pdc.remove(key(stat));
        else pdc.set(key(stat), PersistentDataType.DOUBLE, value);

        List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        lore.removeIf(line -> line.startsWith(STATS.get(stat) + ":"));
        if (value != 0) lore.add(STATS.get(stat) + ": +" + value);
        meta.setLore(lore);
        it.setItemMeta(meta);
        s.sendMessage("§aĐã cập nhật vật phẩm.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String a, String[] args) {
        if (args.length != 1) return List.of();
        return STATS.keySet().stream().filter(k -> k.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
    }
}
