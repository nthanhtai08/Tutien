package com.tutien.an;

import com.tutien.TuTienPlugin;
import com.tutien.compat.Compat;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.io.File;
import java.util.*;

/** Giữ state theo UUID. Chỉ có MỘT ticker chung; task trễ được ghi lại để huỷ. */
/** SkillExecutor: giữ state theo UUID, trả phí, gồng, gây sát thương, chuyển chiêu tới Ấn đang đeo. */
public final class SealManager {
    static final class Session {
        SealData data;
        boolean active, charging, combatRecently;
        double energy = 100;
        int chargeTicks;
        long armedUntil, lastToggle;
        Location chargeAt;
        BossBar bar;
        final List<BukkitTask> tasks = new ArrayList<>();
    }

    private static boolean dealing;
    /** Các listener cũ dùng cờ này để không nhân thêm sát thương lên đòn của Ấn. */
    public static boolean isDealing() { return dealing; }

    final TuTienPlugin plugin;
    private final YamlConfiguration seals, realms;
    private final PlatformAdapter platform = new PlatformAdapter();
    private final CultivationBridge bridge;
    private final SealScalingCalculator calc;
    private final ComboManager combos;
    private final DisplayVfxEngine vfx;
    private final SealBreakthroughManager breakthrough;
    private final Map<SealType, Seal> impl = new EnumMap<>(SealType.class);
    private final SealMenuGui menu;
    private final Map<UUID, Session> sessions = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, Long> cooldowns = new java.util.concurrent.ConcurrentHashMap<>(); // giữ qua relog để không lách hồi chiêu
    private final NamespacedKey atkSpeedKey, moveKey;
    private final BukkitTask ticker;
    private double pendingCap = -1;
    private boolean hitLanded;
    private int frame;

    public SealManager(TuTienPlugin plugin) {
        this.plugin = plugin;
        seals = yaml("seals.yml");
        realms = yaml("realms.yml");
        bridge = new TuTienBridge(plugin, realms);
        calc = new SealScalingCalculator(seals);
        combos = new ComboManager(seals.getLong("emulator-support.pc-combo-ms", 900),
                seals.getLong("emulator-support.touch-combo-ms", 1700),
                seals.getLong("emulator-support.debounce-ms", 90),
                seals.getLong("emulator-support.double-sneak-ms", 400));
        vfx = new DisplayVfxEngine(plugin, platform, seals);
        breakthrough = new SealBreakthroughManager(this);
        impl.put(SealType.PHAN_NO, new PhanNoSeal(this));
        impl.put(SealType.BANG_HA, new BangHaSeal(this));
        impl.put(SealType.KHONG_GIAN, new KhongGianSeal(this));
        menu = new SealMenuGui(this);
        atkSpeedKey = new NamespacedKey(plugin, "an_atk_speed");
        moveKey = new NamespacedKey(plugin, "an_move");
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 2L, 2L);
    }

    private YamlConfiguration yaml(String name) {
        File f = new File(plugin.getDataFolder(), name);
        if (!f.exists()) plugin.saveResource(name, false);
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
        var jar = plugin.getResource(name);
        if (jar != null) cfg.setDefaults(YamlConfiguration.loadConfiguration(
                new java.io.InputStreamReader(jar, java.nio.charset.StandardCharsets.UTF_8)));
        return cfg;
    }

    public YamlConfiguration config() { return seals; }
    public CultivationBridge bridge() { return bridge; }
    public DisplayVfxEngine vfx() { return vfx; }
    public ComboManager combos() { return combos; }
    public SealScalingCalculator calc() { return calc; }
    public SealBreakthroughManager breakthrough() { return breakthrough; }
    public PlatformAdapter platform() { return platform; }

    Session session(Player p) {
        return sessions.computeIfAbsent(p.getUniqueId(), id -> {
            Session s = new Session();
            s.data = bridge.load(p);
            return s;
        });
    }
    public SealData data(Player p) { return session(p).data; }
    public boolean isActive(Player p) { Session s = sessions.get(p.getUniqueId()); return s != null && s.active; }
    public ClientProfile profile(Player p) { return platform.profile(p, data(p).inputMode); }

    Seal seal(Player p) { return impl.get(data(p).type); }
    SealMenuGui menu() { return menu; }

    /** Bedrock có Floodgate thì mở Cumulus Form, còn lại mở rương. */
    public void openMenu(Player p) {
        if (Bukkit.getPluginManager().getPlugin("floodgate") != null && platform.isBedrock(p)) {
            try {
                if (SealCumulusForm.open(this, p)) return;
            } catch (LinkageError e) {
                plugin.getLogger().warning("[Ấn] Không mở được Cumulus Form: " + e);
            }
        }
        menu.open(p);
    }

    public int unlockTier(SealType t) {
        return seals.getInt("unlock-tier." + t.name(), t.defaultTier());
    }

    public List<String> describe(Player p, SealType t) {
        SealData cur = data(p);
        SealData d = cur.type == t ? cur : bridge.load(p, t);
        boolean ok = bridge.tier(p).index() >= unlockTier(t);
        return List.of(
                "§7Cần tầng " + unlockTier(t) + (ok ? " §a(đã mở khoá)" : " §c(chưa mở khoá)"),
                "§7Cấp " + d.level + "/" + d.unlockedCap + " · Vận " + (int) d.mastery + "%",
                "§f" + t.skill1 + ", " + t.combo2,
                "§f" + t.skill3 + ", " + t.finisher,
                cur.equipped && cur.type == t ? "§aĐang đeo" : "§eBấm để trang bị");
    }

    public void equip(Player p, SealType t) {
        Session s = session(p);
        if (breakthrough.isRunning(p.getUniqueId())) { p.sendMessage("§cĐang độ kiếp."); return; }
        if (bridge.tier(p).index() < unlockTier(t)) { p.sendMessage("§cCảnh giới chưa đủ cho " + t.display); return; }
        if (s.data.equipped && s.data.type == t) return;
        deactivate(p);
        impl.get(s.data.type).cleanup(p.getUniqueId());
        bridge.save(p, s.data);
        bridge.equip(p, t, true);
        s.data = bridge.load(p);
        p.sendMessage("§aĐã trang bị " + t.display);
    }

    public void unequip(Player p) {
        Session s = session(p);
        if (breakthrough.isRunning(p.getUniqueId())) { p.sendMessage("§cĐang độ kiếp."); return; }
        deactivate(p);
        impl.get(s.data.type).cleanup(p.getUniqueId());
        bridge.equip(p, s.data.type, false);
        s.data.equipped = false;
    }

    public void setMode(Player p, String mode) {
        SealData d = data(p);
        d.inputMode = mode;
        bridge.save(p, d);
        p.sendMessage("§aPhím: " + profile(p).hints());
    }

    // ---------- bật / tắt ----------

    public void activate(Player p) {
        Session s = session(p);
        if (s.active) return;
        if (!s.data.equipped) { p.sendMessage("§cChưa đeo Ấn, dùng /an menu."); return; }
        if (bridge.tier(p).index() < unlockTier(s.data.type)) { p.sendMessage("§cCảnh giới chưa đủ."); return; }
        if (bridge.tier(p).index() < 1) { p.sendMessage("§cPhàm Nhân chưa kết được Ấn."); return; }
        if (s.data.deviated()) { p.sendMessage("§cĐang tẩu hỏa nhập ma."); return; }
        s.active = true;
        s.bar = Bukkit.createBossBar("", BarColor.RED, BarStyle.SEGMENTED_10);
        s.bar.addPlayer(p);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.7f);
        vfx.array(p.getLocation(), bridge.tier(p).color(), 2.5);
        cue(p, "activate");
        for (String model : new String[]{"dragon", "armor"})
            if (bridge.tier(p).index() >= seals.getInt("vfx.models." + model + "-min-tier")) cue(p, model);
    }

    public void deactivate(Player p) {
        Session s = sessions.get(p.getUniqueId());
        if (s == null) return;
        if (s.active && p.isOnline()) cue(p, "deactivate");
        s.active = false;
        s.charging = false;
        s.armedUntil = 0;
        s.tasks.forEach(BukkitTask::cancel);
        s.tasks.clear();
        closeCharge(p.getUniqueId(), s);
        if (s.bar != null) { s.bar.removeAll(); s.bar = null; }
        vfx.remove(p.getUniqueId());
        buff(p, (Attribute) attackSpeed(), atkSpeedKey, 0);
        buff(p, Compat.MOVEMENT_SPEED, moveKey, 0);
    }

    /** Quit / chết / đổi world. */
    public void cleanup(Player p, boolean forget) {
        Session s = sessions.get(p.getUniqueId());
        breakthrough.cancel(p.getUniqueId());
        combos.clear(p.getUniqueId());
        if (s == null) return;
        deactivate(p);
        impl.values().forEach(x -> x.cleanup(p.getUniqueId()));
        bridge.save(p, s.data);
        if (forget) { sessions.remove(p.getUniqueId()); platform.forget(p.getUniqueId()); }
    }

    public void shutdown() {
        ticker.cancel();
        for (Player p : Bukkit.getOnlinePlayers()) cleanup(p, true);
        sessions.clear();
    }

    /** Gọi skill MythicMobs gắn với một thời điểm (dùng để chạy model ModelEngine). Để trống = bỏ qua. */
    void cue(Player p, String moment) {
        String skill = seals.getString("vfx.mythic-skills." + moment, "");
        if (!skill.isBlank() && plugin.getMythicMobsHook() != null)
            plugin.getMythicMobsHook().castSkillOnEntity(p, skill);
    }

    /** Đọc dữ liệu cho placeholder mà không tạo session mới. */
    SealData peek(Player p) {
        Session s = sessions.get(p.getUniqueId());
        return s != null ? s.data : bridge.load(p);
    }

    // ---------- hành động ----------

    public void act(Player p, ComboManager.Action a) {
        Session s = session(p);
        if (a == ComboManager.Action.NONE || breakthrough.isRunning(p.getUniqueId())) return;
        if (a == ComboManager.Action.TOGGLE) { toggle(p, s); return; }
        if (!s.active) return;
        switch (a) {
            case SKILL1 -> { closeCharge(p.getUniqueId(), s); seal(p).skill1(p); }
            case COMBO2 -> { closeCharge(p.getUniqueId(), s); seal(p).combo2(p); }
            case SKILL3 -> seal(p).skill3(p);
            default -> {}
        }
    }

    /** Tắt -> bật. Đang bật: cúi nhìn đất để tắt; còn lại là Đòn kết (bấm 2 lần xác nhận). */
    private void toggle(Player p, Session s) {
        long now = System.currentTimeMillis();
        boolean held = now - s.lastToggle < 300; // giữ chuột phải lặp mỗi 200ms: không tính
        s.lastToggle = now;
        if (held) return;
        if (!s.active) { activate(p); return; }
        if (p.getLocation().getPitch() > 60) { deactivate(p); return; }
        String why = finisherBlock(p, s);
        if (why != null) { p.sendActionBar("§c" + why + " §7(cúi nhìn đất để tắt Ấn)"); return; }
        if (now > s.armedUntil) {
            s.armedUntil = now + seals.getLong("emulator-support.finisher-confirm-ms", 2500);
            p.sendTitle("", "§4Bấm lần nữa để tung Đòn Kết", 0, 30, 10);
        } else castFinisher(p);
    }

    /** Dùng cho xác nhận lần 2 và nút trong menu. */
    void castFinisher(Player p) {
        Session s = session(p);
        if (!s.active || breakthrough.isRunning(p.getUniqueId())) return;
        String why = finisherBlock(p, s);
        if (why != null) { p.sendActionBar("§c" + why); return; }
        s.armedUntil = 0;
        if (!pay(p, "finisher")) return;
        interrupt(p);
        cue(p, "finisher-start");
        vfx.banner(p, s.data.type.color + s.data.type.finisher);
        seal(p).finisher(p);
    }

    /** Chiêu ưu tiên cao (Đòn kết, Phá cảnh) huỷ gồng và các đòn đang chờ. */
    void interrupt(Player p) {
        Session s = session(p);
        closeCharge(p.getUniqueId(), s);
        s.tasks.forEach(BukkitTask::cancel);
        s.tasks.clear();
    }

    /** Huỷ gồng mà không xả. */
    private void closeCharge(UUID id, Session s) {
        s.charging = false;
        ((KhongGianSeal) impl.get(SealType.KHONG_GIAN)).closeDomain(id);
    }

    private String finisherBlock(Player p, Session s) {
        int level = skillInt(p, "finisher.min-level");
        if (s.data.level < level) return "Đòn Kết cần Ấn cấp " + level;
        if (bridge.tier(p).index() < skillInt(p, "finisher.min-tier")) return "Cảnh giới chưa đủ cho Đòn Kết";
        long left = cooldownLeft(p, "finisher");
        return left > 0 ? "Đòn Kết hồi " + left + "s" : null;
    }

    long cooldownLeft(Player p, String skill) {
        long ms = cooldowns.getOrDefault(key(p, skill), 0L) - System.currentTimeMillis();
        return ms > 0 ? ms / 1000 + 1 : 0;
    }

    private String key(Player p, String skill) { return p.getUniqueId() + peek(p).type.name() + skill; }
    int skillInt(Player p, String path) { return seals.getInt(data(p).type.configPrefix + "skills." + path); }

    /** Kiểm tra cấp, hồi chiêu, Linh Lực rồi trừ. */
    boolean pay(Player p, String skill) {
        Session s = session(p);
        String k = data(p).type.configPrefix + "skills." + skill + ".";
        int need = seals.getInt(k + "min-level");
        double cost = seals.getDouble(k + "cost");
        long left = cooldownLeft(p, skill);
        String error = s.data.level < need ? "Cần Ấn cấp " + need
                : left > 0 ? "Hồi chiêu " + left + "s" : s.energy < cost ? "Không đủ Linh Lực" : null;
        if (error != null) { p.sendActionBar("§c" + error); return false; }
        s.energy -= cost;
        cooldowns.put(key(p, skill), System.currentTimeMillis() + seals.getLong(k + "cooldown") * 1000);
        return true;
    }

    // ---------- gồng ----------

    /** Gồng kiểu bật/xả: bấm lần 1 trả phí và mở, lần 2 xả. */
    void toggleCharge(Player p, String skill) {
        Session s = session(p);
        if (s.charging) { releaseCharge(p); return; }
        if (!pay(p, skill)) return;
        s.charging = true;
        s.chargeTicks = 0;
        s.chargeAt = p.getLocation();
        cue(p, "charge");
        seal(p).chargeTick(p, 0);
        p.sendActionBar("§6Đang gồng " + s.data.type.skill3 + "... bấm lại để xả");
    }

    void releaseCharge(Player p) {
        Session s = session(p);
        if (!s.charging) return;
        s.charging = false;
        seal(p).release(p, Math.min(1.0, s.chargeTicks / (double) Math.max(1, skillInt(p, "skill3.max-charge-ticks"))));
    }

    void later(Player p, long delay, Runnable r) {
        Session s = session(p);
        s.tasks.removeIf(t -> !Bukkit.getScheduler().isQueued(t.getTaskId()));
        s.tasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && !p.isDead() && s.active) r.run();
        }, delay));
    }

    // ---------- chiến đấu ----------

    double maxHealth(LivingEntity e) {
        AttributeInstance a = e.getAttribute(Compat.MAX_HEALTH);
        return a == null ? 20 : a.getValue();
    }

    /** Huyết Nộ (passive): tỉ lệ máu đã mất 0..1. */
    double rage(Player p) { return Math.max(0, Math.min(1, 1 - p.getHealth() / maxHealth(p))); }

    double power(Player p, String skill) {
        return seals.getDouble(data(p).type.configPrefix + "skills." + skill + ".damage") * calc.multiplier(data(p), bridge.tier(p))
                * (1 + seal(p).passiveRatio(p) * seals.getDouble("passive.damage-bonus", 0.4));
    }

    List<LivingEntity> targets(Player p, double r) { return targetsAt(p, p.getLocation(), r); }

    /** Địch hợp lệ quanh một điểm (không gồm bản thân, thú của mình, người không được PvP). */
    List<LivingEntity> targetsAt(Player p, Location center, double r) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : center.getWorld().getNearbyEntities(center, r, 3, r)) {
            if (e.equals(p) || !(e instanceof LivingEntity le) || e instanceof ArmorStand || le.isDead() || le.isInvulnerable()) continue;
            if (e instanceof Tameable t && p.getUniqueId().equals(t.getOwnerUniqueId())) continue;
            if (e instanceof Player v && (!p.getWorld().getPVP() || !p.canSee(v)
                    || v.getGameMode() == GameMode.CREATIVE || v.getGameMode() == GameMode.SPECTATOR)) continue;
            if (p.hasLineOfSight(le)) out.add(le);
        }
        return out;
    }

    List<LivingEntity> cone(Player p, double r, double halfAngle) {
        Vector look = p.getLocation().getDirection().setY(0);
        List<LivingEntity> out = targets(p, r);
        if (look.lengthSquared() < 1e-4) return out;
        out.removeIf(e -> {
            Vector to = e.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            return to.lengthSquared() > 0.01 && look.angle(to) > Math.toRadians(halfAngle);
        });
        return out;
    }

    /** Gây sát thương qua event nên WorldGuard / tông môn / đấu trường vẫn huỷ được. */
    boolean hit(Player p, LivingEntity target, double dmg, boolean finisher) {
        hitLanded = false;
        pendingCap = -1;
        if (target instanceof Player v) {
            dmg *= calc.suppression(bridge.tier(p).index(), bridge.tier(v).index());
            pendingCap = calc.pvpCap(maxHealth(v), finisher);
            dmg = Math.min(dmg, pendingCap);
        }
        dealing = true;
        try {
            if (finisher) target.setNoDamageTicks(0);
            target.damage(dmg, p);
        } finally { dealing = false; pendingCap = -1; }
        return hitLanded;
    }
    double pendingCap() { return pendingCap; }
    void landed() { hitLanded = true; }

    // ---------- EXP / đạo vận ----------

    public void addExp(Player p, int amount) {
        Session s = session(p);
        SealData d = s.data;
        int cap = Math.min(d.unlockedCap, bridge.tier(p).maxLevel());
        if (d.level >= cap) return; // kẹt cấp: phải phá cảnh
        d.exp += amount;
        while (d.level < cap && d.exp >= calc.expToNext(d.level)) {
            d.exp -= calc.expToNext(d.level);
            d.level++;
            p.sendMessage("§6Ấn lên cấp " + d.level + (d.level == d.unlockedCap && d.level < 100 ? " §e- dùng /an dotpha" : ""));
        }
        if (d.level >= cap) d.exp = 0;
        s.combatRecently = true;
        bridge.save(p, d);
    }

    // ---------- tick ----------

    private Object attackSpeed() {
        Attribute a = Registry.ATTRIBUTE.get(NamespacedKey.minecraft("attack_speed"));
        return a != null ? a : Registry.ATTRIBUTE.get(NamespacedKey.minecraft("generic.attack_speed"));
    }

    private void buff(Player p, Attribute attr, NamespacedKey key, double amount) {
        AttributeInstance i = p.getAttribute(attr);
        if (i == null) return;
        for (AttributeModifier mod : i.getModifiers()) {
            if (!key.equals(mod.getKey())) continue;
            if (amount > 0 && Math.abs(mod.getAmount() - amount) < 0.01) return;
            i.removeModifier(mod);
        }
        if (amount > 0) i.addTransientModifier(new AttributeModifier(key, amount,
                AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
    }

    private void tick() {
        frame += 2;
        for (Player p : Bukkit.getOnlinePlayers()) {
            Session s = sessions.get(p.getUniqueId());
            if (s == null || p.isDead()) continue;
            if (frame % 20 == 0) breakthrough.tick(p);
            if (!s.active) {
                if (frame % 20 == 0) s.energy = Math.min(100, s.energy + seals.getDouble("energy.regen-per-second", 4));
                continue;
            }
            RealmTier t = bridge.tier(p);
            vfx.aura(p, t, frame);
            if (s.charging) {
                s.chargeTicks += 2;
                boolean moved = seal(p).holdStill() && (!s.chargeAt.getWorld().equals(p.getWorld())
                        || s.chargeAt.distanceSquared(p.getLocation()) > 2.25);
                seal(p).chargeTick(p, s.chargeTicks);
                if (moved || s.chargeTicks >= skillInt(p, "skill3.max-charge-ticks")) releaseCharge(p);
            }
            if (frame % 20 != 0) continue;
            s.energy = Math.min(100, s.energy + seals.getDouble("energy.regen-per-second", 4));
            buff(p, (Attribute) attackSpeed(), atkSpeedKey, seal(p).passiveRatio(p) * seals.getDouble("passive.attack-speed-bonus", 0.3));
            buff(p, Compat.MOVEMENT_SPEED, moveKey, seal(p).passiveRatio(p) * seals.getDouble("passive.move-speed-bonus", 0.2));
            // Đạo Vận tăng mỗi phút giữ ấn, chỉ khi có giao chiến để tránh treo máy.
            if (frame % 1200 == 0 && s.combatRecently) {
                s.data.mastery = Math.min(100, s.data.mastery + seals.getDouble("mastery.per-minute", 0.5));
                s.combatRecently = false;
                bridge.save(p, s.data);
            }
            hud(p, s, t);
        }
    }

    private void hud(Player p, Session s, RealmTier t) {
        SealData d = s.data;
        String progress = breakthrough.isRunning(p.getUniqueId()) ? "§5Độ kiếp"
                : d.level >= d.unlockedCap && d.level < 100 ? "§eChờ phá cảnh"
                : d.level >= t.maxLevel() ? "§7Chạm trần cảnh giới" : d.exp + "/" + calc.expToNext(d.level);
        s.bar.setTitle(d.type.color + d.type.display + " §f" + t.name() + " Lv." + d.level + " §7| " + progress
                + " §7| Vận " + (int) d.mastery + "% §b| LL " + (int) s.energy);
        s.bar.setProgress(Math.max(0, Math.min(1, s.energy / 100)));
        StringBuilder cd = new StringBuilder();
        for (String[] k : new String[][]{{"skill1", "1"}, {"combo2", "2"}, {"skill3", "3"}, {"finisher", "Kết"}}) {
            long left = cooldownLeft(p, k[0]);
            cd.append(left > 0 ? "§c" + k[1] + ":" + left + "s " : "§a" + k[1] + " ");
        }
        p.sendActionBar(cd + "§7" + profile(p).hints());
    }
}
