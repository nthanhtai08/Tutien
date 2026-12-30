package com.tutien.an;

import com.tutien.TuTienPlugin;
import com.tutien.data.PlayerData;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.*;

public final class TuTienBridge implements CultivationBridge {
    private final TuTienPlugin plugin;
    private final List<RealmTier> tiers = new ArrayList<>();
    private final Map<String, Integer> stageToTier = new HashMap<>();

    public TuTienBridge(TuTienPlugin plugin, ConfigurationSection realms) {
        this.plugin = plugin;
        for (Map<?, ?> m : realms.getMapList("tiers")) {
            int i = tiers.size();
            Material sigil = Material.matchMaterial(String.valueOf(m.get("sigil")));
            tiers.add(new RealmTier(i, String.valueOf(m.get("name")), ((Number) m.get("max-level")).intValue(),
                    Color.fromRGB(Integer.parseInt(String.valueOf(m.get("color")), 16)),
                    sigil == null ? Material.BLAZE_POWDER : sigil));
            if (m.get("stages") instanceof List<?> list) for (Object s : list) stageToTier.put(String.valueOf(s), i);
        }
        if (tiers.isEmpty()) throw new IllegalStateException("realms.yml không có tiers");
    }

    @Override
    public RealmTier tier(Player p) {
        PlayerData d = plugin.getDataManager().get(p);
        if (d.isPhamNhan()) return tiers.get(0);
        // Cảnh giới cao hơn danh sách (Tiên/Thần giới) tính là tầng cuối.
        return tiers.get(stageToTier.getOrDefault(d.getStage().name(), tiers.size() - 1));
    }

    @Override
    public SealData load(Player p) {
        PlayerData d = plugin.getDataManager().get(p);
        String raw = d.getExtraData().get("an_type") instanceof String x ? x : SealType.PHAN_NO.name();
        SealType type = SealType.PHAN_NO;
        for (SealType t : SealType.values()) if (t.name().equals(raw)) type = t;
        SealData s = load(p, type);
        s.equipped = !raw.equals("NONE");
        return s;
    }

    @Override
    public SealData load(Player p, SealType type) {
        PlayerData d = plugin.getDataManager().get(p);
        String k = type.dataKey; // Phẫn Nộ giữ khoá cũ "an_*" nên không mất dữ liệu
        SealData s = new SealData();
        s.type = type;
        s.level = Math.max(1, d.getExtraInt(k + "_level", 1));
        s.exp = d.getExtraInt(k + "_exp", 0);
        s.unlockedCap = d.getExtraInt(k + "_cap", 10);
        s.mastery = d.getExtraDouble(k + "_mastery", 0);
        s.deviationUntil = d.getExtraLong("an_deviation", 0);
        if (d.getExtraData().get("an_mode") instanceof String m) s.inputMode = m;
        return s;
    }

    @Override
    public void save(Player p, SealData s) {
        PlayerData d = plugin.getDataManager().get(p);
        String k = s.type.dataKey;
        d.setExtraInt(k + "_level", s.level);
        d.setExtraInt(k + "_exp", s.exp);
        d.setExtraInt(k + "_cap", s.unlockedCap);
        d.setExtraDouble(k + "_mastery", s.mastery);
        d.setExtraLong("an_deviation", s.deviationUntil);
        d.setExtraStr("an_mode", s.inputMode);
    }

    @Override
    public void equip(Player p, SealType type, boolean equipped) {
        plugin.getDataManager().get(p).setExtraStr("an_type", equipped ? type.name() : "NONE");
    }
}
