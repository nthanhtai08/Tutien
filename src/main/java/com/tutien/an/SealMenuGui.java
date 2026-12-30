package com.tutien.an;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Menu chọn Ấn bằng rương (Java, và là phương án dự phòng cho Bedrock). */
public final class SealMenuGui {
    static final class Holder implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final int[] SEAL_SLOTS = {11, 13, 15};
    private final SealManager m;

    SealMenuGui(SealManager m) { this.m = m; }

    public void open(Player p) {
        Holder h = new Holder();
        h.inv = Bukkit.createInventory(h, 36, "Ấn Quyết");
        SealData cur = m.data(p);
        for (int i = 0; i < SealType.values().length; i++) {
            SealType t = SealType.values()[i];
            h.inv.setItem(SEAL_SLOTS[i], item(t.icon, t.color + t.display, m.describe(p, t)));
        }
        h.inv.setItem(27, item(Material.BLAZE_POWDER, "§eBật/Tắt Ấn", List.of()));
        h.inv.setItem(29, item(Material.EMERALD, "§aPhá cảnh", List.of("§7Ấn đang đeo: " + cur.level + "/" + cur.unlockedCap)));
        h.inv.setItem(31, item(Material.COMPASS, "§fChế độ phím: " + cur.inputMode, List.of("§7auto → pc → mobile")));
        h.inv.setItem(33, item(Material.BARRIER, "§cGỡ Ấn", List.of()));
        if (cur.equipped) {
            SealType t = cur.type;
            String[] names = {t.skill1, t.combo2, t.skill3, t.finisher};
            Material[] icons = {Material.IRON_SWORD, Material.FEATHER, Material.GOAT_HORN, Material.NETHER_STAR};
            for (int i = 0; i < 4; i++) h.inv.setItem(1 + i * 2, item(icons[i], "§f" + names[i], List.of()));
        }
        p.openInventory(h.inv);
    }

    void click(Player p, InventoryClickEvent e) {
        int slot = e.getRawSlot();
        // Đóng menu ở tick sau, không sửa kho đồ ngay trong sự kiện click.
        Bukkit.getScheduler().runTask(m.plugin, () -> {
            if (!p.isOnline() || p.isDead()) return;
            for (int i = 0; i < SEAL_SLOTS.length; i++) if (slot == SEAL_SLOTS[i]) {
                m.equip(p, SealType.values()[i]);
                open(p);
                return;
            }
            switch (slot) {
                case 27 -> { p.closeInventory(); if (m.isActive(p)) m.deactivate(p); else m.activate(p); }
                case 29 -> { p.closeInventory(); m.breakthrough().start(p); }
                case 31 -> {
                    String mode = m.data(p).inputMode;
                    m.setMode(p, mode.equals("auto") ? "pc" : mode.equals("pc") ? "mobile" : "auto");
                    open(p);
                }
                case 33 -> { m.unequip(p); open(p); }
                case 1, 3, 5 -> {
                    p.closeInventory();
                    m.act(p, new ComboManager.Action[]{ComboManager.Action.SKILL1, ComboManager.Action.COMBO2,
                            ComboManager.Action.SKILL3}[slot / 2]);
                }
                case 7 -> { p.closeInventory(); m.castFinisher(p); }
                default -> {}
            }
        });
    }

    private static ItemStack item(Material type, String name, List<String> lore) {
        ItemStack i = new ItemStack(type);
        ItemMeta meta = i.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(new ArrayList<>(lore));
        i.setItemMeta(meta);
        return i;
    }
}
