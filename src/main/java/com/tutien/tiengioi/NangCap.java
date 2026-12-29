package com.tutien.tiengioi;

import org.bukkit.Material;

/** Các hệ thống nâng cấp: tốn Tiên Duyên, cộng chỉ số vĩnh viễn theo cấp. */
public enum NangCap {
    //            tên, icon, cấp tối đa, giá gốc, công, thủ, máu, tu luyện (mỗi cấp)
    HUYET_MACH("Huyết Mạch Thức Tỉnh", Material.REDSTONE, 10, 40, .02, 0, .03, 0, "Đánh thức huyết mạch chủng tộc"),
    NGO_DAO("Ngộ Đạo Lĩnh Vực", Material.ENDER_EYE, 10, 50, .01, .01, 0, 0, "Mở /tg linhvuc để áp chế quanh thân"),
    THAN_HON("Thần Hồn Tu Luyện", Material.SOUL_LANTERN, 20, 25, 0, .015, 0, .02, "Rèn luyện thần hồn"),
    PHAN_THAN("Phân Thân Tu Luyện", Material.ARMOR_STAND, 10, 60, 0, 0, 0, 0, "Mỗi phút nhận 0.05% Linh Khí/cấp"),
    THAN_KHI("Thần Khí Thức Tỉnh", Material.NETHERITE_SWORD, 15, 35, .03, 0, 0, 0, "Thức tỉnh khí linh"),
    LINH_SUNG("Linh Sủng Tiến Hóa (Linh Khế)", Material.EGG, 10, 35, .015, .01, 0, 0, "Khế ước linh sủng phản bổ chủ nhân"),
    LINH_CAN("Linh Căn Tiến Hóa", Material.OAK_SAPLING, 10, 60, 0, 0, 0, .05, "Tẩy tủy linh căn"),
    PHAP_TAC("Pháp Tắc Nguyên Tố", Material.BLAZE_POWDER, 10, 45, .01, 0, 0, 0, "Đòn đánh kèm hiệu ứng: /tg nguyento"),
    MA_TU("Hệ Thống Ma Tu", Material.WITHER_ROSE, 10, 30, .05, -.02, 0, 0, "Công cao, thủ giảm"),
    DAN_TU("Hệ Thống Đan Tu", Material.GLOWSTONE_DUST, 10, 30, 0, 0, .03, .01, "Đan khí dưỡng thân"),
    PHU_TU("Hệ Thống Phù Tu", Material.PAPER, 10, 30, .025, 0, 0, 0, "Phù lục trợ chiến"),
    TRAN_TU("Hệ Thống Trận Tu", Material.LODESTONE, 10, 30, 0, .03, 0, 0, "Trận pháp hộ thân"),
    TRUYEN_THUA("Truyền Thừa Tiên Nhân", Material.ENCHANTED_BOOK, 5, 150, .05, .05, .05, 0, "Cần vượt Tháp tầng 10"),
    TIEN_THANH("Hệ Thống Tiên Thành", Material.BELL, 10, 80, 0, .01, 0, .03, "Xây dựng tiên thành riêng"),
    TRU_VAT("Trữ Vật Tiến Hóa", Material.ENDER_CHEST, 6, 40, 0, 0, 0, 0, "Mỗi cấp thêm 1 hàng kho: /tg kho"),
    LIEN_CHIEU("Kỹ Năng Liên Chiêu", Material.IRON_SWORD, 5, 50, 0, 0, 0, 0, "Đánh liên tiếp 5 đòn gây bộc phát");

    public final String ten, moTa;
    public final Material icon;
    public final int maxCap, gia;
    public final double cong, thu, mau, tuLuyen;

    NangCap(String ten, Material icon, int maxCap, int gia, double cong, double thu, double mau,
            double tuLuyen, String moTa) {
        this.ten = ten; this.icon = icon; this.maxCap = maxCap; this.gia = gia;
        this.cong = cong; this.thu = thu; this.mau = mau; this.tuLuyen = tuLuyen; this.moTa = moTa;
    }

    public String key() { return "tg_up_" + name().toLowerCase(java.util.Locale.ROOT); }

    public int giaCap(int capHienTai) { return gia * (capHienTai + 1); }
}
