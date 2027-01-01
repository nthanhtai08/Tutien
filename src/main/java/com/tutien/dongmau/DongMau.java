package com.tutien.dongmau;

import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.util.Vector;
import org.bukkit.FluidCollisionMode;
import com.tutien.TuTienPlugin;
import com.tutien.compat.Compat;
import com.tutien.data.PlayerData;
import org.bukkit.*;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/** Huyết mạch (dòng máu), hệ độc lập với tu tiên. Hiện có: Băng Giá. */
public class DongMau implements Listener, org.bukkit.command.TabExecutor {
    private static final String BLOODLINE_ID = "bang";

    private static final class Menu implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private static final String[] TEN = {"Nhát Chém Lạnh Giá", "Đóng Băng Khung Hình", "Thương Băng", "Sự Tuyệt Vọng Của Băng Giá", "Băng Tiễn"};
    private static final int[] HOI = {8, 30, 12, 45, 5};
    private static final int[] BAT_TU_GIAY = {5, 8, 11, 15};
    private static final int[] MO_KHOA_SU_DUNG = {0, 0, 50, 100, 150, 0};
    private static final String[] MO_TA = {
            "Triệu hồi cự kiếm băng quét một đường: sát thương, làm chậm và lạnh giá.",
            "Đóng băng mọi thứ trong 10 ô, chỉ bạn đi được. Kéo dài 5-8 giây.",
            "Ngưng tụ thương băng, bấm đánh để phóng: ghim địch, mưa thương đâm quanh.",
            "Bão tuyết mù mịt bán kính 15 ô trong 5 giây, thương băng đâm liên tục.",
            "Phóng thương băng phát nổ: hất văng, đóng băng và làm yếu kẻ địch."
    };
    private static final String[][] DANG_TIEN_HOA = {
            {"Nhát Chém Lạnh Giá", "Nhát Chém Lạnh Giá II", "Nhát Chém Lạnh Giá III", "Nhát Chém Lạnh Giá IV"},
            {"Đóng Băng Khung Hình", "Đóng Băng Khung Hình II", "Đóng Băng Khung Hình III", "Đóng Băng Khung Hình IV"},
            {"Thương Băng", "Thương Băng II", "Thương Băng III", "Thương Băng IV"},
            {"Tuyệt Vọng Băng Giá", "Tuyệt Vọng Băng Giá II", "Tuyệt Vọng Băng Giá III", "Tuyệt Vọng Băng Giá IV"},
            {"Băng Tiễn", "Băng Liên Tiễn", "Hàn Nguyệt Tiễn", "Vĩnh Đông Tiễn"}
    };
    private static final Material[] ITEM_BANG = {Material.PRISMARINE_SHARD, Material.CLOCK,
            Material.PRISMARINE_CRYSTALS, Material.SUGAR};
    private static final int MAX_THONG_THAO = 300;
    private static final double[] SAT_THUONG = {12, 0, 14, 4, 6};

    private final TuTienPlugin plugin;
    private final NamespacedKey key;
    private final NamespacedKey skillItemKey;
    private final NamespacedKey skillBloodlineKey;
    private final NamespacedKey unlockedSkillsKey;
    private final NamespacedKey totalSkillUsesKey;
    private final Map<String, Long> hoiChieu = new HashMap<>();
    private final Map<UUID, Long> giap = new HashMap<>();
    private boolean dangDanh, trung;
    private final KyBangHa kyBangHa;
    private final LuyenMau luyenMau;
    private final Adrenaline adrenaline;
    private final BangChieu bangChieu;
    private final KhongGian khongGian;

    public DongMau(TuTienPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "dongmau");
        this.skillItemKey = new NamespacedKey(plugin, "dongmau_skill_item");
        this.skillBloodlineKey = new NamespacedKey(plugin, "dongmau_skill_bloodline");
        this.unlockedSkillsKey = new NamespacedKey(plugin, "dongmau_unlocked_skills");
        this.totalSkillUsesKey = new NamespacedKey(plugin, "dongmau_bang_total_uses");
        this.kyBangHa = new KyBangHa(plugin);
        Bukkit.getPluginManager().registerEvents(kyBangHa, plugin);
        this.luyenMau = new LuyenMau(plugin, this);
        Bukkit.getPluginManager().registerEvents(luyenMau, plugin);
        this.adrenaline = new Adrenaline(plugin);
        adrenaline.ganLuyenMau(luyenMau);
        Bukkit.getPluginManager().registerEvents(adrenaline, plugin);
        Bukkit.getPluginManager().registerEvents(new NguyenTo(plugin), plugin);
        this.bangChieu = new BangChieu(plugin, (p, t, st, chieu, form) -> {
            t.setNoDamageTicks(0);
            danhChieu(p, t, chieu, st, 1, 3, form);
        });
        Bukkit.getPluginManager().registerEvents(bangChieu, plugin);
        this.khongGian = new KhongGian(plugin, luyenMau);
        Bukkit.getPluginManager().registerEvents(khongGian, plugin);
    }

    private boolean coBang(Player p) {
        boolean awakened = "bang".equals(p.getPersistentDataContainer().get(key, PersistentDataType.STRING));
        PlayerData d = plugin.getDataManager().get(p);
        if (d != null && d.getExtraBool("dm_bang", false)) awakened = true;
        if (awakened) dongBoTrangThai(p);
        return awakened;
    }

    private void dongBoTrangThai(Player p) {
        p.getPersistentDataContainer().set(key, PersistentDataType.STRING, "bang");
        PlayerData d = plugin.getDataManager().get(p);
        if (d == null) return;
        d.setExtraBool("dm_bang", true);
        if (d.getExtraInt("dm_cap", 0) < 1) d.setExtraInt("dm_cap", 1);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        if ("bang".equals(e.getPlayer().getPersistentDataContainer().get(key, PersistentDataType.STRING))) {
            dongBoTrangThai(e.getPlayer());
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (cmd.getName().equalsIgnoreCase("dongmauadmin")) return lenhAdmin(sender, args);
        if (!(sender instanceof Player p)) { sender.sendMessage("Chỉ dùng trong game."); return true; }
        if (cmd.getName().equalsIgnoreCase("catbohuyetmach")) {
            catBo(p, args);
            return true;
        }
        if (cmd.getName().equalsIgnoreCase("menudongmau")) {
            if (khongGian.co(p)) khongGian.moMenu(p);
            else if (adrenaline.co(p) && !coBang(p)) adrenaline.moMenu(p);
            else moMenu(p);
            return true;
        }
        if (khongGian.co(p)) { p.sendMessage("§cBạn đã mang dòng máu Không Gian. Xem /menudongmau"); return true; }
        if (adrenaline.co(p)) { p.sendMessage("§cBạn đã mang dòng máu Adrenaline. Xem /menudongmau"); return true; }
        if (coBang(p)) { p.sendMessage("§cBạn đã thức tỉnh huyết mạch rồi. Xem /menudongmau"); return true; }
        if (args.length > 0 && args[0].equalsIgnoreCase(Adrenaline.ID)) adrenaline.thucTinh(p);
        else if (args.length > 0 && args[0].equalsIgnoreCase(BLOODLINE_ID)) thucTinhBang(p);
        else if (args.length > 0 && args[0].equalsIgnoreCase(KhongGian.ID)) khongGian.thucTinh(p);
        else moChonMau(p);
        return true;
    }

    /** Cắt bỏ huyết mạch: mất toàn bộ tiến trình, đồ dòng máu và phải chết. */
    private void catBo(Player p, String[] args) {
        if (!adrenaline.co(p) && !khongGian.co(p) && !coBang(p)) {
            p.sendMessage("§cBạn chưa có huyết mạch nào.");
            return;
        }
        if (args.length < 1 || !args[0].equalsIgnoreCase("xacnhan")) {
            p.sendMessage("§4§lCẢNH BÁO: §cBạn sẽ CHẾT và MẤT HẾT tiến trình, đồ huyết mạch.");
            p.sendMessage("§eGõ §f/catbohuyetmach xacnhan §eđể tiếp tục.");
            return;
        }
        xoaDongMau(p);
        p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1, 0), 200, 0.5, 1, 0.5, 0,
                new Particle.DustOptions(Color.fromRGB(150, 0, 0), 2f));
        p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 2f, 0.5f);
        p.setHealth(0);
        p.sendMessage("§7Huyết mạch đã bị cắt bỏ. Thức tỉnh lại: §f/thuctinhdongmau");
    }

    private static final class ChonMau implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    private void moChonMau(Player p) {
        ChonMau m = new ChonMau();
        m.inv = Bukkit.createInventory(m, 27, "§8Chọn huyết mạch");
        luaChon(m.inv, 11, 920001, "§b§lBăng Giá",
                "§74 chiêu băng, mở dần theo lượt dùng.", "§7Luyện thêm sát thương bằng khối băng.");
        luaChon(m.inv, 15, 920030, "§c§lAdrenaline",
                "§74 chiêu chủ động, 4 bị động.", "§7Thức tỉnh, Hắc Thiểm, cận chiến cuồng bạo.");
        luaChon(m.inv, 13, 0, "§5§lChi Phối Không Gian",
                "§74 chiêu không gian, 4 bị động.", "§7Vô Hạn, Nhát Cắt Thế Giới, Bàn Tay.");
        m.inv.getItem(13).setType(Material.NETHER_STAR);
        p.openInventory(m.inv);
    }

    private void luaChon(Inventory inv, int o, int model, String ten, String... mota) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(ten);
        List<String> lore = new ArrayList<>(List.of(mota));
        lore.add("§eBấm để thức tỉnh. Mỗi người một dòng máu.");
        meta.setLore(lore);
        meta.setCustomModelData(model);
        it.setItemMeta(meta);
        inv.setItem(o, it);
    }

    @EventHandler
    public void onChonMau(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof ChonMau)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || (e.getRawSlot() != 11 && e.getRawSlot() != 13 && e.getRawSlot() != 15)) return;
        p.closeInventory();
        if (adrenaline.co(p) || khongGian.co(p) || coBang(p)) return; // đã thức tỉnh rồi
        if (e.getRawSlot() == 11) thucTinhBang(p);
        else if (e.getRawSlot() == 13) khongGian.thucTinh(p);
        else adrenaline.thucTinh(p);
    }

    @EventHandler
    public void onKeoChonMau(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof ChonMau) e.setCancelled(true);
    }

    private void thucTinhBang(Player p) {
        p.getPersistentDataContainer().set(key, PersistentDataType.STRING, "bang");
        dongBoTrangThai(p);
        PlayerData d = plugin.getDataManager().get(p);
        if (d != null) {
            d.setExtraInt("dm_cap", 1);
            d.setExtraInt("dm_exp", 0);
        }
        p.sendTitle("§b§lHUYẾT MẠCH BĂNG GIÁ", "§fMáu trong người bạn lạnh đi...", 10, 70, 20);
        p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 150, 0.8, 1, 0.8, 0.05);
        p.playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        BangVfx.thucTinh(plugin, p);
        p.sendMessage("§bDùng chiêu: §fcầm ô 1-5, giữ Shift + bấm F. Xem kỹ năng: §f/menudongmau");
    }

    private static final List<String> LENH_ADMIN =
            List.of("thuctinh", "max", "set", "cap", "hoichieu", "item", "xem", "reset");

    private boolean lenhAdmin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("tutien.admin")) {
            sender.sendMessage("§cBạn không có quyền dùng lệnh này.");
            return true;
        }
        String lenh = args.length > 0 ? args[0].toLowerCase() : "";
        int can = lenh.equals("set") ? 4 : lenh.equals("cap") ? 3 : 2;
        if (!LENH_ADMIN.contains(lenh) || args.length != can) return huongDan(sender);
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage("§cKhông tìm thấy người chơi đang online: " + args[1]);
            return true;
        }
        if (adrenaline.co(target) && !lenh.equals("reset") && !lenh.equals("thuctinh") && !lenh.equals("cap")) {
            Integer c = args.length > 2 ? soHoacNull(args[2]) : null;
            Integer d2 = args.length > 3 ? soHoacNull(args[3]) : null;
            return adrenaline.admin(sender, target, lenh, c, d2) || huongDan(sender);
        }
        if (khongGian.co(target) && !lenh.equals("reset")) {
            sender.sendMessage("§d" + target.getName() + " mang dòng máu Không Gian (admin chỉ hỗ trợ reset).");
            return true;
        }
        if (lenh.equals("xem")) {
            sender.sendMessage("§b" + target.getName() + (coBang(target) ? ": Băng Giá" : adrenaline.co(target) ? ": Adrenaline" : ": chưa thức tỉnh"));
            for (int i = 0; i < TEN.length; i++)
                sender.sendMessage("§7" + (i + 1) + ". " + TEN[i] + ": §f" + thongThao(target, i) + "/" + MAX_THONG_THAO);
            return true;
        }
        if (lenh.equals("reset")) {
            xoaDongMau(target);
            sender.sendMessage("§aĐã xóa dòng máu của " + target.getName() + ".");
            return true;
        }
        var pdc = target.getPersistentDataContainer();
        PlayerData d = plugin.getDataManager().get(target);
        Integer so1 = args.length > 2 ? soHoacNull(args[2]) : null;
        Integer so2 = args.length > 3 ? soHoacNull(args[3]) : null;
        if (lenh.equals("set") && (so1 == null || so1 < 1 || so1 > TEN.length
                || so2 == null || so2 < 0 || so2 > MAX_THONG_THAO)) return huongDan(sender);
        if (lenh.equals("cap") && (so1 == null || so1 < 1 || so1 > 10)) return huongDan(sender);

        if (adrenaline.co(target) || khongGian.co(target)) xoaDongMau(target);
        dongBoTrangThai(target); // mọi lệnh còn lại đều thức tỉnh trước
        switch (lenh) {
            case "max" -> {
                if (d != null) {
                    d.setExtraInt("dm_cap", 10);
                    d.setExtraInt("dm_exp", 0);
                }
                pdc.set(totalUsesKey(BLOODLINE_ID), PersistentDataType.INTEGER, 150);
                pdc.set(unlockedKey(BLOODLINE_ID), PersistentDataType.INTEGER, 0b11111);
                for (int i = 0; i < TEN.length; i++)
                    pdc.set(masteryKey(BLOODLINE_ID, i), PersistentDataType.INTEGER, MAX_THONG_THAO);
            }
            case "set" -> {
                int skill = so1 - 1;
                pdc.set(unlockedKey(BLOODLINE_ID), PersistentDataType.INTEGER, unlockedSkillMask(target) | (1 << skill));
                pdc.set(masteryKey(BLOODLINE_ID, skill), PersistentDataType.INTEGER, so2);
            }
            case "cap" -> {
                if (d != null) {
                    d.setExtraInt("dm_cap", so1);
                    d.setExtraInt("dm_exp", 0);
                }
            }
            case "hoichieu" -> hoiChieu.keySet().removeIf(k -> k.startsWith(target.getUniqueId().toString()));
            default -> { } // thuctinh, item
        }
        if (restoreSkillItems(target) > 0) target.sendMessage("§eTúi đầy; dọn chỗ rồi mở /menudongmau.");
        sender.sendMessage("§aĐã thực hiện '" + lenh + "' cho " + target.getName() + ".");
        return true;
    }

    private void xoaDongMau(Player p) {
        var pdc = p.getPersistentDataContainer();
        pdc.remove(key);
        pdc.remove(totalUsesKey(BLOODLINE_ID));
        pdc.remove(unlockedKey(BLOODLINE_ID));
        for (int i = 0; i < TEN.length; i++) {
            pdc.remove(masteryKey(BLOODLINE_ID, i));
            pdc.remove(killKey(i));
            pdc.remove(luyenKey(i));
        }
        PlayerData d = plugin.getDataManager().get(p);
        if (d != null) {
            d.setExtraBool("dm_bang", false);
            d.setExtraInt("dm_cap", 0);
            d.setExtraInt("dm_exp", 0);
            d.setExtraInt("dm_chon", 0);
        }
        p.closeInventory();
        luyenMau.dung(p.getUniqueId());
        adrenaline.thuHoi(p);
        adrenaline.xoaTienTrinh(p);
        khongGian.xoa(p);
        kyBangHa.huyPhanXa(p);
        for (Inventory tui : new Inventory[]{p.getInventory(), p.getEnderChest()})
            for (int i = 0; i < tui.getSize(); i++)
                if (laDoDongMau(tui.getItem(i))) tui.setItem(i, null);
        if (laDoDongMau(p.getItemOnCursor())) p.setItemOnCursor(null);
        giap.remove(p.getUniqueId());
    }

    private boolean laDoDongMau(ItemStack i) {
        return getSkillItemIndex(i) != null || luyenMau.laCongCu(i) || adrenaline.laChieu(i)
                || (i != null && i.hasItemMeta() && i.getItemMeta().getPersistentDataContainer()
                .has(new NamespacedKey(plugin, "bang_tam"), PersistentDataType.BYTE));
    }

    private boolean huongDan(CommandSender s) {
        s.sendMessage("§e/dongmauadmin <thuctinh|max|hoichieu|item|xem|reset> <người chơi>");
        s.sendMessage("§e/dongmauadmin set <người chơi> <chiêu 1-5> <0-300>");
        s.sendMessage("§e/dongmauadmin cap <người chơi> <1-10>");
        return true;
    }

    private static Integer soHoacNull(String s) {
        try {
            return Integer.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (cmd.getName().equalsIgnoreCase("thuctinhdongmau") && args.length == 1)
            return java.util.stream.Stream.of(BLOODLINE_ID, Adrenaline.ID, KhongGian.ID)
                    .filter(x -> x.startsWith(args[0].toLowerCase())).toList();
        if (!cmd.getName().equalsIgnoreCase("dongmauadmin") || !sender.hasPermission("tutien.admin")) return List.of();
        List<String> goiY = switch (args.length) {
            case 1 -> LENH_ADMIN;
            case 2 -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
            case 3 -> args[0].equalsIgnoreCase("set") ? List.of("1", "2", "3", "4", "5")
                    : args[0].equalsIgnoreCase("cap") ? List.of("1", "10") : List.of();
            case 4 -> args[0].equalsIgnoreCase("set") ? List.of("0", "100", "200", "300") : List.of();
            default -> List.of();
        };
        String dau = args[args.length - 1].toLowerCase();
        return goiY.stream().filter(x -> x.toLowerCase().startsWith(dau)).toList();
    }

    private void moMenu(Player p) {
        boolean awakened = coBang(p);
        int missing = restoreSkillItems(p);
        if (missing > 0) p.sendMessage("§eThanh đồ đầy, hãy dọn chỗ trống rồi mở lại /menudongmau để nhận kỹ năng còn thiếu.");
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, 27, "§8Huyết Mạch Băng Giá");
        int unlocked = unlockedSkillMask(p);
        Material[] icons = {Material.ICE, Material.SNOWBALL, Material.DIAMOND_CHESTPLATE, Material.BLUE_ICE, Material.SNOWBALL};
        int[] slots = {1, 3, 5, 7, 11};
        for (int skill = 0; skill < TEN.length; skill++) {
            boolean available = (unlocked & (1 << skill)) != 0;
            int uses = thongThao(p, skill);
            int form = dangTienHoa(uses);
            List<String> lore = new ArrayList<>();
            lore.add("§7" + MO_TA[skill]);
            lore.add("§eHồi chiêu: " + HOI[skill] + " giây");
            lore.add(dongSatThuong(p, skill));
            lore.add("§7Dạng: §b" + DANG_TIEN_HOA[skill][form]);
            lore.add(form < 3
                    ? "§7Thông thạo: §e" + uses + "/" + ((form + 1) * 100) + " §7→ tiến hóa"
                    : "§7Thông thạo: §6" + MAX_THONG_THAO + "/" + MAX_THONG_THAO + " §7(tối đa)");
            lore.add(!awakened
                    ? "§cThức tỉnh trước: /thuctinhdongmau"
                    : available
                    ? "§aĐã mở — bấm để nhận vật phẩm"
                    : "§cMở sau " + MO_KHOA_SU_DUNG[skill + 1] + " lượt dùng kỹ năng");
            dat(m, slots[skill], available ? icons[skill] : Material.GRAY_DYE,
                    "§b[" + (skill + 1) + "] " + DANG_TIEN_HOA[skill][form], lore);
            if (available) {
                ItemStack icon = m.inv.getItem(slots[skill]);
                icon.setType(skill == 4 ? Material.PAPER : ITEM_BANG[skill]);
                ItemMeta im = icon.getItemMeta();
                if (skill == 4) im.setCustomModelData(920011);
                icon.setItemMeta(im);
                m.inv.setItem(slots[skill], icon);
            }
        }
        int totalUses = tongLuotDung(p);
        int nextSkill = -1;
        for (int skill = 1; skill < TEN.length; skill++) {
            if ((unlocked & (1 << skill)) == 0) { nextSkill = skill; break; }
        }
        String unlockProgress = nextSkill < 0
                ? "§aĐã mở hết kỹ năng chủ động"
                : "§eKỹ năng kế: " + TEN[nextSkill] + " §7(" + totalUses + "/" + MO_KHOA_SU_DUNG[nextSkill + 1] + ")";
        dat(m, 13, Material.EXPERIENCE_BOTTLE, "§bTiến trình huyết mạch",
                List.of("§7Tổng lượt dùng: §f" + totalUses, unlockProgress,
                        "§7Kỹ năng 2/3/4 mở tại 50/100/150 lượt."));
        String an = awakened ? "§aĐã thức tỉnh" : "§cChưa thức tỉnh: /thuctinhdongmau";
        dat(m, 19, Material.PACKED_ICE, "§3Hàn Thể", "Miễn nhiễm tê cóng, giảm 50% sát thương lửa", "Bị động", an);
        dat(m, 21, Material.PRISMARINE_SHARD, "§3Băng Kích", "Đánh gần có 25% làm chậm và thêm 2 sát thương", "Bị động", an);
        dat(m, 23, Material.HEART_OF_THE_SEA, "§3Băng Tâm", "Máu dưới 30%: hồi phục, kháng, hấp thụ và làm chậm, dựng gai băng (4 sát thương) quanh địch gần; hồi 60s", "Bị động", an);
        dat(m, 25, Material.LEATHER_BOOTS, "§3Tuyết Hành", "Chạy nhanh hơn trên tuyết và băng", "Bị động", an);
        ItemStack congCu = luyenMau.congCu(false);
        m.inv.setItem(15, congCu);
        p.openInventory(m.inv);
    }

    private void dat(Menu m, int slot, Material mat, String ten, List<String> lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(ten);
        meta.setLore(lore);
        it.setItemMeta(meta);
        m.inv.setItem(slot, it);
    }

    private void dat(Menu m, int slot, Material mat, String ten, String mota, String loai, String trangThai) {
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(ten);
        meta.setLore(List.of("§7" + mota, "§e" + loai, trangThai));
        it.setItemMeta(meta);
        m.inv.setItem(slot, it);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getRawSlot() == 15) {
            nhanCongCu(p);
            return;
        }
        int skill = switch (e.getRawSlot()) {
            case 1 -> 0;
            case 3 -> 1;
            case 5 -> 2;
            case 7 -> 3;
            case 11 -> 4;
            default -> -1;
        };
        if (skill < 0) return;
        if (!coBang(p)) {
            p.sendMessage("§cBạn cần thức tỉnh huyết mạch trước khi nhận kỹ năng.");
            return;
        }
        if ((unlockedSkillMask(p) & (1 << skill)) == 0) {
            p.sendMessage("§cCần dùng kỹ năng tổng cộng " + MO_KHOA_SU_DUNG[skill + 1] + " lần để mở kỹ năng này.");
            return;
        }
        if (!giveSkillItem(p, skill)) {
            p.sendMessage("§cThanh đồ và túi đồ đầy. Dọn chỗ rồi dùng /menudongmau để lấy kỹ năng.");
            return;
        }
        p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.7f, 1.4f);
        p.sendMessage("§bĐã nhận vật phẩm kỹ năng §f" + DANG_TIEN_HOA[skill][dangTienHoa(thongThao(p, skill))]
                + "§b. Chuột phải để sử dụng.");
    }

    private void nhanCongCu(Player p) {
        if (!coBang(p)) {
            p.sendMessage("§cBạn cần thức tỉnh huyết mạch trước.");
            return;
        }
        luyenMau.nhan(p, false);
    }

    private NamespacedKey luyenKey(int skill) {
        return new NamespacedKey(plugin, "dm_bang_skill_" + skill + "_train");
    }

    private double luyen(Player p, int skill) {
        return p.getPersistentDataContainer().getOrDefault(luyenKey(skill), PersistentDataType.DOUBLE, 0.0);
    }

    double congLuyen(Player p, int skill, double them) {
        double tong = luyen(p, skill) + them;
        p.getPersistentDataContainer().set(luyenKey(skill), PersistentDataType.DOUBLE, tong);
        return tong;
    }

    void lamMoi(Player p) {
        if (khongGian.co(p)) khongGian.vatPham(p);
        else if (adrenaline.co(p)) adrenaline.khoiPhuc(p);
        else restoreSkillItems(p);
    }

    boolean laKhongGian(Player p) {
        return khongGian.co(p);
    }

    boolean laAdrenaline(Player p) {
        return adrenaline.co(p);
    }

    /** Một nhịp luyện máu cho người đang ngồi trên khối. */
    String luyenTick(Player p, double moiLan) {
        ItemStack cam = p.getInventory().getItemInMainHand();
        if (khongGian.co(p)) return khongGian.luyenTick(p, cam, moiLan);
        if (adrenaline.co(p)) return adrenaline.luyenTick(p, cam, moiLan);
        Integer chieu = getSkillItemIndex(cam);
        if (chieu == null || !daMoKhoa(p, chieu)) return "§7Cầm chiêu cần luyện trên tay chính.";
        if (chieu == 1) return "§7Đóng Băng Khung Hình không gây sát thương, không thể luyện.";
        double tong = congLuyen(p, chieu, moiLan);
        p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 20, 0.4, 0.5, 0.4, 0.02);
        return "§b❄ Luyện máu: +" + Math.round(tong * 10) / 10.0 + " sát thương";
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSkillItemDrop(PlayerDropItemEvent e) {
        if (getSkillItemIndex(e.getItemDrop().getItemStack()) != null) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSkillItemDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        int unlocked = unlockedSkillMask(p);
        Iterator<ItemStack> drops = e.getDrops().iterator();
        while (drops.hasNext()) {
            if (getSkillItemIndex(drops.next()) != null) drops.remove();
        }
        if (unlocked != 0) p.getPersistentDataContainer().set(unlockedKey(BLOODLINE_ID), PersistentDataType.INTEGER, unlocked);
    }

    @EventHandler
    public void onSkillItemRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            if (restoreSkillItems(p) > 0) {
                p.sendMessage("§eKhông đủ chỗ để khôi phục kỹ năng. Dùng /menudongmau sau khi dọn túi đồ.");
            }
        });
    }

    // ================= CHỦ ĐỘNG =================

    private ItemStack skillItem(int skill, Player p) {
        ItemStack item = new ItemStack(skill == 4 ? Material.PAPER : ITEM_BANG[skill]);
        ItemMeta meta = item.getItemMeta();
        int uses = thongThao(p, skill);
        int form = dangTienHoa(uses);
        meta.setDisplayName("§b❄ " + DANG_TIEN_HOA[skill][form]);
        meta.setLore(List.of(
                "§7Kỹ năng chủ động Dòng Máu Băng Giá",
                "§7" + MO_TA[skill],
                "§7Dạng tiến hóa: §b" + form + "/3",
                "§7Thông thạo: §e" + uses + "/" + MAX_THONG_THAO,
                "§eChuột phải để thi triển",
                dongSatThuong(p, skill),
                "§7Hồi chiêu: " + HOI[skill] + " giây"));
        if (skill == 4) meta.setCustomModelData(920011);
        meta.getPersistentDataContainer().set(skillItemKey, PersistentDataType.INTEGER, skill);
        meta.getPersistentDataContainer().set(skillBloodlineKey, PersistentDataType.STRING, BLOODLINE_ID);
        item.setItemMeta(meta);
        return item;
    }

    Integer getSkillItemIndex(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        var pdc = item.getItemMeta().getPersistentDataContainer();
        String bloodline = pdc.get(skillBloodlineKey, PersistentDataType.STRING);
        if (bloodline != null && !BLOODLINE_ID.equals(bloodline)) return null;
        Integer skill = pdc.get(skillItemKey, PersistentDataType.INTEGER);
        return skill != null && skill >= 0 && skill < TEN.length ? skill : null;
    }

    private NamespacedKey unlockedKey(String bloodlineId) {
        return BLOODLINE_ID.equals(bloodlineId)
                ? unlockedSkillsKey
                : new NamespacedKey(plugin, "dm_" + bloodlineId + "_unlocked_skills");
    }

    private NamespacedKey totalUsesKey(String bloodlineId) {
        return BLOODLINE_ID.equals(bloodlineId)
                ? totalSkillUsesKey
                : new NamespacedKey(plugin, "dm_" + bloodlineId + "_total_uses");
    }

    private NamespacedKey masteryKey(String bloodlineId, int skill) {
        return new NamespacedKey(plugin, "dm_" + bloodlineId + "_skill_" + skill + "_uses");
    }

    private int tongLuotDung(Player p) {
        return p.getPersistentDataContainer().getOrDefault(
                totalUsesKey(BLOODLINE_ID), PersistentDataType.INTEGER, 0);
    }

    private int thongThao(Player p, int skill) {
        return Math.max(0, Math.min(MAX_THONG_THAO,
                p.getPersistentDataContainer().getOrDefault(masteryKey(BLOODLINE_ID, skill), PersistentDataType.INTEGER, 0)));
    }

    private int dangTienHoa(int uses) {
        return Math.min(3, Math.max(0, uses / 100));
    }

    private int unlockedSkillMask(Player p) {
        var pdc = p.getPersistentDataContainer();
        int unlocked = coBang(p) ? 1 : 0;
        int totalUses = tongLuotDung(p);
        for (int skill = 1; skill < TEN.length; skill++) {
            if (totalUses >= MO_KHOA_SU_DUNG[skill + 1]) unlocked |= 1 << skill;
        }
        if (pdc.getOrDefault(unlockedKey(BLOODLINE_ID), PersistentDataType.INTEGER, 0) != unlocked) {
            pdc.set(unlockedKey(BLOODLINE_ID), PersistentDataType.INTEGER, unlocked);
        }
        return unlocked;
    }

    public boolean daMoKhoa(Player p, int skill) {
        return skill >= 0 && skill < TEN.length && (unlockedSkillMask(p) & (1 << skill)) != 0;
    }

    public void thiTrienTuVatPhamCu(Player p, int skill) {
        if (skill >= 0 && skill < TEN.length) thiTrien(p, skill);
    }

    private void ghiNhanSuDung(Player p, int skill) {
        var pdc = p.getPersistentDataContainer();
        int unlocked = unlockedSkillMask(p);
        int totalUses = tongLuotDung(p);
        totalUses = totalUses == Integer.MAX_VALUE ? totalUses : totalUses + 1;
        pdc.set(totalUsesKey(BLOODLINE_ID), PersistentDataType.INTEGER, totalUses);

        int uses = thongThao(p, skill);
        if (uses < MAX_THONG_THAO) {
            uses++;
            pdc.set(masteryKey(BLOODLINE_ID, skill), PersistentDataType.INTEGER, uses);
            if (uses % 100 == 0) {
                int form = dangTienHoa(uses);
                p.sendMessage("§b✦ " + DANG_TIEN_HOA[skill][form] + " tiến hóa thành dạng " + form + "/3!");
                p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 100, 0.8, 1, 0.8, 0.06);
                phatHieuUngTienHoa(p.getLocation().add(0, 1, 0), form);
                BangVfx.thucTinh(plugin, p);
                p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f + form * 0.2f);
            }
        }

        if (coBang(p)) unlocked |= 1;
        for (int next = 1; next < TEN.length; next++) {
            int requiredUses = MO_KHOA_SU_DUNG[next + 1];
            if (totalUses < requiredUses || (unlocked & (1 << next)) != 0) continue;
            unlocked |= 1 << next;
            p.sendMessage("§b✦ Đã mở kỹ năng §f" + TEN[next] + "§b sau " + requiredUses + " lượt dùng!");
            if (!giveSkillItem(p, next)) p.sendMessage("§eTúi đầy; dùng /menudongmau sau khi dọn chỗ để nhận kỹ năng.");
        }
        pdc.set(unlockedKey(BLOODLINE_ID), PersistentDataType.INTEGER, unlocked);
    }

    private boolean giveSkillItem(Player p, int skill) {
        for (int slot = 0; slot < p.getInventory().getStorageContents().length; slot++) {
            if (Objects.equals(getSkillItemIndex(p.getInventory().getItem(slot)), skill)) {
                p.getInventory().setItem(slot, skillItem(skill, p));
                return true;
            }
        }
        ItemStack item = skillItem(skill, p);
        if (p.getInventory().getItem(skill) == null || p.getInventory().getItem(skill).getType().isAir()) {
            p.getInventory().setItem(skill, item);
            return true;
        }
        for (int slot = 0; slot < 9; slot++) {
            ItemStack current = p.getInventory().getItem(slot);
            if (current == null || current.getType().isAir()) {
                p.getInventory().setItem(slot, item);
                return true;
            }
        }
        return p.getInventory().addItem(item).isEmpty();
    }

    private int restoreSkillItems(Player p) {
        int unlocked = unlockedSkillMask(p);
        int missing = 0;
        for (int skill = 0; skill < TEN.length; skill++) {
            if ((unlocked & (1 << skill)) != 0 && !giveSkillItem(p, skill)) missing++;
        }
        return missing;
    }

    @EventHandler
    public void onUseSkillItem(PlayerInteractEvent e) {
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND
                || (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_AIR
                && e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK)) return;
        ItemStack item = e.getItem();
        if (item == null || !item.hasItemMeta()) return;
        Integer skill = getSkillItemIndex(item);
        if (skill == null || LuyenMau.laKhoi(e.getClickedBlock())) return; // bấm vào khối luyện là để ngồi
        e.setCancelled(true);
        Player p = e.getPlayer();
        PlayerData d = plugin.getDataManager().get(p);
        if (d != null) d.setExtraInt("dm_chon", skill);
        thiTrien(p, skill);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        int o = p.getInventory().getHeldItemSlot();
        if (!p.isSneaking() || o > 4 || p.getGameMode() == GameMode.SPECTATOR || !coBang(p)) return;
        e.setCancelled(true);
        thiTrien(p, o);
    }

    /** Thông thạo 0 → x1, tối đa → x2. */
    private double heSo(Player p, int skill) {
        return 1 + thongThao(p, skill) / (double) MAX_THONG_THAO;
    }

    private String dongSatThuong(Player p, int skill) {
        if (skill == 1) return "§7Đóng băng: §b" + (5 + dangTienHoa(thongThao(p, 1))) + " giây";
        return "§7Sát thương: §c" + Math.round(dame(p, skill) * 10) / 10.0 + " §7(mob đã giết: " + soGiet(p, skill) + ")";
    }

    @EventHandler
    public void onUseSkillOnEntity(PlayerInteractEntityEvent e) {
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        Integer skill = getSkillItemIndex(p.getInventory().getItemInMainHand());
        if (skill == null) return;
        e.setCancelled(true);
        thiTrien(p, skill, e.getRightClicked() instanceof LivingEntity t && hopLe(p, t) ? t : null);
    }

    private void thiTrien(Player p, int o) {
        thiTrien(p, o, null);
    }

    private void thiTrien(Player p, int o, LivingEntity mucTieu) {
        if (!coBang(p)) {
            p.sendMessage("§cBạn chưa thức tỉnh huyết mạch Băng Giá.");
            return;
        }
        if ((unlockedSkillMask(p) & (1 << o)) == 0) {
            p.sendMessage("§cKỹ năng này chưa mở. Cần tổng cộng " + MO_KHOA_SU_DUNG[o + 1] + " lượt dùng kỹ năng.");
            return;
        }
        if (luyenMau.dangLuyen(p)) {
            p.sendActionBar("§7Đang luyện máu, Shift để đứng dậy rồi mới dùng chiêu.");
            return;
        }
        if (!san(p, "c" + o, HOI[o])) return;
        int form = dangTienHoa(thongThao(p, o));
        switch (o) {
            case 0 -> bangChieu.chem(p, dame(p, 0), form);
            case 1 -> bangChieu.dongKhung(p, form);
            case 2 -> bangChieu.camThuong(p, dame(p, 2), form);
            case 3 -> bangChieu.tuyetVong(p, dame(p, 3), form);
            default -> bangTien(p, form, mucTieu);
        }
        ghiNhanSuDung(p, o);
        giveSkillItem(p, o);
        p.sendActionBar("§b❄ " + DANG_TIEN_HOA[o][form]);
    }

    /** true nếu chiêu đã hồi xong, đồng thời bắt đầu tính hồi chiêu mới. */
    /** Trái Tim Băng: chặn mọi sát thương, trừ /kill và rơi khỏi thế giới. */
    @EventHandler(priority = org.bukkit.event.EventPriority.LOWEST)
    public void onBatTu(org.bukkit.event.entity.EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)
                || giap.getOrDefault(p.getUniqueId(), 0L) <= System.currentTimeMillis()) return;
        var nguon = e.getCause();
        if (nguon == org.bukkit.event.entity.EntityDamageEvent.DamageCause.KILL
                || nguon == org.bukkit.event.entity.EntityDamageEvent.DamageCause.VOID) return;
        e.setCancelled(true);
    }

    private boolean san(Player p, String chieu, int giay) {
        String k = p.getUniqueId() + chieu;
        long now = System.currentTimeMillis(), den = hoiChieu.getOrDefault(k, 0L);
        if (den > now) {
            if (!chieu.equals("tam") && !chieu.equals("phan")) p.sendActionBar("§cHồi chiêu: " + ((den - now) / 1000 + 1) + "s");
            return false;
        }
        hoiChieu.put(k, now + giay * 1000L);
        return true;
    }

    private void bangTien(Player p, int form, LivingEntity chon) {
        double st = dame(p, 0);
        p.sendActionBar("§bĐang tụ Băng Tiễn... 1,5 giây");
        BangThuong.phong(plugin, p, form, l -> hopLe(p, l), (cho, dich) -> phatNo(p, cho, dich, st, form));
    }

    private NamespacedKey killKey(int skill) {
        return new NamespacedKey(plugin, "dm_bang_skill_" + skill + "_kills");
    }

    private int soGiet(Player p, int skill) {
        return p.getPersistentDataContainer().getOrDefault(killKey(skill), PersistentDataType.INTEGER, 0);
    }

    /** Sát thương = gốc x thông thạo + 0.5 cho mỗi mob đã giết bằng chiêu đó (không giới hạn). */
    private double dame(Player p, int skill) {
        return SAT_THUONG[skill] * heSo(p, skill) + 0.5 * soGiet(p, skill) + luyen(p, skill);
    }

    private void danhChieu(Player p, LivingEntity t, int skill, double st, int cham, int giay, int form) {
        if (t.isDead() || t.getHealth() <= 0) return;
        trungDon(p, t, st, cham, giay, form);
        if (!(t instanceof Player) && !(t instanceof org.bukkit.entity.ArmorStand)
                && (t.isDead() || t.getHealth() <= 0))
            p.getPersistentDataContainer().set(killKey(skill), PersistentDataType.INTEGER, soGiet(p, skill) + 1);
    }

    /** Nổ Băng Thương: sát thương lan, hất văng, đóng băng và suy yếu. */
    private void phatNo(Player p, Location tam, LivingEntity trucTiep, double st, int form) {
        if (!p.isOnline() || !p.getWorld().equals(tam.getWorld())) return;
        double banKinh = 2.5 + form * 1.2;
        BangThuong.hieuUngNo(plugin, p, tam, banKinh, form);
        for (var en : tam.getWorld().getNearbyEntities(tam, banKinh, banKinh, banKinh)) {
            if (!(en instanceof LivingEntity t) || t == p || !hopLe(p, t)) continue;
            if (giap.getOrDefault(t.getUniqueId(), 0L) > System.currentTimeMillis()) continue; // đang bất tử
            danhChieu(p, t, 0, t == trucTiep ? st : st * 0.6, 2, 3, form);
            hieuUng(t, "weakness", 1 + form / 2, 4 + form);
            // vượt ngưỡng đóng băng: màn hình phủ tuyết và run như lún trong tuyết
            t.setFreezeTicks(t.getMaxFreezeTicks() + 60 + form * 40);
            Vector day = t.getLocation().toVector().subtract(tam.toVector()).setY(0);
            if (day.lengthSquared() < 0.01) day = p.getLocation().getDirection().setY(0);
            if (day.lengthSquared() < 0.01) day = new Vector(0, 0, 1);
            t.setVelocity(day.normalize().multiply(1.5 + form * 0.5).setY(0.8 + form * 0.15));
            if (form >= 2) BangVfx.gaiBang(plugin, t, form);
        }
    }

    private void trungDon(Player p, LivingEntity t, double satThuong, int capCham, int giay, int form) {
        if (p.isOnline() && p.getWorld().equals(t.getWorld()) && hopLe(p, t)) danh(p, t, satThuong, capCham, giay, form);
    }

    private void phatHieuUngTienHoa(Location at, int form) {
        World world = at.getWorld();
        if (world == null || form <= 0) return;
        world.spawnParticle(Particle.END_ROD, at, 12 * form, 0.35 + form * 0.12, 0.45, 0.35 + form * 0.12, 0.01);
        if (form >= 2) world.spawnParticle(Particle.GLOW, at, 18, 0.6, 0.7, 0.6, 0.02);
        if (form >= 3) world.spawnParticle(Particle.SOUL_FIRE_FLAME, at, 24, 0.8, 0.8, 0.8, 0.015);
    }

    private boolean hopLe(Player p, LivingEntity t) {
        if (t instanceof Player target && (!p.getWorld().getPVP()
                || target.getGameMode() == GameMode.CREATIVE || target.getGameMode() == GameMode.SPECTATOR)) return false;
        return !(t instanceof ArmorStand) && !t.hasMetadata("NPC") && !t.isInvulnerable() && !t.isDead();
    }

    private List<LivingEntity> quanh(Player p, double r) {
        List<LivingEntity> ds = new ArrayList<>();
        for (Entity en : p.getNearbyEntities(r, r, r))
            if (en instanceof LivingEntity t && hopLe(p, t) && !(t instanceof Tameable pet && p.equals(pet.getOwner()))) ds.add(t);
        return ds;
    }

    /** Chỉ làm chậm khi sát thương không bị plugin bảo vệ vùng/PvP huỷ. */
    private void danh(Player p, LivingEntity t, double satThuong, int capCham, int giay, int form) {
        dangDanh = true;
        trung = false;
        try { t.damage(satThuong, p); } finally { dangDanh = false; }
        if (!trung) return;
        int seconds = giay + form;
        hieuUng(t, "slowness", Math.min(6, capCham + form), seconds);
        t.setFreezeTicks(Math.max(t.getFreezeTicks(), Math.min(t.getMaxFreezeTicks(), seconds * 20)));
        t.getWorld().spawnParticle(Particle.SNOWFLAKE, t.getLocation().add(0, 1, 0), 35 + form * 20, 0.35, 0.55, 0.35, 0.03);
        phatHieuUngTienHoa(t.getLocation().add(0, 1, 0), form);
    }

    private void no(Player p, int r, int form) {
        p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 40 * r, r / 2.0, 0.6, r / 2.0, 0.02);
        phatHieuUngTienHoa(p.getLocation().add(0, 1, 0), form);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.8f);
    }

    private void hieuUng(LivingEntity t, String id, int amp, int giay) {
        PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(id));
        if (type != null) t.addPotionEffect(new PotionEffect(type, giay * 20, amp));
    }

    // ================= BỊ ĐỘNG =================

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHit(EntityDamageByEntityEvent e) {
        if (dangDanh) { trung = !e.isCancelled(); return; }
        if (e.isCancelled()) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                && e.getDamager() instanceof Player p && e.getEntity() instanceof LivingEntity t
                && coBang(p) && Math.random() < 0.25) {
            hieuUng(t, "slowness", 1, 2);
            BangVfx.kich(t);
            // trễ 11 tick để qua thời gian miễn sát thương sau đòn đánh thường
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline() && !t.isDead() && p.getWorld().equals(t.getWorld()) && hopLe(p, t))
                    trungDon(p, t, 2, 1, 2, 0);
            }, 11L);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !coBang(p)) return;
        switch (e.getCause()) {
            case FREEZE -> { e.setCancelled(true); BangVfx.hanThe(p); return; }
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR -> { e.setDamage(e.getDamage() * 0.5); BangVfx.hanThe(p); }
            default -> { }
        }
        AttributeInstance max = p.getAttribute(Compat.MAX_HEALTH);
        double con = p.getHealth() - e.getFinalDamage();
        if (max != null && con > 0 && con < max.getValue() * 0.3 && san(p, "tam", 60)) {
            hieuUng(p, "regeneration", 1, 5);
            hieuUng(p, "resistance", 1, 5);
            hieuUng(p, "absorption", 1, 8);
            for (LivingEntity nearby : quanh(p, 5)) {
                hieuUng(nearby, "slowness", 3, 4);
                nearby.setFreezeTicks(Math.max(nearby.getFreezeTicks(), Math.min(nearby.getMaxFreezeTicks(), 80)));
                BangVfx.gaiBang(plugin, nearby, 0);
                Bukkit.getScheduler().runTask(plugin, () -> trungDon(p, nearby, 4, 3, 3, 1));
            }
            p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 120, 1.2, 1, 1.2, 0.04);
            BangVfx.song(plugin, p, 5, 3);
            p.sendActionBar("§b❄ Băng Tâm hộ thể!");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (e.getTo() == null || e.getFrom().getBlock().equals(e.getTo().getBlock())) return;
        Player p = e.getPlayer();
        if (!coBang(p)) return;
        String duoi = e.getTo().clone().subtract(0, 0.2, 0).getBlock().getType().name();
        if (duoi.contains("ICE") || duoi.contains("SNOW") || e.getTo().getBlock().getType() == Material.SNOW)
        {
            hieuUng(p, "speed", 1, 3);
            BangVfx.tuyetHanh(p);
        }
    }
}
