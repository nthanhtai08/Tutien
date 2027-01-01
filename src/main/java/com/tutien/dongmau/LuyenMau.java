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
        return b != null && (b.getType() == Material.PACKED_ICE || b.getType() == Material.NETHER_WART_BLOCK)
                && b.getChunk().getPersistentDataContainer().has(khoaKhoi(b), PersistentDataType.STRING);
    }

    boolean dangLuyen(Player p) {
        return dangNgoi.containsKey(p.getUniqueId());
    }

    ItemStack congCu(boolean mau) {
        ItemStack it = new ItemStack(mau ? Material.NETHER_WART_BLOCK : Material.PACKED_ICE);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(mau ? "§c⚡ Khối Huyết Luyện" : "§b❄ Khối Băng Luyện Máu");
        m.setLore(List.of("§7Đặt xuống, chuột phải để ngồi.",
                "§7Cầm chiêu cần luyện, mỗi 0,5 giây được cộng thêm.",
                "§7Shift để đứng dậy, đập khối để cất."));
        m.setCustomModelData(mau ? 920040 : 920020);
        m.getPersistentDataContainer().set(khoaDo, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    /** Lấy khối từ menu, mỗi người giữ tối đa một khối trong túi. */
    void nhan(Player p, boolean mau) {
        for (ItemStack i : p.getInventory().getContents())
            if (laCongCu(i)) {
                p.sendMessage("§eBạn đã có công cụ luyện máu trong túi.");
                return;
            }
        if (!p.getInventory().addItem(congCu(mau)).isEmpty()) p.sendMessage("§cTúi đồ đầy.");
        else p.sendMessage("§aĐã nhận khối luyện máu.");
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
        boolean mau = b.getType() == Material.NETHER_WART_BLOCK;
        b.getChunk().getPersistentDataContainer().remove(khoaKhoi(b));
        b.setType(Material.AIR); // không để lại nước
        // Người đã bỏ dòng máu tương ứng thì khối biến mất, không trả lại đồ.
        if (!(mau ? dm.laAdrenaline(p) : dm.daMoKhoa(p, 0) || dm.laKhongGian(p))) return;
        for (ItemStack du : p.getInventory().addItem(congCu(mau)).values()) p.getWorld().dropItem(p.getLocation(), du);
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
            p.sendActionBar(dm.luyenTick(p, MOI_LAN));
            vfxLuyen(g.khoi());
        }
    }

    private int pha;

    private void vfxLuyen(Block b) {
        Hinh.tran(pl, b.getLocation().add(0.5, 1.02, 0.5),
                b.getType() == Material.NETHER_WART_BLOCK ? Hinh.TRAN_DO : Hinh.TRAN_BANG, 3.6f, 11);
        pha++;
        boolean mau = b.getType() == Material.NETHER_WART_BLOCK;
        Particle.DustOptions a = mau ? Vfx.mau(255, 25, 40, 1f) : Vfx.mau(60, 150, 255, 1f);
        Particle.DustOptions c = mau ? Vfx.mau(20, 0, 0, 1f) : Vfx.mau(190, 240, 255, 0.9f);
        Location chan = b.getLocation().add(0.5, 1.05, 0.5);
        Vfx.tranDo(chan, 2.2, pha * 0.35, mau ? 5 : 6, a, c);
        Vfx.cong(chan.clone().add(0, 2.8, 0), Vfx.LEN, 1.1, pha * 0.6, a, c);
        Vfx.xoanOc(chan, 1.2, 2.6, pha * 0.5, 3, a);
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
