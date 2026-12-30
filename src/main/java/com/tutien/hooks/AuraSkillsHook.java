package com.tutien.hooks;

import com.tutien.TuTienPlugin;
import com.tutien.data.PlayerData;
import dev.aurelium.auraskills.api.AuraSkillsApi;
import dev.aurelium.auraskills.api.stat.Stat;
import dev.aurelium.auraskills.api.stat.StatModifier;
import dev.aurelium.auraskills.api.stat.Stats;
import dev.aurelium.auraskills.api.user.SkillsUser;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Cộng chỉ số AuraSkills theo số lần đột phá.
 * Chỉ được khởi tạo khi server có AuraSkills.
 * Không cộng HEALTH để giữ đúng luật "mỗi lần đột phá +1 tim".
 */
public class AuraSkillsHook {
    private final TuTienPlugin plugin;

    public AuraSkillsHook(TuTienPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::sync, 40L, 100L);
    }

    private void sync() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerData data = plugin.getDataManager().get(player);
            SkillsUser user = AuraSkillsApi.get().getUser(player.getUniqueId());
            if (data == null || user == null || !user.isLoaded()) continue;
            int count = data.getBreakthroughCount();
            apply(user, "tutien_strength", Stats.STRENGTH, count, "strength");
            apply(user, "tutien_toughness", Stats.TOUGHNESS, count, "toughness");
            apply(user, "tutien_wisdom", Stats.WISDOM, count, "wisdom");
        }
    }

    private void apply(SkillsUser user, String name, Stat stat, int count, String key) {
        double value = count * plugin.getConfig().getDouble("auraskills.per-breakthrough." + key, 0.5);
        StatModifier old = user.getStatModifier(name);
        if (old != null && old.value() == value) return;
        user.removeStatModifier(name);
        if (value > 0) user.addStatModifier(new StatModifier(name, stat, value));
    }
}
