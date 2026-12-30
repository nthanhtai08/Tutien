package com.tutien.linhqua;

import com.tutien.TuTienPlugin;
import com.tutien.data.PlayerData;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** Linh quả: chuột phải để dùng. */
public class LinhQua implements Listener {
    /** Đánh dấu cảnh giới đã dùng linh quả: đột phá không phát thưởng tiền (chống lạm phát). */
    public static final String USED_KEY = "linhqua_stage";

    public enum Type {
        LINH_DAO(Material.APPLE, "§d§lLinh Đào", 500_000, "§7Tăng ngay 10% Linh Khí của kỳ hiện tại"),
        NHAN_SAM(Material.CARROT, "§a§lLinh Nhân Sâm", 2_000_000, "§7Tốc độ tu luyện x2 trong 30 phút"),
        DAI_HOI(Material.GOLDEN_CARROT, "§6§lĐại Hồi Nhân Sâm", 10_000_000, "§7Vượt 1 kỳ (kỳ cuối: đầy Linh Khí)"),
        CUU_CHUYEN(Material.GOLDEN_APPLE, "§c§lCửu Chuyển Tiên Quả", 80_000_000, "§7Lên kỳ cuối và đầy Linh Khí");

        public final Material material;
        public final String name, effect;
        public final long price;
        Type(Material material, String name, long price, String effect) {
            this.material = material; this.name = name; this.price = price; this.effect = effect;
        }
    }

    private final TuTienPlugin plugin;

    public LinhQua(TuTienPlugin plugin) { this.plugin = plugin; }

    private NamespacedKey key() { return new NamespacedKey(plugin, "linh_qua"); }

    public ItemStack create(Type type) {
        ItemStack item = new ItemStack(type.material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(type.name);
        meta.setLore(List.of(type.effect, "§eChuột phải để dùng"));
        meta.getPersistentDataContainer().set(key(), PersistentDataType.STRING, type.name());
        item.setItemMeta(meta);
        return item;
    }

    private Type typeOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(key(), PersistentDataType.STRING);
        for (Type t : Type.values()) if (t.name().equals(id)) return t;
        return null;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Type type = typeOf(e.getItem());
        if (type == null) return;
        e.setCancelled(true); // không cho trồng hoặc ăn như đồ thường
        ItemStack item = e.getItem();
        if (use(e.getPlayer(), type)) item.setAmount(item.getAmount() - 1);
    }

    /** Không cho đem linh quả cho thú ăn. */
    @EventHandler(ignoreCancelled = true)
    public void onFeed(PlayerInteractEntityEvent e) {
        EquipmentSlot hand = e.getHand();
        if (typeOf(e.getPlayer().getInventory().getItem(hand)) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent e) {
        if (typeOf(e.getItem()) != null) e.setCancelled(true);
    }

    private boolean use(Player p, Type type) {
        PlayerData data = plugin.getDataManager().get(p);
        if (data == null) return false;
        if (data.isInBreakthroughTrial()) { p.sendMessage("§cKhông thể dùng khi đang độ kiếp."); return false; }
        if (type == Type.NHAN_SAM) {
            if (data.hasBuff("linhqua_boost")) { p.sendMessage("§cDược lực cũ chưa tan."); return false; }
            data.addBuff("linhqua_boost", 30 * 60_000L);
        } else {
            boolean lastRank = !data.getStage().hasNextRank(data.getRank());
            boolean full = data.getLinhKhi() >= data.getMaxLinhKhi();
            if (lastRank && full) { p.sendMessage("§cĐã viên mãn, hãy đột phá bằng /dotpha."); return false; }
            data.setExtraInt(USED_KEY, data.getStage().ordinal() + 1);
            if (type == Type.LINH_DAO) {
                data.addRawLinhKhi(Math.max(1L, data.getMaxLinhKhi() / 10));
            } else if (type == Type.DAI_HOI && !lastRank) {
                data.setRank(data.getRank() + 1);
                data.setLinhKhi(0);
                data.setPendingBreakthrough(false);
            } else {
                data.setRank(data.getStage().getMaxRank());
                data.setLinhKhi(data.getMaxLinhKhi());
                data.setPendingBreakthrough(false);
            }
            plugin.getCombatListener().updatePlayerStats(p, data);
            plugin.getNametagManager().updateNametag(p, data);
            if (data.getLinhKhi() >= data.getMaxLinhKhi())
                plugin.getBreakthroughManager().notifyBreakthroughReady(p, data);
        }
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.3f);
        p.sendMessage("§aĐã dùng " + type.name + "§a. Cảnh giới: " + data.getStage().getFullDisplay(data.getRank()));
        return true;
    }
}
