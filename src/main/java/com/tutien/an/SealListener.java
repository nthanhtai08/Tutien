package com.tutien.an;

import com.tutien.an.ComboManager.Action;
import com.tutien.an.ComboManager.Input;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/** Input, combat, cleanup và lệnh /an. */
public final class SealListener implements Listener, CommandExecutor, TabCompleter {
    private final SealManager m;
    private final NamespacedKey tokenKey;
    private final NamespacedKey tokenUnlockedKey;
    private final Map<UUID, Long> lastClick = new HashMap<>();
    private final Map<String, Long> hitExp = new HashMap<>();

    public SealListener(SealManager m) {
        this.m = m;
        this.tokenKey = new NamespacedKey(m.plugin, "an_phu");
        this.tokenUnlockedKey = new NamespacedKey(m.plugin, "an_phu_unlocked");
    }

    private boolean isToken(ItemStack i) {
        return i != null && i.hasItemMeta() && i.getItemMeta().getPersistentDataContainer().has(tokenKey, PersistentDataType.BYTE);
    }

    /** Chỉ nghe phím khi cầm Ấn Phù hoặc vũ khí trong config; nhường vũ khí ghép cho hệ skill cũ. */
    private boolean usable(Player p, ItemStack i) {
        if (i == null || i.getType().isAir()) return false;
        if (isToken(i)) return true;
        if (m.plugin.getSkillItemManager().isMergedWeapon(i)) return false;
        return m.config().getStringList("input-items").stream().anyMatch(s -> i.getType().name().endsWith(s));
    }

    private Action feed(Player p, Input in) {
        Action a = m.combos().feed(p.getUniqueId(), m.profile(p), in, p.isSneaking(), System.currentTimeMillis());
        m.act(p, a);
        return a;
    }

    // ---------- input ----------

    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (e.getHand() != EquipmentSlot.HAND || !usable(p, e.getItem())) return; // Geyser bắn cả OFF_HAND
        if (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_AIR
                && e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        if (e.getClickedBlock() != null && e.getClickedBlock().getType().isInteractable()) return;
        if (isToken(e.getItem()) && !p.isSneaking()) { e.setCancelled(true); m.openMenu(p); return; }
        if (feed(p, Input.USE) != Action.NONE) e.setCancelled(true);
    }

    @EventHandler
    public void onSwing(PlayerAnimationEvent e) {
        Player p = e.getPlayer();
        if (!m.isActive(p) || !usable(p, p.getInventory().getItemInMainHand())) return;
        if (e.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        if (p.getTargetBlockExact(4) != null && p.getTargetEntity(4) == null) return; // đang đào
        feed(p, Input.ATTACK);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        if (isToken(e.getItemDrop().getItemStack())) { e.setCancelled(true); return; }
        if (!m.isActive(p) || m.profile(p).touch() || p.isSneaking()) return; // Shift+Q vẫn vứt đồ
        ItemStack dropped = e.getItemDrop().getItemStack();
        if (!usable(p, dropped) || !p.getInventory().getItemInMainHand().getType().isAir()) return;
        if (System.currentTimeMillis() - lastClick.getOrDefault(p.getUniqueId(), 0L) < 200) return; // ném từ túi đồ
        e.setCancelled(true);
        feed(p, Input.DROP);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!m.isActive(p) || p.isSneaking() || !usable(p, p.getInventory().getItemInMainHand())) return; // Shift+F là HUD Tiên Giới
        e.setCancelled(true);
        feed(p, Input.SWAP);
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking() && m.isActive(e.getPlayer()) && usable(e.getPlayer(), e.getPlayer().getInventory().getItemInMainHand()))
            feed(e.getPlayer(), Input.SNEAK);
    }

    // ---------- combat ----------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p && m.isActive(p) && !SealManager.isDealing()
                && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            double bonus = m.calc().multiplier(m.data(p), m.bridge().tier(p)) - 1;
            e.setDamage(e.getDamage() * (1 + bonus * m.config().getDouble("scale.melee-share", 0.25)));
        }
        if (e.getEntity() instanceof Player v && m.isActive(v))
            e.setDamage(m.seal(v).onHurt(v, e.getDamage() * (1 - m.calc().resistance(m.bridge().tier(v)))));
    }

    /** Chạy sau mọi plugin nhân sát thương: ép trần PvP cho đòn của Ấn. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCap(EntityDamageByEntityEvent e) {
        if (SealManager.isDealing() && m.pendingCap() > 0 && e.getDamage() > m.pendingCap()) e.setDamage(m.pendingCap());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLanded(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !m.isActive(p) || !(e.getEntity() instanceof LivingEntity t)
                || t instanceof ArmorStand) return;
        if (SealManager.isDealing()) m.landed();
        m.seal(p).onHit(p, t);
        String k = p.getUniqueId() + ":" + t.getUniqueId();
        long now = System.currentTimeMillis();
        if (now - hitExp.getOrDefault(k, 0L) < 1000) return;
        if (hitExp.size() > 2000) hitExp.clear();
        hitExp.put(k, now);
        m.addExp(p, m.config().getInt("exp.hit", 2));
    }

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        Player p = e.getEntity().getKiller();
        if (p == null || !m.isActive(p)) return;
        m.addExp(p, m.config().getInt(e.getEntity() instanceof Player ? "exp.kill-player" : "exp.kill-mob", 10));
        if (e.getEntity() instanceof Player v && m.bridge().tier(v).index() > m.bridge().tier(p).index()) {
            m.data(p).mastery = Math.min(100, m.data(p).mastery + m.config().getDouble("mastery.kill-higher", 2));
            m.bridge().save(p, m.data(p));
        }
    }

    // ---------- cleanup ----------

    @EventHandler(priority = EventPriority.LOWEST) // trước khi dữ liệu người chơi được lưu & gỡ
    public void onQuit(PlayerQuitEvent e) { m.cleanup(e.getPlayer(), true); lastClick.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void onDeath(PlayerDeathEvent e) { m.cleanup(e.getEntity(), false); }
    @EventHandler public void onWorld(PlayerChangedWorldEvent e) { m.cleanup(e.getPlayer(), false); }

    // ---------- menu & lệnh ----------

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTokenDeath(PlayerDeathEvent e) {
        boolean found = false;
        Iterator<ItemStack> drops = e.getDrops().iterator();
        while (drops.hasNext()) {
            if (!isToken(drops.next())) continue;
            drops.remove();
            found = true;
        }
        if (found) e.getEntity().getPersistentDataContainer().set(tokenUnlockedKey, PersistentDataType.BYTE, (byte) 1);
    }

    @EventHandler
    public void onTokenRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(m.plugin, () -> {
            if (!p.isOnline() || !p.getPersistentDataContainer().has(tokenUnlockedKey, PersistentDataType.BYTE)
                    || hasToken(p)) return;
            if (giveToken(p)) p.sendMessage("§eẤn Phù đã được khôi phục vào hotbar.");
            else p.sendMessage("§eTúi đồ đầy; dùng /an item sau khi dọn chỗ để lấy lại Ấn Phù.");
        });
    }

    private ItemStack token() {
        ItemStack token = named(Material.PAPER, "§cẤn Phù");
        ItemMeta meta = token.getItemMeta();
        meta.setCustomModelData(920010);
        meta.getPersistentDataContainer().set(tokenKey, PersistentDataType.BYTE, (byte) 1);
        token.setItemMeta(meta);
        return token;
    }

    private boolean hasToken(Player p) {
        return Arrays.stream(p.getInventory().getStorageContents()).anyMatch(this::isToken);
    }

    private boolean giveToken(Player p) {
        ItemStack customToken = token();
        ItemStack[] contents = p.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            if (!isToken(contents[slot])) continue;
            ItemMeta meta = contents[slot].getItemMeta();
            if (contents[slot].getType() != Material.PAPER || !meta.hasCustomModelData()
                    || meta.getCustomModelData() != 920010) p.getInventory().setItem(slot, customToken);
            return true;
        }
        if (p.getInventory().getItem(8) == null || p.getInventory().getItem(8).getType().isAir()) {
            p.getInventory().setItem(8, customToken);
            return true;
        }
        for (int slot = 0; slot < 9; slot++) {
            ItemStack current = p.getInventory().getItem(slot);
            if (current == null || current.getType().isAir()) {
                p.getInventory().setItem(slot, customToken);
                return true;
            }
        }
        return p.getInventory().addItem(customToken).isEmpty();
    }

    private boolean restoreToken(Player p) {
        if (!p.getPersistentDataContainer().has(tokenUnlockedKey, PersistentDataType.BYTE)) return false;
        return giveToken(p);
    }

    private static ItemStack named(Material type, String name) {
        ItemStack i = new ItemStack(type);
        ItemMeta meta = i.getItemMeta();
        meta.setDisplayName(name);
        i.setItemMeta(meta);
        return i;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        lastClick.put(p.getUniqueId(), System.currentTimeMillis());
        if (!(e.getInventory().getHolder() instanceof SealMenuGui.Holder)) return;
        e.setCancelled(true);
        m.menu().click(p, e);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof SealMenuGui.Holder) e.setCancelled(true);
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (!(s instanceof Player p)) return true;
        SealData d = m.data(p);
        switch (a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT)) {
            case "bat" -> m.activate(p);
            case "tat" -> m.deactivate(p);
            case "menu" -> {
                if (p.getPersistentDataContainer().has(tokenUnlockedKey, PersistentDataType.BYTE) && !restoreToken(p))
                    p.sendMessage("§eTúi đồ đầy; dùng /an item sau khi dọn chỗ để lấy lại Ấn Phù.");
                m.openMenu(p);
            }
            case "chon" -> {
                String id = a.length > 1 ? a[1].toUpperCase(Locale.ROOT) : "";
                Arrays.stream(SealType.values()).filter(t -> t.name().equals(id)).findFirst()
                        .ifPresentOrElse(t -> m.equip(p, t), () -> p.sendMessage("§c/an chon <phan_no|bang_ha|khong_gian>"));
            }
            case "go" -> m.unequip(p);
            case "dotpha" -> m.breakthrough().start(p);
            case "item" -> {
                p.getPersistentDataContainer().set(tokenUnlockedKey, PersistentDataType.BYTE, (byte) 1);
                if (giveToken(p)) p.sendMessage("§aẤn Phù custom đã được đặt vào hotbar hoặc túi đồ.");
                else p.sendMessage("§cTúi đồ đầy. Dọn chỗ rồi dùng lại /an item để nhận Ấn Phù.");
            }
            case "mode" -> {
                String mode = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
                if (!List.of("auto", "pc", "mobile").contains(mode)) { p.sendMessage("§c/an mode <auto|pc|mobile>"); return true; }
                m.setMode(p, mode);
            }
            case "linhngo" -> {
                Material mat = Material.matchMaterial(m.config().getString("mastery.item", "AMETHYST_SHARD"));
                if (mat == null || d.mastery >= 100 || !p.getInventory().containsAtLeast(new ItemStack(mat), 1)) {
                    p.sendMessage("§cCần 1 " + mat + " (và Đạo Vận chưa đầy).");
                    return true;
                }
                p.getInventory().removeItem(new ItemStack(mat));
                d.mastery = Math.min(100, d.mastery + m.config().getDouble("mastery.per-item", 1));
                m.bridge().save(p, d);
                p.sendMessage("§aĐạo Vận: " + d.mastery + "%");
            }
            case "test" -> { // /an test <cấp>: mở trần và đặt cấp để thử
                if (!p.hasPermission("tutien.admin") || a.length < 2) return true;
                try { d.level = Math.max(1, Math.min(100, Integer.parseInt(a[1]))); }
                catch (NumberFormatException ex) { return true; }
                d.unlockedCap = Math.min(100, (d.level + 9) / 10 * 10);
                d.exp = 0;
                d.deviationUntil = 0;
                m.bridge().save(p, d);
                p.sendMessage("§aẤn cấp " + d.level);
            }
            default -> p.sendMessage("§6" + d.type.display + " §fLv." + d.level + "/" + d.unlockedCap + " §7Vận "
                    + (int) d.mastery + "%\n§7/an bat|tat|menu|chon|go|item|dotpha|linhngo|mode\n§7" + m.profile(p).hints());
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] a) {
        if (a.length == 1) return List.of("bat", "tat", "menu", "chon", "go", "item", "dotpha", "linhngo", "mode");
        if (a.length == 2 && a[0].equalsIgnoreCase("chon")) return List.of("phan_no", "bang_ha", "khong_gian");
        return a.length == 2 && a[0].equalsIgnoreCase("mode") ? List.of("auto", "pc", "mobile") : List.of();
    }
}
