package com.tutien.an;

import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** Rồng châu Á dựng bằng BlockDisplay, lượn vòng quanh chủ Ấn. Không cần ModelEngine hay resource pack. */
final class DragonDisplay {
    private final Plugin plugin;
    private final PlatformAdapter platform;
    private final ConfigurationSection c;
    private final Map<UUID, List<BlockDisplay>> dragons = new HashMap<>();

    DragonDisplay(Plugin plugin, PlatformAdapter platform, ConfigurationSection seals) {
        this.plugin = plugin; this.platform = platform; this.c = seals;
    }

    /** Gọi mỗi 2 tick khi Ấn đang bật. */
    void update(Player p, int tier, int frame) {
        // Đã gán skill MythicMobs cho rồng thì dùng model đó thay bản dựng sẵn.
        if (!c.getBoolean("vfx.dragon.enabled") || tier < c.getInt("vfx.models.dragon-min-tier")
                || !c.getString("vfx.mythic-skills.dragon", "").isBlank()) {
            remove(p.getUniqueId());
            return;
        }
        double radius = Math.max(1, c.getDouble("vfx.dragon.radius"));
        double height = c.getDouble("vfx.dragon.height");
        float scale = (float) c.getDouble("vfx.dragon.scale");
        double head = frame * c.getDouble("vfx.dragon.speed");          // radian
        double gap = DragonParts.SPACING * scale / 16.0 / radius;       // góc giữa hai đốt

        Location base = p.getLocation();
        Location[] path = new Location[DragonParts.SEGMENTS];
        for (int i = 0; i < path.length; i++) {
            double a = head - i * gap;
            path[i] = new Location(p.getWorld(),
                    base.getX() + Math.cos(a) * radius,
                    base.getY() + height + Math.sin(a * 3) * 0.35,       // uốn lượn lên xuống
                    base.getZ() + Math.sin(a) * radius,
                    (float) Math.toDegrees(a), 0);                       // nhìn theo tiếp tuyến
        }

        List<BlockDisplay> list = dragons.get(p.getUniqueId());
        if (list == null || list.stream().anyMatch(d -> !d.isValid() || !d.getWorld().equals(p.getWorld()))) {
            remove(p.getUniqueId());
            list = new ArrayList<>();
            for (Object[] part : DragonParts.PARTS) list.add(spawn(path[(int) part[0]], part, scale));
            dragons.put(p.getUniqueId(), list);
        }
        for (int i = 0; i < list.size(); i++) list.get(i).teleport(path[(int) DragonParts.PARTS[i][0]]);

        if (frame % 10 != 0) return;
        for (Player v : p.getWorld().getPlayers()) {
            if (!v.canSee(p)) continue;
            if (!platform.isBedrock(v)) list.forEach(d -> v.showEntity(plugin, d));
            else if (v.getLocation().distanceSquared(base) <= 32 * 32) {
                // Bedrock: vệt hạt theo thân rồng.
                for (int i = 0; i < path.length; i += 2)
                    v.spawnParticle(Particle.END_ROD, path[i], 1, 0, 0, 0, 0);
            }
        }
    }

    private BlockDisplay spawn(Location at, Object[] part, float scale) {
        float unit = scale / 16f;
        float sx = (float) part[5] * unit, sy = (float) part[6] * unit, sz = (float) part[7] * unit;
        Vector3f corner = new Vector3f((float) part[2] * unit - sx / 2, (float) part[3] * unit - sy / 2,
                (float) part[4] * unit - sz / 2);
        return at.getWorld().spawn(at, BlockDisplay.class, d -> {
            d.setPersistent(false);
            d.setVisibleByDefault(false);
            d.setTeleportDuration(2);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setBlock(((Material) part[1]).createBlockData());
            d.setTransformation(new Transformation(corner, new Quaternionf(), new Vector3f(sx, sy, sz), new Quaternionf()));
        });
    }

    void remove(UUID id) {
        List<BlockDisplay> list = dragons.remove(id);
        if (list != null) list.forEach(BlockDisplay::remove);
    }
}
