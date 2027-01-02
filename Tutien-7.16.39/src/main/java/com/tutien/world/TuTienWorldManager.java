package com.tutien.world;

import com.tutien.TuTienPlugin;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.EulerAngle;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Thế giới Tu Tiên + NPC ngồi thiền dịch chuyển (không cần Citizens).
 * NPC là ArmorStand, được đánh dấu bằng PersistentData nên còn nguyên sau khi restart.
 */
public class TuTienWorldManager implements Listener {

    private static final String GO = "go";
    private static final String BACK = "back";
    /** Hạ ArmorStand xuống để hông chạm đất (dáng ngồi). */
    private static final double SIT_OFFSET = 0.65;

    private final TuTienPlugin plugin;
    private final NamespacedKey npcKey;
    private final NamespacedKey returnKey;
    private final NamespacedKey readyKey;

    public TuTienWorldManager(TuTienPlugin plugin) {
        this.plugin = plugin;
        this.npcKey = new NamespacedKey(plugin, "portal_npc");
        this.returnKey = new NamespacedKey(plugin, "return_location");
        this.readyKey = new NamespacedKey(plugin, "world_ready");
    }

    public void start() {
        if (!isEnabled()) return;
        getOrCreateWorld();
        Bukkit.getScheduler().runTaskTimer(plugin, this::spawnAuraParticles, 20L, 10L);
    }

    private boolean isEnabled() {
        return plugin.getConfig().getBoolean("cultivation-world.enabled", true);
    }

    private String worldName() {
        return plugin.getConfig().getString("cultivation-world.name", "tutien_gioi");
    }

    /** Tải (hoặc tạo) thế giới; lần đầu sẽ dựng đài và đặt NPC trở về. */
    public World getOrCreateWorld() {
        World world = Bukkit.getWorld(worldName());
        if (world == null) {
            world = new WorldCreator(worldName()).environment(World.Environment.NORMAL).createWorld();
        }
        if (world == null) {
            plugin.getLogger().severe("[TuTien] Không tạo được thế giới " + worldName());
            return null;
        }
        if (!world.getPersistentDataContainer().has(readyKey, PersistentDataType.BYTE)) {
            prepareSpawn(world);
            world.getPersistentDataContainer().set(readyKey, PersistentDataType.BYTE, (byte) 1);
        }
        return world;
    }

    private void prepareSpawn(World world) {
        int cx = world.getSpawnLocation().getBlockX();
        int cz = world.getSpawnLocation().getBlockZ();
        // +1 để đài nằm trên mặt đất / mặt nước
        int y = world.getHighestBlockYAt(cx, cz) + 1;
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                Block floor = world.getBlockAt(cx + x, y, cz + z);
                boolean edge = Math.abs(x) == 5 || Math.abs(z) == 5;
                floor.setType(edge ? Material.CHISELED_QUARTZ_BLOCK : Material.SMOOTH_QUARTZ);
                for (int h = 1; h <= 4; h++) world.getBlockAt(cx + x, y + h, cz + z).setType(Material.AIR);
            }
        }
        for (int x : new int[]{-4, 4}) {
            for (int z : new int[]{-4, 4}) world.getBlockAt(cx + x, y, cz + z).setType(Material.SEA_LANTERN);
        }
        world.setSpawnLocation(cx, y + 1, cz);
        // NPC trở về đặt cách điểm đến 3 block, quay mặt về phía người chơi
        spawnNpc(new Location(world, cx + 0.5, y + 1, cz + 3.5, 180f, 0f), true);
    }

    public void spawnNpc(Location base, boolean backNpc) {
        Location loc = base.clone().subtract(0, SIT_OFFSET, 0);
        loc.setPitch(0f);
        base.getWorld().spawn(loc, ArmorStand.class, stand -> {
            stand.setArms(true);
            stand.setBasePlate(false);
            stand.setGravity(false);
            stand.setPersistent(true);
            stand.setCustomName(backNpc ? "§a§l☯ Trở Về Phàm Giới §7(bấm vào)"
                    : "§b§l☯ Tiên Nhân Dẫn Lộ §7(bấm vào)");
            stand.setCustomNameVisible(true);

            // Dáng thiền: hai chân gập ra trước, hai tay đặt trên gối
            stand.setLeftLegPose(angle(-90, 40, 0));
            stand.setRightLegPose(angle(-90, -40, 0));
            stand.setLeftArmPose(angle(-45, 15, -10));
            stand.setRightArmPose(angle(-45, -15, 10));
            stand.setHeadPose(angle(8, 0, 0));

            EntityEquipment eq = stand.getEquipment();
            eq.setHelmet(new ItemStack(Material.PLAYER_HEAD));
            eq.setChestplate(robe(Material.LEATHER_CHESTPLATE));
            eq.setLeggings(robe(Material.LEATHER_LEGGINGS));
            eq.setBoots(robe(Material.LEATHER_BOOTS));

            stand.getPersistentDataContainer().set(npcKey, PersistentDataType.STRING, backNpc ? BACK : GO);
        });
    }

    /** Xoá NPC dịch chuyển trong bán kính cho trước, trả về số lượng đã xoá. */
    public int removeNearby(Location center, double radius) {
        int count = 0;
        for (Entity e : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (npcType(e) != null) {
                e.remove();
                count++;
            }
        }
        return count;
    }

    private static EulerAngle angle(double x, double y, double z) {
        return new EulerAngle(Math.toRadians(x), Math.toRadians(y), Math.toRadians(z));
    }

    private static ItemStack robe(Material material) {
        ItemStack item = new ItemStack(material);
        if (item.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(Color.fromRGB(235, 240, 255));
            item.setItemMeta(meta);
        }
        return item;
    }

    private String npcType(Entity entity) {
        if (!(entity instanceof ArmorStand)) return null;
        return entity.getPersistentDataContainer().get(npcKey, PersistentDataType.STRING);
    }

    // ── Sự kiện ──

    @EventHandler
    public void onRightClick(PlayerInteractAtEntityEvent event) {
        String type = npcType(event.getRightClicked());
        if (type == null) return;
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) use(event.getPlayer(), type);
    }

    @EventHandler
    public void onManipulate(PlayerArmorStandManipulateEvent event) {
        if (npcType(event.getRightClicked()) != null) event.setCancelled(true);
    }

    /** Chặn mọi sát thương lên NPC; bấm chuột trái cũng dịch chuyển. */
    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        String type = npcType(event.getEntity());
        if (type == null) return;
        event.setCancelled(true);
        if (event instanceof EntityDamageByEntityEvent hit && hit.getDamager() instanceof Player player) {
            use(player, type);
        }
    }

    // ── Dịch chuyển ──

    private void use(Player player, String type) {
        if (!isEnabled()) {
            player.sendMessage(plugin.prefix() + "§cThế giới Tu Tiên đang đóng.");
            return;
        }
        if (BACK.equals(type)) sendBack(player);
        else sendToCultivationWorld(player);
    }

    private void sendToCultivationWorld(Player player) {
        World world = getOrCreateWorld();
        if (world == null) {
            player.sendMessage(plugin.prefix() + "§cKhông mở được Thế giới Tu Tiên, hãy báo admin.");
            return;
        }
        Location from = player.getLocation();
        if (!from.getWorld().equals(world)) {
            player.getPersistentDataContainer().set(returnKey, PersistentDataType.STRING,
                    from.getWorld().getUID() + ";" + from.getX() + ";" + from.getY() + ";" + from.getZ()
                            + ";" + from.getYaw() + ";" + from.getPitch());
        }
        teleport(player, world.getSpawnLocation().add(0.5, 0, 0.5), "§b✦ Bạn đã bước vào Thế Giới Tu Tiên!");
    }

    private void sendBack(Player player) {
        Location target = readReturnLocation(player);
        if (target == null) target = Bukkit.getWorlds().get(0).getSpawnLocation().add(0.5, 0, 0.5);
        teleport(player, target, "§a✦ Bạn đã trở về Phàm Giới.");
    }

    private Location readReturnLocation(Player player) {
        String raw = player.getPersistentDataContainer().get(returnKey, PersistentDataType.STRING);
        if (raw == null) return null;
        try {
            String[] p = raw.split(";");
            World world = Bukkit.getWorld(UUID.fromString(p[0]));
            if (world == null) return null;
            return new Location(world, Double.parseDouble(p[1]), Double.parseDouble(p[2]),
                    Double.parseDouble(p[3]), Float.parseFloat(p[4]), Float.parseFloat(p[5]));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void teleport(Player player, Location target, String message) {
        player.leaveVehicle();
        if (player.teleport(target)) {
            player.sendMessage(plugin.prefix() + message);
            player.playSound(target, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
        }
    }

    private void spawnAuraParticles() {
        Set<UUID> drawn = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            for (Entity e : player.getNearbyEntities(16, 8, 16)) {
                if (npcType(e) == null || !drawn.add(e.getUniqueId())) continue;
                e.getWorld().spawnParticle(Particle.END_ROD, e.getLocation().add(0, 1.2, 0),
                        3, 0.5, 0.6, 0.5, 0.01);
                e.getWorld().spawnParticle(Particle.ENCHANT, e.getLocation().add(0, 2.2, 0),
                        8, 0.4, 0.2, 0.4, 0.3);
            }
        }
    }
}
