package com.tutien.dongmau;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.*;

/** Khối băng luyện máu: ngồi lên, cầm chiêu, mỗi 0,5 giây +0,2 sát thương cho chiêu đó. */
final class LuyenMau implements Listener {
    private static final double MOI_LAN = 0.2;
    private static Plugin pl;

    private record Ghe(ArmorStand stand, Block khoi) {}

    private final DongMau dm;
    private final NamespacedKey khoaDo;
    private final Map<UUID, Ghe> dangNgoi = new HashMap<>();

    LuyenMau(Plugin plugin, DongMau dm) {
        pl = plugin;
        this.dm = dm;
        this.khoaDo = new NamespacedKey(plugin, "cong_cu_luyen_mau");
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 10L, 10L);
    }

    // Vị trí khối được lưu trong dữ liệu chunk nên restart server vẫn còn.
    private static NamespacedKey khoaKhoi(Block b) {
        return new NamespacedKey(pl, "luyen_" + (b.getX() & 15) + "_" + b.getY() + "_" + (b.getZ() & 15));
    }

    static boolean laKhoi(Block b) {
        return b != null && b.getType() == Material.PACKED_ICE
                && b.getChunk().getPersistentDataContainer().has(khoaKhoi(b), PersistentDataType.STRING);
    }

    boolean dangLuyen(Player p) {
        return dangNgoi.containsKey(p.getUniqueId());
    }

    ItemStack congCu() {
        ItemStack it = new ItemStack(Material.PACKED_ICE);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName("§b❄ Khối Băng Luyện Máu");
        m.setLore(List.of("§7Đặt xuống, chuột phải để ngồi.",
                "§7Cầm chiêu cần luyện: +0,2 sát thương mỗi 0,5 giây.",
                "§7Shift để đứng dậy, đập khối để cất."));
        m.setCustomModelData(920020);
        m.getPersistentDataContainer().set(khoaDo, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    boolean laCongCu(ItemStack it) {
        return it != null && it.hasItemMeta()
                && it.getItemMeta().getPersistentDataContainer().has(khoaDo, PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDat(BlockPlaceEvent e) {
        if (!laCongCu(e.getItemInHand())) return;
        Block b = e.getBlockPlaced();
        b.getChunk().getPersistentDataContainer().set(khoaKhoi(b), PersistentDataType.STRING,
                e.getPlayer().getUniqueId().toString());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDap(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (!laKhoi(b)) return;
        Player p = e.getPlayer();
        String chu = b.getChunk().getPersistentDataContainer().get(khoaKhoi(b), PersistentDataType.STRING);
        if (!p.getUniqueId().toString().equals(chu) && !p.hasPermission("tutien.admin")) {
            e.setCancelled(true);
            p.sendMessage("§cĐây không phải khối băng của bạn.");
            return;
        }
        e.setDropItems(false);
        b.getChunk().getPersistentDataContainer().remove(khoaKhoi(b));
        b.setType(Material.AIR); // không để lại nước
        // Người đã hủy dòng máu Băng thì khối biến mất, không trả lại đồ.
        if (!dm.daMoKhoa(p, 0)) return;
        for (ItemStack du : p.getInventory().addItem(congCu()).values()) p.getWorld().dropItem(p.getLocation(), du);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onNgoi(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || !laKhoi(b)
                || e.useInteractedBlock() == Event.Result.DENY) return;
        Player p = e.getPlayer();
        if (p.isSneaking()) return;
        e.setCancelled(true);
        if (p.isInsideVehicle() || dangNgoi.values().stream().anyMatch(g -> g.khoi().equals(b))) return;
        ArmorStand a = b.getWorld().spawn(b.getLocation().add(0.5, 1.0, 0.5), ArmorStand.class, s -> {
            s.setInvisible(true);
            s.setMarker(true);
            s.setGravity(false);
            s.setPersistent(false);
        });
        if (!a.addPassenger(p)) {
            a.remove();
            return;
        }
        dangNgoi.put(p.getUniqueId(), new Ghe(a, b));
        p.sendMessage("§bĐang luyện máu. Cầm chiêu cần luyện trên tay chính.");
    }

    private void tick() {
        for (UUID id : new ArrayList<>(dangNgoi.keySet())) {
            Ghe g = dangNgoi.get(id);
            Player p = Bukkit.getPlayer(id);
            if (p == null || p.isDead() || !g.stand().equals(p.getVehicle()) || !laKhoi(g.khoi())) {
                dung(id);
                continue;
            }
            Integer chieu = dm.getSkillItemIndex(p.getInventory().getItemInMainHand());
            if (chieu == null || !dm.daMoKhoa(p, chieu)) {
                p.sendActionBar("§7Cầm chiêu cần luyện trên tay chính.");
            } else if (chieu == 2) {
                p.sendActionBar("§7Trái Tim Băng không có sát thương để luyện.");
            } else {
                double tong = dm.congLuyen(p, chieu, MOI_LAN);
                p.sendActionBar("§b❄ Luyện máu: +" + Math.round(tong * 10) / 10.0 + " sát thương");
                p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 8, 0.4, 0.5, 0.4, 0.01);
            }
        }
    }

    void dung(UUID id) {
        Ghe g = dangNgoi.remove(id);
        if (g == null) return;
        g.stand().remove();
        Player p = Bukkit.getPlayer(id);
        if (p != null && !p.isDead()) dm.lamMoi(p); // cập nhật số sát thương trên vật phẩm chiêu
    }

    @EventHandler
    public void onThoat(PlayerQuitEvent e) {
        dung(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onTat(PluginDisableEvent e) {
        if (e.getPlugin() == pl) new ArrayList<>(dangNgoi.keySet()).forEach(this::dung);
    }

    // Khối luyện máu không bị nổ, đẩy hay quái phá.
    @EventHandler
    public void onNo(EntityExplodeEvent e) {
        e.blockList().removeIf(LuyenMau::laKhoi);
    }

    @EventHandler
    public void onNoKhoi(BlockExplodeEvent e) {
        e.blockList().removeIf(LuyenMau::laKhoi);
    }

    @EventHandler
    public void onDay(BlockPistonExtendEvent e) {
        if (e.getBlocks().stream().anyMatch(LuyenMau::laKhoi)) e.setCancelled(true);
    }

    @EventHandler
    public void onKeo(BlockPistonRetractEvent e) {
        if (e.getBlocks().stream().anyMatch(LuyenMau::laKhoi)) e.setCancelled(true);
    }

    @EventHandler
    public void onQuaiPha(EntityChangeBlockEvent e) {
        if (laKhoi(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler
    public void onCheTao(PrepareItemCraftEvent e) {
        for (ItemStack i : e.getInventory().getMatrix())
            if (laCongCu(i)) e.getInventory().setResult(null);
    }
}
