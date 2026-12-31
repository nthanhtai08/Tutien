package com.tutien.compat;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;

/** Tra cứu các hằng số đã đổi tên giữa các phiên bản (1.21 -> 26.3). */
public final class Compat {
    private Compat() {}

    public static final Attribute MAX_HEALTH = attr("max_health", "generic.max_health");
    public static final Attribute ATTACK_DAMAGE = attr("attack_damage", "generic.attack_damage");
    public static final Attribute MOVEMENT_SPEED = attr("movement_speed", "generic.movement_speed");
    public static final Attribute ATTACK_SPEED = attr("attack_speed", "generic.attack_speed");
    public static final Attribute ARMOR = attr("armor", "generic.armor");
    public static final Attribute ARMOR_TOUGHNESS = attr("armor_toughness", "generic.armor_toughness");
    public static final Attribute KNOCKBACK_RESISTANCE = attr("knockback_resistance", "generic.knockback_resistance");

    /** CHAIN đổi thành IRON_CHAIN từ 1.21.9. */
    public static final Material CHAIN = material("IRON_CHAIN", "CHAIN");

    private static Attribute attr(String modern, String legacy) {
        Attribute a = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(modern));
        if (a == null) a = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(legacy));
        if (a == null) throw new IllegalStateException("Không tìm thấy attribute: " + modern);
        return a;
    }

    private static Material material(String modern, String legacy) {
        Material m = Material.getMaterial(modern);
        return m != null ? m : Material.getMaterial(legacy);
    }
}
