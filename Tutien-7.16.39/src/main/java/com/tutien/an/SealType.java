package com.tutien.an;

import org.bukkit.Material;

public enum SealType {
    PHAN_NO("Ấn Phẫn Nộ", "§c", Material.BLAZE_POWDER, "an", "",
            "Huyết Trảm", "Liên Nộ Kích", "Nộ Hống", "Diệt Thiên Trảm", 1),
    BANG_HA("Ấn Băng Hà", "§b", Material.BLUE_ICE, "an_bh", "bang-ha.",
            "Hàn Băng Trảm", "Băng Liệt", "Băng Ngục Lĩnh Vực", "Vạn Kiếm Băng Vũ", 2),
    KHONG_GIAN("Ấn Không Gian", "§d", Material.ENDER_EYE, "an_kg", "khong-gian.",
            "Không Gian Neo", "Thiểm Trảm", "Vực Phân Phối", "Liệt Không Trảm", 3);

    public final String display, color, skill1, combo2, skill3, finisher;
    public final Material icon;
    /** Tiền tố khoá lưu trong PlayerData và tiền tố đường dẫn trong seals.yml. */
    public final String dataKey, configPrefix;
    private final int defaultTier;

    SealType(String display, String color, Material icon, String dataKey, String configPrefix,
             String skill1, String combo2, String skill3, String finisher, int defaultTier) {
        this.display = display; this.color = color; this.icon = icon;
        this.dataKey = dataKey; this.configPrefix = configPrefix;
        this.skill1 = skill1; this.combo2 = combo2; this.skill3 = skill3; this.finisher = finisher;
        this.defaultTier = defaultTier;
    }

    public int defaultTier() { return defaultTier; }
}
