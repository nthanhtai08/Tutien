package com.tutien.an;

import org.bukkit.Color;
import org.bukkit.Material;

public record RealmTier(int index, String name, int maxLevel, Color color, Material sigil) {}
