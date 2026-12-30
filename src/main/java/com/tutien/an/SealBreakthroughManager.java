package com.tutien.an;

import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Phá cảnh Ấn: trả tài nguyên -> chịu kiếp 5 giây -> tung xác suất. */
public final class SealBreakthroughManager {
    private final SealManager m;
    private final Map<UUID, Integer> running = new HashMap<>(); // số giây còn lại

    SealBreakthroughManager(SealManager m) { this.m = m; }

    public boolean isRunning(UUID id) { return running.containsKey(id); }
    public void cancel(UUID id) { running.remove(id); }

    public void start(Player p) {
        SealData d = m.data(p);
        ConfigurationSection c = m.config();
        RealmTier t = m.bridge().tier(p);
        String error = null;
        if (!d.equipped) error = "Chưa đeo Ấn.";
        else if (isRunning(p.getUniqueId())) error = "Đang độ kiếp.";
        else if (d.deviated()) error = "Đang tẩu hỏa nhập ma.";
        else if (d.level < d.unlockedCap) error = "Cần Ấn cấp " + d.unlockedCap + " mới phá cảnh được.";
        else if (d.unlockedCap >= 100) error = "Ấn đã viên mãn.";
        else if (d.unlockedCap >= t.maxLevel()) error = "Tu vi " + t.name() + " chưa đủ, hãy đột phá cảnh giới trước.";
        Material mat = Material.matchMaterial(c.getString("breakthrough.item", "EMERALD"));
        int amount = c.getInt("breakthrough.amount-per-step", 8) * (d.unlockedCap / 10);
        if (error == null && (mat == null || !p.getInventory().containsAtLeast(new ItemStack(mat), amount)))
            error = "Cần " + amount + " " + mat + ".";
        if (error != null) { p.sendMessage("§c" + error); return; }
        p.getInventory().removeItem(new ItemStack(mat, amount));
        m.interrupt(p);
        running.put(p.getUniqueId(), c.getInt("breakthrough.seconds", 5));
        p.sendMessage("§5Thiên kiếp giáng xuống, hãy trụ vững!");
    }

    /** Gọi mỗi giây. */
    void tick(Player p) {
        Integer left = running.get(p.getUniqueId());
        if (left == null) return;
        ConfigurationSection c = m.config();
        p.getWorld().strikeLightningEffect(p.getLocation());
        double hurt = p.getHealth() * c.getDouble("breakthrough.damage-ratio", 0.1);
        p.setHealth(Math.max(1, p.getHealth() - hurt)); // không giết người chơi
        if (left > 1) { running.put(p.getUniqueId(), left - 1); return; }
        running.remove(p.getUniqueId());

        SealData d = m.data(p);
        double chance = Math.max(c.getDouble("breakthrough.min-chance", 0.3),
                c.getDouble("breakthrough.base-chance", 0.95) - d.unlockedCap / 10 * c.getDouble("breakthrough.chance-drop", 0.07))
                + d.mastery / 100 * c.getDouble("breakthrough.mastery-bonus", 0.1);
        if (ThreadLocalRandom.current().nextDouble() < chance) {
            d.unlockedCap += 10;
            d.mastery = Math.min(100, d.mastery + 3);
            p.sendTitle("§6Phá Cảnh", "§fTrần cấp Ấn: " + d.unlockedCap, 5, 50, 10);
        } else {
            d.exp = 0;
            p.sendMessage("§cPhá cảnh thất bại.");
            if (ThreadLocalRandom.current().nextDouble() < c.getDouble("breakthrough.deviation-chance", 0.25)) {
                d.deviationUntil = System.currentTimeMillis() + c.getLong("breakthrough.deviation-seconds", 120) * 1000;
                m.deactivate(p);
                p.sendMessage("§4Tẩu hỏa nhập ma! Tạm thời không dùng được Ấn.");
            }
        }
        m.bridge().save(p, d);
    }
}
