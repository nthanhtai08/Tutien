package com.tutien.an;

import com.tutien.TuTienPlugin;
import com.tutien.data.PlayerData;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.function.BiFunction;

/** %seal_...% và %cultivation_...%. Chỉ gọi lớp này khi server có PlaceholderAPI. */
public final class SealPlaceholders {
    private SealPlaceholders() {}

    public static void register(TuTienPlugin plugin, SealManager m) {
        expansion("seal", (p, key) -> {
            SealData d = m.peek(p);
            RealmTier t = m.bridge().tier(p);
            return switch (key) {
                case "name" -> d.equipped ? d.type.display : "";
                case "level" -> String.valueOf(d.level);
                case "exp_pct" -> String.valueOf(Math.min(100, d.exp * 100 / Math.max(1, m.calc().expToNext(d.level))));
                case "realm" -> t.name();
                case "mastery" -> String.valueOf((int) d.mastery);
                case "cd_q" -> String.valueOf(m.cooldownLeft(p, "skill1"));
                case "cd_f" -> String.valueOf(m.cooldownLeft(p, "skill3"));
                case "finisher_ready" -> String.valueOf(m.isActive(p)
                        && d.level >= m.config().getInt(d.type.configPrefix + "skills.finisher.min-level")
                        && t.index() >= m.config().getInt(d.type.configPrefix + "skills.finisher.min-tier")
                        && m.cooldownLeft(p, "finisher") == 0);
                case "input_mode" -> m.platform().profile(p, d.inputMode).touch() ? "mobile" : "pc";
                default -> null;
            };
        });
        expansion("cultivation", (p, key) -> {
            PlayerData d = plugin.getDataManager().get(p);
            return switch (key) {
                case "realm" -> d.getRealmName();
                case "qi" -> String.valueOf(d.getLinhKhi());
                case "breakthrough" -> String.valueOf(!d.isPhamNhan() && d.getLinhKhi() >= d.getMaxLinhKhi());
                default -> null;
            };
        });
    }

    private static void expansion(String id, BiFunction<Player, String, String> resolver) {
        new PlaceholderExpansion() {
            @Override public String getIdentifier() { return id; }
            @Override public String getAuthor() { return "TuTien"; }
            @Override public String getVersion() { return "1.0"; }
            @Override public boolean persist() { return true; }
            @Override public String onRequest(OfflinePlayer off, String params) {
                Player p = off == null ? null : off.getPlayer();
                return p == null ? "" : resolver.apply(p, params);
            }
        }.register();
    }
}
