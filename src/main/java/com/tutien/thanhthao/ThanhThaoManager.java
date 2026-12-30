package com.tutien.thanhthao;

import com.tutien.TuTienPlugin;
import com.tutien.compat.Compat;
import com.tutien.data.PlayerData;

import org.bukkit.*;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.command.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Hệ Thành Thạo: làm nghề -> lên cấp -> Phàm Nhân đột phá vào Luyện Khí. */
public class ThanhThaoManager implements Listener, CommandExecutor, TabCompleter {

    private final TuTienPlugin plugin;
    private final NamespacedKey hpKey;
    private final NamespacedKey spawnerKey;
    /** Đang phá block do kỹ năng lan: không kích hoạt lan tiếp. */
    private final Set<UUID> dangLan = new HashSet<>();
    private final Map<String, Long> hieuLuc = new HashMap<>();
    private final Map<String, Long> hoiChieu = new HashMap<>();
    /** Block tự nhiên vừa phá, dùng cho x2 / tự nung ở BlockDropItemEvent. */
    private final Map<Block, Nghe> choDrop = new HashMap<>();

    public ThanhThaoManager(TuTienPlugin plugin) {
        this.plugin = plugin;
        this.hpKey = new NamespacedKey(plugin, "thanhthao_hp");
        this.spawnerKey = new NamespacedKey(plugin, "tu_spawner");
        Bukkit.getScheduler().runTaskTimer(plugin, () -> Bukkit.getOnlinePlayers().forEach(this::capNhatBuff), 20L, 10L);
    }

    // ================= DỮ LIỆU =================

    private PlayerData data(Player p) { return plugin.getDataManager().get(p); }
    public int cap(PlayerData d, Nghe n) { return d.getExtraInt("tt_" + n.id + "_lv", 0); }
    private int cap(Player p, Nghe n) { return cap(data(p), n); }
    private int expMoiCap() { return Math.max(1, plugin.getConfig().getInt("thanh-thao.exp-moi-cap", 100)); }
    private int capToiDa() { return plugin.getConfig().getInt("thanh-thao.cap-toi-da", 100); }
    private int diemDotPha() { return plugin.getConfig().getInt("thanh-thao.diem-pham-nhan-dot-pha", 100); }

    public void themExp(Player p, Nghe n, int amount) {
        if (amount <= 0 || p.getGameMode() == GameMode.CREATIVE) return;
        PlayerData d = data(p);
        int lv = cap(d, n);
        if (lv >= capToiDa()) return;
        int exp = d.getExtraInt("tt_" + n.id + "_exp", 0) + amount;
        while (exp >= expMoiCap() && lv < capToiDa()) {
            exp -= expMoiCap();
            datCap(p, n, ++lv);
        }
        d.setExtraInt("tt_" + n.id + "_exp", lv >= capToiDa() ? 0 : exp);
        p.sendActionBar("§a" + n.ten + " §7cấp §f" + lv + " §8| §e" + (lv >= capToiDa() ? "TỐI ĐA" : exp + "/" + expMoiCap()));
    }

    /** Đặt cấp (dùng khi lên cấp và lệnh test). Mỗi cấp cộng thêm 1-3% máu ngẫu nhiên. */
    private void datCap(Player p, Nghe n, int lvMoi) {
        PlayerData d = data(p);
        int cu = cap(d, n);
        double hp = d.getExtraDouble("tt_" + n.id + "_hp", 0);
        if (lvMoi < cu) { hp = 0; cu = 0; }
        double min = plugin.getConfig().getDouble("thanh-thao.mau-moi-cap-min", 1);
        double max = plugin.getConfig().getDouble("thanh-thao.mau-moi-cap-max", 3);
        for (int i = cu; i < lvMoi; i++) hp += min + ThreadLocalRandom.current().nextDouble() * Math.max(0, max - min);
        d.setExtraInt("tt_" + n.id + "_lv", lvMoi);
        d.setExtraDouble("tt_" + n.id + "_hp", hp);
        p.sendMessage(plugin.prefix() + "§a" + n.ten + " lên cấp §f" + lvMoi + "§a! (+1 điểm thành thạo, tổng " + tong(d) + "/" + diemDotPha() + ")");
        for (int i = 0; i < Nghe.MOC.length; i++) {
            if (cu < Nghe.MOC[i] && lvMoi >= Nghe.MOC[i]) {
                p.sendMessage("§6✦ Mở kỹ năng: §e" + n.kyNang[i]);
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
        }
        kiemTraNhapDao(p);
    }

    /** Tổng cấp của cả 5 nghề, ví dụ Đốn Gỗ 20 + Săn Quái 27 = 47. */
    public int tong(PlayerData d) {
        int tong = 0;
        for (Nghe n : Nghe.values()) tong += cap(d, n);
        return tong;
    }

    private void kiemTraNhapDao(Player p) {
        PlayerData d = data(p);
        if (!d.isPhamNhan() || tong(d) < diemDotPha()) return;
        d.setPhamNhan(false);
        d.setRank(1);
        plugin.getCombatListener().updatePlayerStats(p, d);
        plugin.getBreakthroughManager().syncLuckPerms(p, d);
        p.sendTitle("§b§lNHẬP ĐẠO", "§fPhàm Nhân → " + d.getRealmDisplay(), 10, 80, 20);
        Bukkit.broadcastMessage(plugin.prefix() + "§e" + p.getName() + " §ađã đủ " + diemDotPha() + " điểm thành thạo, thoát khỏi phàm thai!");
    }

    /** Người đã đủ tổng điểm từ trước bản cập nhật được nhập đạo khi vào server. */
    @EventHandler
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) kiemTraNhapDao(p); }, 60L);
    }

    // ================= BUFF KHI CẦM DỤNG CỤ =================

    private void capNhatBuff(Player p) {
        Nghe n = Nghe.theoDungCu(p.getInventory().getItemInMainHand().getType());
        AttributeInstance attr = p.getAttribute(Compat.MAX_HEALTH);
        if (attr == null) return;
        double muon = n == null ? 0 : data(p).getExtraDouble("tt_" + n.id + "_hp", 0) / 100.0;
        AttributeModifier cu = null;
        for (AttributeModifier m : attr.getModifiers()) if (hpKey.equals(m.getKey())) cu = m;
        if (cu == null ? muon > 0 : Math.abs(cu.getAmount() - muon) > 1e-6) {
            if (cu != null) attr.removeModifier(cu);
            if (muon > 0) attr.addTransientModifier(new AttributeModifier(hpKey, muon,
                    AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
            if (p.getHealth() > attr.getValue()) p.setHealth(attr.getValue());
        }
        if (n == Nghe.DON_GO && cap(p, n) >= 30) hieuUng(p, "haste", 1, 40);
        if (n == Nghe.KHAI_KHOANG && cap(p, n) >= 30) {
            hieuUng(p, "haste", 1, 40);
            hieuUng(p, "night_vision", 0, 260);
        }
    }

    private void hieuUng(Player p, String id, int amp, int ticks) {
        PotionEffectType t = Registry.EFFECT.get(NamespacedKey.minecraft(id));
        if (t != null) p.addPotionEffect(new PotionEffect(t, ticks, amp, true, false));
    }

    // ================= KỸ NĂNG CHỦ ĐỘNG =================

    private boolean dangBat(Player p, Nghe n) {
        return hieuLuc.getOrDefault(p.getUniqueId() + n.id, 0L) > System.currentTimeMillis();
    }

    private boolean kichHoat(Player p, Nghe n, int giay, int hoi) {
        String k = p.getUniqueId() + n.id;
        long now = System.currentTimeMillis();
        long cho = hoiChieu.getOrDefault(k, 0L) - now;
        if (cho > 0) { p.sendActionBar("§cHồi chiêu " + (cho / 1000 + 1) + "s"); return false; }
        hieuLuc.put(k, now + giay * 1000L);
        hoiChieu.put(k, now + hoi * 1000L);
        p.sendActionBar("§6✦ " + n.ten + " kích hoạt!");
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.6f);
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (e.getHand() != EquipmentSlot.HAND || !p.isSneaking()) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getClickedBlock() != null && e.getClickedBlock().getType() == Material.CRAFTING_TABLE && cap(p, Nghe.CHE_TAO) >= 50) {
            ItemStack it = p.getInventory().getItemInMainHand();
            if (it.getItemMeta() instanceof Damageable dm && dm.getDamage() > 0) {
                e.setCancelled(true);
                if (!kichHoat(p, Nghe.CHE_TAO, 1, 300)) return;
                dm.setDamage(Math.max(0, dm.getDamage() - (int) (it.getType().getMaxDurability() * 0.3)));
                it.setItemMeta((ItemMeta) dm);
            }
            return;
        }
        Nghe n = Nghe.theoDungCu(p.getInventory().getItemInMainHand().getType());
        if (n == null) return;
        int lv = cap(p, n);
        if (n == Nghe.DON_GO && lv >= 10) kichHoat(p, n, lv >= 100 ? 15 : 3, 30);
        if (n == Nghe.KHAI_KHOANG && lv >= 10) kichHoat(p, n, lv >= 100 ? 10 : 3, 30);
        if (n == Nghe.TRONG_TROT && lv >= 50 && kichHoat(p, n, 1, 60)) {
            Block c = p.getLocation().getBlock();
            for (int x = -4; x <= 4; x++) for (int y = -1; y <= 1; y++) for (int z = -4; z <= 4; z++) {
                Block b = c.getRelative(x, y, z);
                if (laCayTrong(b.getType()) && b.getBlockData() instanceof Ageable a) {
                    a.setAge(a.getMaximumAge());
                    b.setBlockData(a);
                }
            }
        }
    }

    // ================= CHỐNG CÀY BLOCK TỰ ĐẶT =================

    private NamespacedKey viTri(Block b) {
        return new NamespacedKey(plugin, "dat_" + (b.getX() & 15) + "_" + b.getY() + "_" + (b.getZ() & 15));
    }
    private boolean tuDat(Block b) { return b.getChunk().getPersistentDataContainer().has(viTri(b), PersistentDataType.BYTE); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Block b = e.getBlockPlaced();
        if (laGo(b.getType()) || laKhoang(b.getType()))
            b.getChunk().getPersistentDataContainer().set(viTri(b), PersistentDataType.BYTE, (byte) 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonDay(BlockPistonExtendEvent e) { danhDau(e.getBlocks(), e.getDirection()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonKeo(BlockPistonRetractEvent e) { danhDau(e.getBlocks(), e.getDirection()); }

    /** Gỗ/đá bị piston đẩy cũng coi như tự đặt. */
    private void danhDau(List<Block> blocks, BlockFace huong) {
        for (Block b : blocks) {
            if (!laGo(b.getType()) && !laKhoang(b.getType())) continue;
            Block moi = b.getRelative(huong);
            moi.getChunk().getPersistentDataContainer().set(viTri(moi), PersistentDataType.BYTE, (byte) 1);
        }
    }

    // ================= ĐỐN GỖ / KHAI KHOÁNG / TRỒNG TRỌT =================

    private static boolean laGo(Material m) {
        String s = m.name();
        return (s.endsWith("_LOG") || s.endsWith("_STEM") && (s.startsWith("CRIMSON") || s.startsWith("WARPED")))
                && !s.startsWith("STRIPPED");
    }
    private static boolean laKhoang(Material m) {
        String s = m.name();
        return s.endsWith("_ORE") || m == Material.ANCIENT_DEBRIS || Set.of("STONE", "DEEPSLATE", "GRANITE",
                "DIORITE", "ANDESITE", "TUFF", "NETHERRACK", "BASALT", "BLACKSTONE", "END_STONE").contains(s);
    }
    private static boolean laCayTrong(Material m) {
        return m == Material.WHEAT || m == Material.CARROTS || m == Material.POTATOES
                || m == Material.BEETROOTS || m == Material.NETHER_WART;
    }
    private static boolean chin(Block b) {
        return laCayTrong(b.getType()) && b.getBlockData() instanceof Ageable a && a.getAge() == a.getMaximumAge();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        Block b = e.getBlock();
        Material type = b.getType();
        boolean datTay = tuDat(b);
        if (datTay) b.getChunk().getPersistentDataContainer().remove(viTri(b));
        if (p.getGameMode() == GameMode.CREATIVE) return;

        Material tool = p.getInventory().getItemInMainHand().getType();
        Nghe n;
        if (laGo(type) && !datTay) n = Nghe.DON_GO;
        else if (laKhoang(type) && !datTay && Nghe.KHAI_KHOANG.dungCu(tool)) n = Nghe.KHAI_KHOANG;
        else if (chin(b)) n = Nghe.TRONG_TROT;
        else return;

        themExp(p, n, 1);
        int lv = cap(p, n);
        roiHiem(p, n, lv, b.getLocation());
        choDrop.put(b, n);
        Bukkit.getScheduler().runTask(plugin, () -> choDrop.remove(b));

        if (n == Nghe.TRONG_TROT && lv >= 10) trongLai(p, b, type);
        if (n == Nghe.DON_GO && lv >= 50) trongMam(b, type);
        if (dangLan.contains(p.getUniqueId())) return;

        List<Block> them = new ArrayList<>();
        if (n == Nghe.DON_GO && n.dungCu(tool) && lv >= 10 && dangBat(p, n)) {
            them = timLienKe(b, type, 128, true);
        } else if (n == Nghe.KHAI_KHOANG && lv >= 10 && dangBat(p, n)) {
            if (lv >= 100) {
                for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                    Block r = b.getRelative(x, y, z);
                    if (!r.equals(b) && laKhoang(r.getType()) && !tuDat(r)) them.add(r);
                }
            } else if (type.name().endsWith("_ORE")) them = timLienKe(b, type, 32, false);
        } else if (n == Nghe.TRONG_TROT && n.dungCu(tool) && lv >= 30) {
            int r = lv >= 100 ? 2 : 1;
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                Block o = b.getRelative(x, 0, z);
                if (!o.equals(b) && chin(o)) them.add(o);
            }
        }
        if (them.isEmpty()) return;
        List<Block> list = them;
        Bukkit.getScheduler().runTask(plugin, () -> {
            dangLan.add(p.getUniqueId());
            try {
                // breakBlock chạy đủ event nên WorldGuard/claim vẫn chặn được, dụng cụ vẫn mòn.
                for (Block o : list) {
                    if (!p.isOnline() || p.getInventory().getItemInMainHand().getType() != tool) break;
                    p.breakBlock(o);
                }
            } finally { dangLan.remove(p.getUniqueId()); }
        });
    }

    /** Gom block cùng loại liền nhau. Với cây: phải có lá tự nhiên, tránh phá nhà gỗ. */
    private List<Block> timLienKe(Block goc, Material type, int toiDa, boolean canLa) {
        List<Block> kq = new ArrayList<>();
        Set<Block> daXem = new HashSet<>(Set.of(goc));
        Deque<Block> q = new ArrayDeque<>(Set.of(goc));
        boolean coLa = false;
        while (!q.isEmpty() && kq.size() < toiDa) {
            Block c = q.poll();
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                Block r = c.getRelative(x, y, z);
                if (r.getBlockData() instanceof org.bukkit.block.data.type.Leaves l && !l.isPersistent()) coLa = true;
                if (r.getType().name().endsWith("_WART_BLOCK")) coLa = true;
                if (r.getType() == type && !tuDat(r) && daXem.add(r)) { q.add(r); kq.add(r); }
            }
        }
        return canLa && !coLa ? new ArrayList<>() : kq;
    }

    private void trongLai(Player p, Block b, Material crop) {
        Material hat = switch (crop) {
            case WHEAT -> Material.WHEAT_SEEDS;
            case CARROTS -> Material.CARROT;
            case POTATOES -> Material.POTATO;
            case BEETROOTS -> Material.BEETROOT_SEEDS;
            default -> Material.NETHER_WART;
        };
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (b.getType().isAir() && p.getInventory().removeItem(new ItemStack(hat)).isEmpty()) b.setType(crop);
        }, 30L);
    }

    private void trongMam(Block b, Material log) {
        Material dat = b.getRelative(BlockFace.DOWN).getType();
        if (dat != Material.DIRT && dat != Material.GRASS_BLOCK && dat != Material.PODZOL) return;
        String ten = log.name().replace("_LOG", "");
        Material mam = Material.getMaterial(ten.equals("MANGROVE") ? "MANGROVE_PROPAGULE" : ten + "_SAPLING");
        if (mam == null) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (b.getType().isAir()) b.setType(mam); }, 5L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent e) {
        Nghe n = choDrop.remove(e.getBlock());
        if (n == null) return;
        int lv = cap(e.getPlayer(), n);
        boolean x2 = lv >= 100 && (n == Nghe.TRONG_TROT || n == Nghe.DON_GO && dangBat(e.getPlayer(), n));
        for (Item item : e.getItems()) {
            ItemStack it = item.getItemStack();
            if (n == Nghe.KHAI_KHOANG && lv >= 50) {
                Material nung = switch (it.getType()) {
                    case RAW_IRON -> Material.IRON_INGOT;
                    case RAW_GOLD -> Material.GOLD_INGOT;
                    case RAW_COPPER -> Material.COPPER_INGOT;
                    default -> null;
                };
                if (nung != null) it = new ItemStack(nung, it.getAmount());
            }
            if (x2) it.setAmount(Math.min(it.getMaxStackSize(), it.getAmount() * 2));
            item.setItemStack(it);
        }
    }

    /** Tỉ lệ đồ hiếm = gốc x (1 + 10% x cấp). */
    private void roiHiem(Player p, Nghe n, int lv, Location loc) {
        double goc = plugin.getConfig().getDouble("thanh-thao.ti-le-do-hiem", 0.01);
        double mayMan = plugin.getConfig().getDouble("thanh-thao.may-man-moi-cap", 0.10);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (r.nextDouble() >= goc * (1 + mayMan * lv)) return;
        Material[] ds = switch (n) {
            case DON_GO -> new Material[]{Material.APPLE, Material.GOLDEN_APPLE, Material.HONEYCOMB};
            case KHAI_KHOANG -> new Material[]{Material.AMETHYST_SHARD, Material.EMERALD, Material.DIAMOND};
            case TRONG_TROT -> new Material[]{Material.GOLDEN_CARROT, Material.GLISTERING_MELON_SLICE, Material.TORCHFLOWER_SEEDS};
            case SAN_QUAI -> new Material[]{Material.ENDER_PEARL, Material.EMERALD, Material.GOLDEN_APPLE};
            case CHE_TAO -> new Material[]{Material.EXPERIENCE_BOTTLE, Material.EMERALD};
        };
        Material m = ds[r.nextInt(ds.length)];
        loc.getWorld().dropItemNaturally(loc, new ItemStack(m));
        p.sendMessage(plugin.prefix() + "§d✦ May mắn! Rơi ra vật phẩm hiếm.");
    }

    // ================= SĂN QUÁI =================

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (e.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER)
            e.getEntity().getPersistentDataContainer().set(spawnerKey, PersistentDataType.BYTE, (byte) 1);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity target)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || dangLan.contains(p.getUniqueId())
                || com.tutien.an.SealManager.isDealing()) return;
        Nghe n = Nghe.theoDungCu(p.getInventory().getItemInMainHand().getType());
        if (n == null) return;
        int lv = cap(p, n);
        double dmg = e.getDamage() * (1 + lv * plugin.getConfig().getDouble("thanh-thao.cong-moi-cap", 0.01));
        if (n == Nghe.SAN_QUAI) {
            if (lv >= 30 && ThreadLocalRandom.current().nextDouble() < 0.20) dmg *= 1.5;
            AttributeInstance max = target.getAttribute(Compat.MAX_HEALTH);
            if (lv >= 100 && target instanceof Monster && !(target instanceof Boss) && !(target instanceof Warden)
                    && target.getCustomName() == null && max != null && target.getHealth() < max.getValue() * 0.2)
                dmg = Math.max(dmg, target.getHealth() * 10);
            AttributeInstance mine = p.getAttribute(Compat.MAX_HEALTH);
            if (lv >= 10 && mine != null) p.setHealth(Math.min(mine.getValue(), p.getHealth() + Math.min(dmg, target.getHealth()) * 0.05));
            if (lv >= 50) {
                double lan = dmg * 0.4;
                dangLan.add(p.getUniqueId());
                try {
                    for (Entity o : target.getNearbyEntities(3, 1.5, 3))
                        if (o instanceof Monster m && !o.equals(target)) m.damage(lan, p);
                } finally { dangLan.remove(p.getUniqueId()); }
            }
        }
        e.setDamage(dmg);
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        Player p = e.getEntity().getKiller();
        if (p == null || !(e.getEntity() instanceof Enemy)) return;
        if (e.getEntity().getPersistentDataContainer().has(spawnerKey, PersistentDataType.BYTE)) return;
        themExp(p, Nghe.SAN_QUAI, 1);
        roiHiem(p, Nghe.SAN_QUAI, cap(p, Nghe.SAN_QUAI), e.getEntity().getLocation());
    }

    // ================= CHẾ TẠO =================

    /** Bỏ qua đồ ghép qua ghép lại được (thỏi <-> khối...) để không cày vô hạn. */
    private static boolean doHoanNguoc(Material m) {
        String s = m.name();
        return s.endsWith("_INGOT") || s.endsWith("_NUGGET") || s.startsWith("RAW_")
                || s.endsWith("_BLOCK") || Set.of("DIAMOND", "EMERALD", "REDSTONE", "LAPIS_LAZULI", "COAL",
                "WHEAT", "SLIME_BALL", "BONE_MEAL", "DRIED_KELP").contains(s);
    }

    private static int dem(Player p, Material m) {
        int c = 0;
        for (ItemStack i : p.getInventory().getStorageContents()) if (i != null && i.getType() == m) c += i.getAmount();
        ItemStack cur = p.getItemOnCursor();
        return cur.getType() == m ? c + cur.getAmount() : c;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCraft(CraftItemEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        ItemStack kq = e.getRecipe().getResult();
        Material m = kq.getType();
        if (doHoanNguoc(m)) return;
        int lv = cap(p, Nghe.CHE_TAO);
        ItemStack hienTai = e.getCurrentItem();
        if (lv >= 100 && m.getMaxDurability() > 0 && hienTai != null) {
            ItemStack moi = hienTai.clone();
            Enchantment unb = Registry.ENCHANTMENT.get(NamespacedKey.minecraft("unbreaking"));
            if (unb != null) moi.addUnsafeEnchantment(unb, 3);
            e.setCurrentItem(moi);
        }
        int truoc = dem(p, m);
        // Đợi 1 tick để đếm đúng số thật sự chế được (shift-click, click lỗi...).
        Bukkit.getScheduler().runTask(plugin, () -> {
            int lan = (dem(p, m) - truoc) / Math.max(1, kq.getAmount());
            if (lan <= 0) return;
            themExp(p, Nghe.CHE_TAO, lan);
            for (int i = 0; i < lan; i++) {
                roiHiem(p, Nghe.CHE_TAO, lv, p.getLocation());
                if (lv >= 10 && ThreadLocalRandom.current().nextDouble() < 0.10)
                    p.getWorld().dropItemNaturally(p.getLocation(), new ItemStack(m));
            }
            if (lv >= 30) p.giveExp(lan * 2);
        });
    }

    // ================= LỆNH =================

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (a.length >= 3 && a[0].equalsIgnoreCase("set")) {
            if (!s.hasPermission("tutien.admin")) { s.sendMessage("§cKhông đủ quyền!"); return true; }
            Nghe n = Nghe.theoId(a[1]);
            Player t = a.length > 3 ? Bukkit.getPlayerExact(a[3]) : s instanceof Player sp ? sp : null;
            int lv;
            try { lv = Integer.parseInt(a[2]); } catch (NumberFormatException ex) { lv = -1; }
            if (n == null || t == null || lv < 0 || lv > capToiDa()) {
                s.sendMessage("§c/thanhthao set <dongo|khoang|trong|sanquai|chetao> <0-" + capToiDa() + "> [người chơi]");
                return true;
            }
            datCap(t, n, lv);
            data(t).setExtraInt("tt_" + n.id + "_exp", 0);
            return true;
        }
        if (!(s instanceof Player p)) return true;
        PlayerData d = data(p);
        kiemTraNhapDao(p);
        p.sendMessage("§6§l== Thành Thạo == §7Cảnh giới: " + d.getRealmDisplay());
        p.sendMessage("§eTổng thành thạo: §f" + tong(d) + "/" + diemDotPha());
        for (Nghe n : Nghe.values()) {
            int lv = cap(d, n);
            p.sendMessage("§a" + n.ten + " §fcấp " + lv + " §7(" + d.getExtraInt("tt_" + n.id + "_exp", 0) + "/" + expMoiCap() + ")");
            for (int i = 0; i < Nghe.MOC.length; i++)
                if (lv >= Nghe.MOC[i]) p.sendMessage("  §e✦ " + n.kyNang[i]);
        }
        if (d.isPhamNhan()) p.sendMessage("§7Cần tổng §f" + diemDotPha() + " §7điểm (cộng cả 5 nghề) để nhập đạo.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] a) {
        if (a.length == 1) return List.of("set");
        if (a.length == 2) return Arrays.stream(Nghe.values()).map(n -> n.id).toList();
        if (a.length == 3) return List.of("10", "30", "50", "100");
        return null;
    }
}
