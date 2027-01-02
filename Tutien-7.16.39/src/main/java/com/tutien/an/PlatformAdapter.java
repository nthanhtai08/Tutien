package com.tutien.an;

import com.tutien.PlatformUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Nhận diện Floodgate bằng reflection nên không bắt buộc cài Floodgate để build/chạy. */
public final class PlatformAdapter {
    private final Map<UUID, Boolean> cache = new ConcurrentHashMap<>();

    public boolean isBedrock(Player p) {
        return cache.computeIfAbsent(p.getUniqueId(), id -> {
            try {
                var plugin = Bukkit.getPluginManager().getPlugin("floodgate");
                if (plugin != null) {
                    Class<?> c = Class.forName("org.geysermc.floodgate.api.FloodgateApi", true, plugin.getClass().getClassLoader());
                    Object api = c.getMethod("getInstance").invoke(null);
                    return (Boolean) c.getMethod("isFloodgatePlayer", UUID.class).invoke(api, id);
                }
            } catch (ReflectiveOperationException | LinkageError ignored) {}
            return PlatformUtil.isBedrock(p); // Geyser không kèm Floodgate API
        });
    }

    public ClientProfile profile(Player p, String mode) {
        boolean bedrock = isBedrock(p);
        boolean touch = "mobile".equals(mode) || (!"pc".equals(mode) && bedrock);
        return new ClientProfile(bedrock, touch);
    }

    public void forget(UUID id) { cache.remove(id); }
}
