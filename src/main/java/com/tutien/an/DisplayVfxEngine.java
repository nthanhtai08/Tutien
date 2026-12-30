package com.tutien.an;

import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.meta.ItemMeta;
import org.joml.Quaternionf;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;

/** Java thấy ItemDisplay; Bedrock thấy vòng hạt. Mật độ hạt tính riêng cho TỪNG người xem. */
public final class DisplayVfxEngine {
    private final Plugin plugin;
    private final PlatformAdapter platform;
    private final double bedrockMul;
    private final ConfigurationSection c;
    private final DragonDisplay dragon;
    /** Vòng ấn: phần tử 0 là lõi, còn lại là các lưỡi kiếm. */
    private final Map<UUID, List<ItemDisplay>> wheels = new HashMap<>();
    private final Map<UUID, List<Entity>> temps = new HashMap<>();

    public DisplayVfxEngine(Plugin plugin, PlatformAdapter platform, ConfigurationSection seals) {
        this.plugin = plugin;
        this.platform = platform;
        this.c = seals;
        this.dragon = new DragonDisplay(plugin, platform, seals);
        this.bedrockMul = seals.getDouble("emulator-support.bedrock-particle-multiplier", 0.5);
    }

    public void particle(Location l, Particle type, Object data, int count, double spread) {
        for (Player v : l.getWorld().getPlayers()) {
            if (v.getLocation().distanceSquared(l) > 32 * 32) continue;
            int n = platform.isBedrock(v) ? Math.max(1, (int) Math.round(count * bedrockMul)) : count;
            v.spawnParticle(type, l, n, spread, spread, spread, 0.01, data);
        }
    }

    public void ring(Location center, Color color, double radius, int points) {
        Particle.DustOptions dust = new Particle.DustOptions(color, 1.2f);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            particle(center.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius), Particle.DUST, dust, 1, 0);
        }
    }

    /** Gọi mỗi 2 tick khi ấn đang bật. Java thấy vòng kiếm xoay, Bedrock thấy vòng hạt. */
    public void aura(Player p, RealmTier t, int frame) {
        if (p.isInvisible() || p.getGameMode() == GameMode.SPECTATOR) { remove(p.getUniqueId()); return; }
        Vector forward = p.getLocation().getDirection().setY(0);
        if (forward.lengthSquared() < 1e-4) {
            double yaw = Math.toRadians(p.getLocation().getYaw());
            forward = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        }
        forward.normalize();
        dragon.update(p, t.index(), frame);
        Location loc = p.getLocation().add(forward.clone().multiply(-0.6)).add(0, 1.35, 0);
        loc.setPitch(0);

        double radius = c.getDouble("vfx.wheel.radius", 1.1);
        int blades = Math.max(3, Math.min(24, c.getInt("vfx.wheel.blades", 10)));
        List<ItemDisplay> w = wheels.get(p.getUniqueId());
        if (w == null || w.stream().anyMatch(d -> !d.isValid() || !d.getWorld().equals(p.getWorld()))) {
            removeWheel(p.getUniqueId());
            w = new ArrayList<>();
            for (int i = 0; i <= blades; i++) w.add(display(loc));
            wheels.put(p.getUniqueId(), w);
        }
        ItemStack core = item("vfx.wheel.core", t.sigil());
        ItemStack blade = item("vfx.wheel.blade", Material.NETHERITE_SWORD);
        double spin = Math.toRadians(c.getDouble("vfx.wheel.spin-degrees-per-tick", 3) * frame);
        for (int i = 0; i < w.size(); i++) {
            ItemDisplay d = w.get(i);
            d.setItemStack(i == 0 ? core : blade);
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(2);
            if (i == 0) {
                d.setTransformation(transform(0, 0, (float) -spin, 0.9f));
            } else {
                double a = spin + Math.PI * 2 * (i - 1) / (w.size() - 1);
                d.setTransformation(transform((float) (Math.cos(a) * radius), (float) (Math.sin(a) * radius),
                        pointing(a), 0.7f));
            }
            d.teleport(loc);
        }
        if (frame % 10 != 0) return;
        for (ItemDisplay d : w) showToJava(p, d);
        // Fallback cho người xem Bedrock: vòng hạt đứng sau lưng.
        Vector side = forward.clone().crossProduct(new Vector(0, 1, 0));
        Particle.DustOptions dust = new Particle.DustOptions(t.color(), 1.0f);
        for (Player v : bedrockViewers(loc)) {
            if (!v.canSee(p)) continue;
            int points = Math.max(6, (int) (32 * bedrockMul));
            for (int i = 0; i < points; i++) {
                double a = Math.PI * 2 * i / points;
                v.spawnParticle(Particle.DUST, loc.clone().add(side.clone().multiply(Math.cos(a) * radius))
                        .add(0, Math.sin(a) * radius, 0), 1, dust);
            }
        }
        particle(p.getLocation().add(0, 0.2, 0), Particle.FLAME, null, 4, 0.3);
    }

    /** Trận đồ dưới chân: hai vòng tròn và một ngôi sao. */
    public void array(Location center, Color color, double radius) {
        Location base = center.clone().add(0, 0.15, 0);
        ring(base, color, radius, (int) (radius * 9));
        ring(base, color, radius * 0.6, (int) (radius * 6));
        Particle.DustOptions dust = new Particle.DustOptions(color, 1.0f);
        for (int k = 0; k < 6; k++) {
            double a = Math.PI * 2 * k / 6, b = Math.PI * 2 * (k + 2) / 6;
            for (double f = 0; f < 1; f += 0.125) {
                double x = (Math.cos(a) * (1 - f) + Math.cos(b) * f) * radius;
                double z = (Math.sin(a) * (1 - f) + Math.sin(b) * f) * radius;
                particle(base.clone().add(x, 0, z), Particle.DUST, dust, 1, 0);
            }
        }
    }

    /** Mưa kiếm của Đòn kết. Chỉ là hình ảnh, sát thương do chiêu tự tính. */
    public void swordRain(Player owner, Material material, Color color, double radius) {
        int count = Math.max(1, Math.min(48, c.getInt("vfx.rain.count", 24)));
        ItemStack sword = item("vfx.rain.sword-" + material.name(), material);
        Location center = owner.getLocation();
        List<Entity> list = temps.computeIfAbsent(owner.getUniqueId(), k -> new ArrayList<>());
        List<ItemDisplay> wave = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double r = radius * Math.sqrt((i + 0.5) / count), a = i * 2.399963; // rải đều kiểu hoa hướng dương
            Location ground = center.clone().add(Math.cos(a) * r, 0.6, Math.sin(a) * r);
            ground.setPitch(0);
            ItemDisplay d = display(ground.clone().add(0, 8, 0));
            d.setItemStack(sword);
            d.setTeleportDuration(8);
            d.setTransformation(transform(0, 0, pointing(-Math.PI / 2), 1.4f));
            showToJava(owner, d);
            wave.add(d);
            list.add(d);
            for (Player v : bedrockViewers(ground)) {
                for (double y = 0; y < 3; y += 1 / Math.max(0.25, bedrockMul) * 0.4) {
                    v.spawnParticle(Particle.DUST, ground.clone().add(0, y, 0), 1, new Particle.DustOptions(color, 1.3f));
                }
            }
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> wave.forEach(d -> {
            if (d.isValid()) d.teleport(d.getLocation().subtract(0, 8, 0));
        }), 3L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            wave.forEach(ItemDisplay::remove);
            list.removeAll(wave);
        }, 40L);
    }

    /** Đường chém: một tấm BlockDisplay mỏng, quét rộng ra rồi biến mất. */
    public void slash(Player owner, Material material, float length, float roll) {
        Location loc = owner.getEyeLocation().add(0, -0.4, 0);
        loc.setPitch(0);
        BlockDisplay d = temp(owner, loc, BlockDisplay.class, 8);
        d.setBlock(material.createBlockData());
        float dist = length * 0.45f;
        d.setTransformation(centered(length * 0.15f, 0.06f, 0.35f, roll, 0, dist));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!d.isValid()) return;
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(4);
            d.setTransformation(centered(length, 0.06f, 0.6f, roll, 0, dist));
        }, 2L);
        particle(loc.clone().add(loc.getDirection().multiply(dist)), Particle.SWEEP_ATTACK, null, 4, length / 5);
    }

    /** Mảnh khối văng ra bốn phía. */
    public void burst(Player owner, Location center, Material material, int count) {
        List<BlockDisplay> parts = new ArrayList<>();
        Location base = center.clone();
        base.setYaw(0);
        base.setPitch(0);
        for (int i = 0; i < Math.min(32, count); i++) {
            BlockDisplay d = temp(owner, base, BlockDisplay.class, 14);
            d.setBlock(material.createBlockData());
            d.setTransformation(centered(0.25f, 0.6f, 0.25f, i, 0, 0));
            parts.add(d);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (int i = 0; i < parts.size(); i++) {
                BlockDisplay d = parts.get(i);
                if (!d.isValid()) continue;
                double a = i * 2.399963;
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(8);
                d.setTransformation(centered(0.15f, 0.4f, 0.15f, i,
                        (float) (Math.cos(a) * 3), (float) (Math.sin(a) * 3)));
            }
        }, 2L);
        particle(center, Particle.DUST, new Particle.DustOptions(Color.WHITE, 1.2f), count * 2, 1.5);
    }

    /** Cột khối mọc lên theo vòng tròn (radius 0 = một cột tại tâm). */
    public void pillars(Player owner, Location center, Material material, double radius, int count, int ticks) {
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count;
            Location l = center.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            l.setYaw(0);
            l.setPitch(0);
            BlockDisplay d = temp(owner, l, BlockDisplay.class, ticks);
            d.setBlock(material.createBlockData());
            d.setTransformation(new Transformation(new Vector3f(-0.2f, 0, -0.2f), new Quaternionf(),
                    new Vector3f(0.4f, 0.1f, 0.4f), new Quaternionf()));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!d.isValid()) return;
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(6);
                d.setTransformation(new Transformation(new Vector3f(-0.2f, 0, -0.2f), new Quaternionf(),
                        new Vector3f(0.4f, 2.2f, 0.4f), new Quaternionf()));
            }, 2L);
            for (Player v : bedrockViewers(l))
                for (double y = 0; y < 2; y += 0.5)
                    v.spawnParticle(Particle.END_ROD, l.clone().add(0, y, 0), 1, 0, 0, 0, 0);
        }
    }

    /** Tên đòn kết nổi trên đầu. Bedrock không chắc hiện TextDisplay nên gửi thêm title. */
    public void banner(Player owner, String text) {
        TextDisplay d = temp(owner, owner.getLocation().add(0, 2.8, 0), TextDisplay.class, 30);
        d.setText(text);
        d.setBillboard(Display.Billboard.CENTER);
        for (Player v : bedrockViewers(owner.getLocation())) v.sendTitle("", text, 0, 20, 5);
    }

    /** Khối hộp xoay quanh tâm của nó, đặt tại (x, y, z) so với entity. */
    private static Transformation centered(float sx, float sy, float sz, float roll, float x, float z) {
        Quaternionf rot = new Quaternionf().rotationZ(roll);
        Vector3f half = rot.transform(new Vector3f(sx / 2, sy / 2, sz / 2));
        return new Transformation(new Vector3f(x, 0, z).sub(half), rot, new Vector3f(sx, sy, sz), new Quaternionf());
    }

    /** Entity tạm: chỉ Java thấy, tự xoá sau ticks, và nằm trong temps để cleanup. */
    private <T extends Display> T temp(Player owner, Location loc, Class<T> type, int ticks) {
        T d = loc.getWorld().spawn(loc, type, e -> {
            e.setPersistent(false);
            e.setVisibleByDefault(false);
            e.setBrightness(new Display.Brightness(15, 15));
        });
        for (Player v : d.getWorld().getPlayers())
            if (!platform.isBedrock(v) && v.canSee(owner)) v.showEntity(plugin, d);
        List<Entity> list = temps.computeIfAbsent(owner.getUniqueId(), k -> new ArrayList<>());
        list.add(d);
        Bukkit.getScheduler().runTaskLater(plugin, () -> { d.remove(); list.remove(d); }, ticks);
        return d;
    }

    private ItemDisplay display(Location loc) {
        return loc.getWorld().spawn(loc, ItemDisplay.class, e -> {
            e.setPersistent(false); // server sập cũng không để lại entity ma
            e.setVisibleByDefault(false);
            e.setTeleportDuration(2);
            e.setBrightness(new Display.Brightness(15, 15));
        });
    }

    private static Transformation transform(float x, float y, float roll, float scale) {
        return new Transformation(new Vector3f(x, y, 0), new Quaternionf().rotationZ(roll),
                new Vector3f(scale, scale, scale), new Quaternionf());
    }

    /** Góc xoay để mũi kiếm (sprite nằm chéo 45°) chỉ theo hướng angle. */
    private float pointing(double angle) {
        return (float) (angle + Math.toRadians(c.getDouble("vfx.sword-angle-offset", -45)));
    }

    private ItemStack item(String path, Material fallback) {
        Material m = Material.matchMaterial(c.getString(path + ".material", ""));
        ItemStack i = new ItemStack(m == null ? fallback : m);
        int model = c.getInt(path + ".custom-model-data", 0); // model từ resource pack riêng
        ItemMeta meta = i.getItemMeta();
        if (model > 0 && meta != null) {
            meta.setCustomModelData(model);
            i.setItemMeta(meta);
        }
        return i;
    }

    private void showToJava(Player owner, ItemDisplay d) {
        for (Player v : d.getWorld().getPlayers())
            if (!platform.isBedrock(v) && v.canSee(owner)) v.showEntity(plugin, d);
    }

    private List<Player> bedrockViewers(Location l) {
        return l.getWorld().getPlayers().stream()
                .filter(v -> platform.isBedrock(v) && v.getLocation().distanceSquared(l) <= 32 * 32).toList();
    }

    private void removeWheel(UUID id) {
        List<ItemDisplay> w = wheels.remove(id);
        if (w != null) w.forEach(ItemDisplay::remove);
    }

    public void remove(UUID id) {
        removeWheel(id);
        dragon.remove(id);
        List<Entity> t = temps.remove(id);
        if (t != null) t.forEach(Entity::remove);
    }
}
