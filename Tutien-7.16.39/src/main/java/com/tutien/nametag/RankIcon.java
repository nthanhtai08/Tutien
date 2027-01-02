package com.tutien.nametag;

import com.tutien.TuTienPlugin;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

/** Icon theo group LuckPerms, khai báo ở config.yml > rank-icon. Xếp trên = ưu tiên hơn. */
public final class RankIcon {
    private RankIcon() {}

    /** Icon kèm một dấu cách, hoặc chuỗi rỗng nếu không thuộc rank nào. */
    public static String of(TuTienPlugin plugin, Player p) {
        var cfg = plugin.getConfig();
        if (!cfg.getBoolean("rank-icon.enabled")) return "";
        List<Map<?, ?>> ranks = cfg.getMapList("rank-icon.ranks");
        for (Map<?, ?> r : ranks) {
            Object group = r.get("group"), icon = r.get("icon");
            if (group == null || icon == null) continue;
            String node = "group." + String.valueOf(group).toLowerCase(java.util.Locale.ROOT);
            // LuckPerms đặt node này cho thành viên; isPermissionSet để OP không dính mọi rank
            if (p.isPermissionSet(node) && p.hasPermission(node))
                return ChatColor.translateAlternateColorCodes('&', String.valueOf(icon)) + "§r ";
        }
        String macDinh = cfg.getString("rank-icon.default", "");
        return macDinh == null || macDinh.isEmpty() ? ""
                : ChatColor.translateAlternateColorCodes('&', macDinh) + "§r ";
    }
}
