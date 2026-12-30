package com.tutien.thanhthao;

import org.bukkit.Material;

/** 5 nghề thành thạo, mỗi nghề có 4 kỹ năng ở cấp 10/30/50/100. */
public enum Nghe {
    DON_GO("dongo", "Đốn Gỗ", "_AXE",
            "Phạt Mộc: ngồi + chuột phải, 3s chặt 1 phát đổ cả cây",
            "Mộc Tâm: cầm rìu được Đào Nhanh II",
            "Hồi Sinh: tự trồng lại mầm cây",
            "Vạn Mộc Quy Tông: Phạt Mộc dài 15s, gỗ rơi x2"),
    KHAI_KHOANG("khoang", "Khai Khoáng", "_PICKAXE",
            "Khai Mạch: ngồi + chuột phải, 3s đào 1 phát cả mạch quặng",
            "Thổ Nhãn: cầm cúp được nhìn đêm và Đào Nhanh II",
            "Hỏa Luyện: quặng sắt/vàng/đồng tự nung",
            "Băng Sơn: khai mạch dài 10s, đào vùng 3x3x3"),
    TRONG_TROT("trong", "Trồng Trọt", "_HOE",
            "Gieo Lại: thu hoạch xong tự trồng lại",
            "Liêm Phong: thu hoạch vùng 3x3",
            "Thôi Sinh: ngồi + chuột phải, cây quanh 4 ô lớn ngay",
            "Phong Thu: thu hoạch 5x5, nông sản x2"),
    SAN_QUAI("sanquai", "Săn Quái", "_SWORD",
            "Hút Huyết: hồi máu bằng 5% sát thương",
            "Bạo Kích: 20% gây x1.5 sát thương",
            "Kiếm Phong: chém lan quái xung quanh",
            "Trảm Sát: quái thường dưới 20% máu chết ngay"),
    CHE_TAO("chetao", "Chế Tạo", null,
            "Khéo Tay: 10% được thêm 1 thành phẩm",
            "Tinh Thông: chế tạo được thêm kinh nghiệm",
            "Tu Bổ: ngồi + chuột phải bàn chế tạo để sửa đồ đang cầm",
            "Thần Công: đồ nghề/giáp chế ra có Không Phá Vỡ III");

    public static final int[] MOC = {10, 30, 50, 100};

    public final String id;
    public final String ten;
    private final String toolSuffix;
    public final String[] kyNang;

    Nghe(String id, String ten, String toolSuffix, String... kyNang) {
        this.id = id; this.ten = ten; this.toolSuffix = toolSuffix; this.kyNang = kyNang;
    }

    public boolean dungCu(Material m) { return toolSuffix != null && m.name().endsWith(toolSuffix); }

    public static Nghe theoDungCu(Material m) {
        for (Nghe n : values()) if (n.dungCu(m)) return n;
        return null;
    }

    public static Nghe theoId(String s) {
        for (Nghe n : values()) if (n.id.equalsIgnoreCase(s)) return n;
        return null;
    }
}
