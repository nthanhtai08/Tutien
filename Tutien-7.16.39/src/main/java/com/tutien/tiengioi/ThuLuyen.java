package com.tutien.tiengioi;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;

/** Các loại thí luyện chiến đấu trong Thế Giới Tu Tiên. */
public enum ThuLuyen {
    BI_CANH("Bí Cảnh Thám Hiểm", Material.MOSSY_COBBLESTONE, 5, 1, 20, EntityType.ZOMBIE, EntityType.SPIDER),
    THAP("Tháp Thí Luyện Vô Tận", Material.END_ROD, 4, 1, 10, EntityType.SKELETON, EntityType.ZOMBIE),
    DI_TICH("Di Tích Cổ Đại", Material.CHISELED_STONE_BRICKS, 6, 2, 30, EntityType.HUSK, EntityType.STRAY),
    VAN_TOC("Vạn Tộc Đại Chiến", Material.SHIELD, 10, 3, 50,
            EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.PILLAGER, EntityType.WITCH),
    THAN_THU("Thần Thú Giáng Thế", Material.DRAGON_BREATH, 1, 8, 60, EntityType.RAVAGER),
    CHIEN_TRUONG("Chiến Trường Viễn Cổ", Material.IRON_AXE, 15, 3, 70,
            EntityType.WITHER_SKELETON, EntityType.VINDICATOR),
    DO_KIEP("Độ Kiếp Dị Biến", Material.LIGHTNING_ROD, 5, 4, 45, EntityType.VEX, EntityType.BLAZE),
    BOSS_DOT_BIEN("Boss Thế Giới Đột Biến", Material.WITHER_SKELETON_SKULL, 1, 12, 90, EntityType.WITHER_SKELETON),
    CUU_TRONG("Cửu Trọng Thiên Giới", Material.BEACON, 8, 4, 60, EntityType.VINDICATOR, EntityType.BLAZE);

    public final String ten;
    public final Material icon;
    public final int soQuai, heSo, thuong;
    public final EntityType[] loai;

    ThuLuyen(String ten, Material icon, int soQuai, int heSo, int thuong, EntityType... loai) {
        this.ten = ten; this.icon = icon; this.soQuai = soQuai; this.heSo = heSo;
        this.thuong = thuong; this.loai = loai;
    }
}
