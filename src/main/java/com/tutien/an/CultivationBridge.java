package com.tutien.an;

import org.bukkit.entity.Player;

/** Nối hệ Ấn với plugin tu tiên. Plugin khác chỉ cần viết lại interface này. */
public interface CultivationBridge {
    RealmTier tier(Player p);
    /** Dữ liệu của Ấn đang đeo. */
    SealData load(Player p);
    /** Dữ liệu của một Ấn bất kỳ (cho menu). */
    SealData load(Player p, SealType type);
    void save(Player p, SealData d);
    void equip(Player p, SealType type, boolean equipped);
}
