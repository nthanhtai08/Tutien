package com.tutien.tiengioi;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** GUI đơn giản: mỗi ô gắn một hành động. */
public class Menu implements InventoryHolder {

    /** Đánh dấu kho trữ vật (được phép lấy/đặt đồ). */
    public record Kho(UUID owner) implements InventoryHolder {
        @Override
        public Inventory getInventory() { return null; }
    }

    private final Inventory inv;
    private final Map<Integer, Runnable> actions = new HashMap<>();

    public Menu(String title, int rows) {
        inv = Bukkit.createInventory(this, rows * 9, title);
    }

    public void set(int slot, Material icon, String name, Runnable action, String... lore) {
        if (slot >= inv.getSize()) return;
        ItemStack item = new ItemStack(icon);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(Arrays.asList(lore));
            item.setItemMeta(meta);
        }
        inv.setItem(slot, item);
        if (action != null) actions.put(slot, action);
    }

    public void setHead(int slot, UUID owner, String name, String... lore) {
        if (slot >= inv.getSize()) return;
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        if (item.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(owner));
            meta.setDisplayName(name);
            meta.setLore(Arrays.asList(lore));
            item.setItemMeta(meta);
        }
        inv.setItem(slot, item);
    }

    public void click(int slot) {
        Runnable r = actions.get(slot);
        if (r != null) r.run();
    }

    @Override
    public Inventory getInventory() { return inv; }
}
