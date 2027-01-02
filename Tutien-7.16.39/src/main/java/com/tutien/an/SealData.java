package com.tutien.an;

/** Cấp/EXP/trần/Đạo Vận riêng từng Ấn; tẩu hỏa, chế độ phím và Ấn đang đeo là chung. */
public final class SealData {
    public SealType type = SealType.PHAN_NO;
    public boolean equipped = true;
    public int level = 1, exp = 0, unlockedCap = 10;
    public double mastery = 0;
    public long deviationUntil = 0;
    public String inputMode = "auto";

    public boolean deviated() { return deviationUntil > System.currentTimeMillis(); }
}
