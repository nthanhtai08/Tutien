package com.tutien.dongmau;

import org.bukkit.Location;
import org.bukkit.plugin.Plugin;
import org.joml.Quaternionf;

public final class ResourcePackVfx {
    public enum Event {
        BREAKTHROUGH_CHARGE, TRIAL_WAVE, BREAKTHROUGH_SUCCESS, BREAKTHROUGH_FAIL,
        BOSS_SPAWN, SKILL, PHABAO, LINH_CAN, TOC, DAN_DUOC, CONG_PHAP
    }

    private ResourcePackVfx() {}

    public static void play(Plugin plugin, Location location, Event event, String detail) {
        if (location == null || location.getWorld() == null
                || !plugin.getConfig().getBoolean("effects.enabled", true)) return;

        Location center = location.clone().add(0, 0.15, 0);
        Quaternionf upright = Hinh.doiMat(new org.bukkit.util.Vector(0, 0, 1));
        switch (event) {
            case BREAKTHROUGH_CHARGE -> Hinh.tran(plugin, center, Hinh.PHU_VAN, 3.2f, 60);
            case TRIAL_WAVE -> {
                Hinh.tran(plugin, center, Hinh.TRAN_VANG, 5.5f, 36);
                Hinh.no(plugin, center, Hinh.SET_VANG, upright, 0.25f, 3.5f, 12);
            }
            case BREAKTHROUGH_SUCCESS -> {
                Hinh.tran(plugin, center, Hinh.TRAN_VANG, 7.0f, 55);
                Hinh.no(plugin, center, Hinh.COT_SANG, upright, 0.35f, 5.5f, 22);
                Hinh.no(plugin, center, Hinh.CHOP_VANG, upright, 0.2f, 4.5f, 9);
            }
            case BREAKTHROUGH_FAIL -> {
                Hinh.tran(plugin, center, Hinh.NUT_DO, 4.0f, 40);
                Hinh.no(plugin, center, Hinh.CONG_DO, upright, 0.2f, 3.0f, 10);
            }
            case BOSS_SPAWN -> {
                Hinh.tran(plugin, center, Hinh.TRAN_DO, 6.0f, 55);
                Hinh.no(plugin, center, Hinh.CONG_DO, upright, 0.25f, 4.5f, 14);
                Hinh.no(plugin, center, Hinh.COT_SANG, upright, 0.2f, 3.8f, 18);
            }
            case SKILL -> Hinh.no(plugin, center, skillModel(detail), upright, 0.2f, 2.8f, 10);
            case PHABAO -> {
                Hinh.tran(plugin, center, Hinh.TRAN_VANG, 3.0f, 32);
                Hinh.no(plugin, center, Hinh.CHOP_VANG, upright, 0.15f, 2.4f, 8);
            }
            case LINH_CAN -> Hinh.no(plugin, center, Hinh.PHU_VAN, upright, 0.2f, 2.5f, 14);
            case TOC -> Hinh.no(plugin, center, Hinh.CANH_VANG, upright, 0.2f, 2.6f, 14);
            case DAN_DUOC -> Hinh.no(plugin, center, Hinh.CAU_LUA, upright, 0.15f, 2.0f, 9);
            case CONG_PHAP -> {
                Hinh.tran(plugin, center, Hinh.PHU_VAN, 2.6f, 30);
                Hinh.no(plugin, center, Hinh.VUOT_SANG, upright, 0.2f, 2.5f, 10);
            }
        }
    }

    private static int skillModel(String skillId) {
        String id = skillId == null ? "" : skillId.toLowerCase(java.util.Locale.ROOT);
        if (id.contains("bang") || id.contains("dong")) return Hinh.SAO_BANG;
        if (id.contains("khong") || id.contains("khong_gian") || id.contains("khonggian")) return Hinh.NGUYET_THUC;
        if (id.contains("hoa") || id.contains("lua") || id.contains("nghiep")) return Hinh.CAU_LUA;
        if (id.contains("loi") || id.contains("sam")) return Hinh.SET_VANG;
        if (id.contains("kiem") || id.contains("sat")) return Hinh.VUOT_SANG;
        return Hinh.PHU_VAN;
    }
}
