package com.tutien.an;

import org.bukkit.configuration.ConfigurationSection;

public final class SealScalingCalculator {
    private final ConfigurationSection c;
    public SealScalingCalculator(ConfigurationSection seals) { this.c = seals; }

    private static double clamp(double v, double min, double max) { return Math.max(min, Math.min(max, v)); }

    /** base x (1+cấp) x (1+tầng) x (1+đạo vận), có trần. */
    public double multiplier(SealData d, RealmTier t) {
        double m = (1 + (d.level - 1) * c.getDouble("scale.per-level", 0.015))
                * (1 + t.index() * c.getDouble("scale.per-tier", 0.12))
                * (1 + d.mastery / 100.0 * c.getDouble("scale.mastery-max", 0.25));
        return clamp(m, 1, c.getDouble("scale.max-multiplier", 6));
    }

    public double suppression(int attackerTier, int victimTier) {
        if (!c.getBoolean("suppression.enabled", true)) return 1;
        return clamp(1 + (attackerTier - victimTier) * c.getDouble("suppression.per-tier", 0.05),
                c.getDouble("suppression.min", 0.75), c.getDouble("suppression.max", 1.15));
    }

    public double resistance(RealmTier t) {
        return clamp(t.index() * c.getDouble("scale.resist-per-tier", 0.02), 0, c.getDouble("scale.max-resist", 0.2));
    }

    /** Trần một đòn lên người chơi, tính theo % máu tối đa của nạn nhân. */
    public double pvpCap(double victimMaxHealth, boolean finisher) {
        return victimMaxHealth * c.getDouble(finisher ? "pvp.finisher-max-hp-ratio" : "pvp.skill-max-hp-ratio",
                finisher ? 0.6 : 0.3);
    }

    public int expToNext(int level) { return c.getInt("exp.base", 40) + level * c.getInt("exp.per-level", 8); }
}
