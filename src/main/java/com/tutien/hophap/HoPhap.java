package com.tutien.hophap;

import com.tutien.TuTienPlugin;
import com.tutien.data.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.*;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/** Mời người chơi khác làm Hộ Pháp: trả phí, họ được dịch chuyển tới và đỡ một phần lôi kiếp. */
public class HoPhap implements Listener, CommandExecutor, TabCompleter {
    private record Request(UUID owner, long expires) {}
    private record Session(UUID guardian, long expires) {}

    private static final class Menu implements InventoryHolder {
        final Map<Integer, UUID> targets = new HashMap<>();
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private final TuTienPlugin plugin;
    private final Map<UUID, Request> requests = new HashMap<>();  // người được mời -> lời mời
    private final Map<UUID, Session> sessions = new HashMap<>();  // người được hộ -> phiên

    public HoPhap(TuTienPlugin plugin) { this.plugin = plugin; }

    private long price() { return plugin.getConfig().getLong("ho-phap.gia", 50_000_000L); }
    private double share() {
        return Math.max(0, Math.min(1, plugin.getConfig().getDouble("ho-phap.do-sat-thuong", 0.15)));
    }

    private boolean isGuarding(UUID guardian) {
        long now = System.currentTimeMillis();
        sessions.values().removeIf(s -> s.expires() < now);
        return sessions.values().stream().anyMatch(s -> s.guardian().equals(guardian));
    }

    private boolean hasSession(UUID owner) {
        Session s = sessions.get(owner);
        return s != null && s.expires() > System.currentTimeMillis();
    }

    /** Trả về sát thương người độ kiếp còn phải chịu. */
    public double absorb(Player owner, double damage) {
        if (!hasSession(owner.getUniqueId())) return damage;
        Player g = Bukkit.getPlayer(sessions.get(owner.getUniqueId()).guardian());
        if (g == null || g.isDead() || g.getGameMode() == GameMode.CREATIVE || g.getGameMode() == GameMode.SPECTATOR
                || !g.getWorld().equals(owner.getWorld())
                || g.getLocation().distanceSquared(owner.getLocation()) > 100) return damage;
        double part = damage * share();
        g.getWorld().strikeLightningEffect(g.getLocation());
        g.setHealth(Math.max(1.0, g.getHealth() - part));
        return damage - part;
    }

    private void invite(Player owner, Player target) {
        if (owner.equals(target)) { owner.sendMessage("§cKhông thể tự hộ pháp."); return; }
        if (hasSession(owner.getUniqueId())) { owner.sendMessage("§cBạn đang có Hộ Pháp."); return; }
        if (plugin.getTienManager().getBalance(owner) < price()) {
            owner.sendMessage("§cCần " + plugin.getTienManager().fmt(price()) + " để mời Hộ Pháp.");
            return;
        }
        requests.put(target.getUniqueId(), new Request(owner.getUniqueId(), System.currentTimeMillis() + 60_000L));
        owner.sendMessage("§aĐã mời " + target.getName() + ". Phí chỉ trừ khi họ đồng ý.");
        target.sendMessage("§e" + owner.getName() + " mời bạn làm Hộ Pháp. Bạn sẽ được dịch chuyển tới và đỡ "
                + Math.round(share() * 100) + "% sát thương lôi kiếp. Gõ §a/hophap dongy §ehoặc §c/hophap tuchoi");
    }

    private void accept(Player guardian) {
        Request r = requests.remove(guardian.getUniqueId());
        if (r == null || r.expires() < System.currentTimeMillis()) {
            guardian.sendMessage("§cKhông có lời mời nào còn hạn."); return;
        }
        Player owner = Bukkit.getPlayer(r.owner());
        if (owner == null || owner.isDead()) { guardian.sendMessage("§cNgười mời không sẵn sàng."); return; }
        if (isGuarding(guardian.getUniqueId()) || hasSession(owner.getUniqueId())) {
            guardian.sendMessage("§cMột trong hai người đang trong phiên hộ pháp khác."); return;
        }
        PlayerData data = plugin.getDataManager().get(owner);
        if (data == null) return;
        if (!plugin.getTienManager().isAvailable() || !plugin.getTienManager().spend(owner, price())) {
            guardian.sendMessage("§cNgười mời không đủ tiền."); return;
        }
        if (!guardian.teleport(owner.getLocation())) {
            plugin.getTienManager().give(owner, price());
            guardian.sendMessage("§cKhông dịch chuyển được, đã hoàn tiền."); return;
        }
        long duration = Math.max(1, plugin.getConfig().getLong("ho-phap.so-phut", 10)) * 60_000L;
        sessions.put(owner.getUniqueId(), new Session(guardian.getUniqueId(), System.currentTimeMillis() + duration));
        data.addBuff("hophap_boost", duration);
        owner.sendMessage("§a" + guardian.getName() + " đã đến hộ pháp. Tốc độ tu luyện được tăng trong "
                + duration / 60_000L + " phút.");
        guardian.sendMessage("§aHãy đứng trong 10 block quanh " + owner.getName() + ".");
    }

    private void openMenu(Player p) {
        Menu menu = new Menu();
        menu.inv = Bukkit.createInventory(menu, 54, "§8Mời Hộ Pháp §7(" + plugin.getTienManager().fmt(price()) + ")");
        int slot = 0;
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals(p) || !p.canSee(other) || slot >= 54) continue;
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(other);
            meta.setDisplayName("§e" + other.getName());
            head.setItemMeta(meta);
            menu.targets.put(slot, other.getUniqueId());
            menu.inv.setItem(slot++, head);
        }
        if (slot == 0) p.sendMessage("§cChưa có người chơi nào khác đang online.");
        else p.openInventory(menu.inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        e.setCancelled(true);
        UUID id = menu.targets.get(e.getRawSlot());
        if (id == null || !(e.getWhoClicked() instanceof Player p)) return;
        Player target = Bukkit.getPlayer(id);
        Bukkit.getScheduler().runTask(plugin, () -> {
            p.closeInventory();
            if (target != null) invite(p, target);
        });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    private NamespacedKey npcKey() { return new NamespacedKey(plugin, "hophap_npc"); }

    private boolean isNpc(Entity e) {
        return e.getPersistentDataContainer().has(npcKey(), PersistentDataType.BYTE);
    }

    @EventHandler
    public void onNpcClick(PlayerInteractEntityEvent e) {
        if (!isNpc(e.getRightClicked())) return;
        e.setCancelled(true);
        if (e.getHand() == EquipmentSlot.HAND)
            Bukkit.getScheduler().runTask(plugin, () -> openMenu(e.getPlayer()));
    }

    @EventHandler
    public void onNpcDamage(EntityDamageEvent e) {
        if (isNpc(e.getEntity())) e.setCancelled(true);
    }

    private void npc(Player p, String action) {
        if (!p.hasPermission("tutien.hophap.admin")) { p.sendMessage("§cBạn không có quyền."); return; }
        if (action.equalsIgnoreCase("tao")) {
            p.getWorld().spawn(p.getLocation(), Villager.class, v -> {
                v.setCustomName("§6§lHộ Pháp");
                v.setCustomNameVisible(true);
                v.setAI(false);
                v.setInvulnerable(true);
                v.setSilent(true);
                v.setCollidable(false);
                v.setPersistent(true);
                v.setRemoveWhenFarAway(false);
                v.getPersistentDataContainer().set(npcKey(), PersistentDataType.BYTE, (byte) 1);
            });
            p.sendMessage("§aĐã tạo NPC Hộ Pháp.");
        } else if (action.equalsIgnoreCase("xoa")) {
            Entity near = p.getNearbyEntities(5, 5, 5).stream().filter(this::isNpc).findFirst().orElse(null);
            if (near == null) p.sendMessage("§cKhông có NPC Hộ Pháp gần đây.");
            else { near.remove(); p.sendMessage("§aĐã xóa NPC."); }
        } else p.sendMessage("§e/hophap npc <tao|xoa>");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) { sender.sendMessage("Chỉ dùng trong game."); return true; }
        if (args.length == 0) { openMenu(p); return true; }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "dongy" -> accept(p);
            case "tuchoi" -> { requests.remove(p.getUniqueId()); p.sendMessage("§7Đã từ chối."); }
            case "npc" -> npc(p, args.length > 1 ? args[1] : "");
            default -> {
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) p.sendMessage("§cNgười chơi không online.");
                else invite(p, target);
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String a, String[] args) {
        if (args.length == 2 && args[0].equalsIgnoreCase("npc")) return List.of("tao", "xoa");
        if (args.length != 1) return List.of();
        List<String> out = new ArrayList<>(List.of("dongy", "tuchoi", "npc"));
        Bukkit.getOnlinePlayers().forEach(x -> out.add(x.getName()));
        String typed = args[0].toLowerCase(Locale.ROOT);
        return out.stream().filter(x -> x.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
