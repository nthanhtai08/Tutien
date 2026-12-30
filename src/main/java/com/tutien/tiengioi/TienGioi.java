package com.tutien.tiengioi;

import com.tutien.TuTienPlugin;
import com.tutien.data.PlayerData;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Lệnh /tiengioi, menu và sự kiện của phân hệ Tiên Giới. */
public class TienGioi implements Listener, TabExecutor {

    private final TuTienPlugin plugin;
    private final TienGioiManager core;
    private final ThuLuyenManager thuLuyen;
    private final XaHoiManager xaHoi;
    private final HudManager hud;
    private final Map<UUID, int[]> combo = new HashMap<>();
    private final Map<UUID, Long> comboAt = new HashMap<>();
    private Location khoBau;

    public TienGioi(TuTienPlugin plugin) {
        this.plugin = plugin;
        this.core = new TienGioiManager(plugin);
        this.thuLuyen = new ThuLuyenManager(plugin, core);
        this.xaHoi = new XaHoiManager(plugin, core);
        this.hud = new HudManager(plugin, core);
    }

    public ThuLuyenManager thuLuyen() { return thuLuyen; }

    public HudManager hud() { return hud; }

    /** Shift + F: đổi ẩn / thu gọn / mở bảng xếp hạng (không đụng phím F của vũ khí kỹ năng). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwapHand(PlayerSwapHandItemsEvent e) {
        if (e.isCancelled() || !e.getPlayer().isSneaking()) return;
        e.setCancelled(true);
        hud.doiCheDo(e.getPlayer());
    }

    public void start() {
        hud.start();
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            core.tickMoiPhut();
            core.saveStore();
        }, 1200L, 1200L);
    }

    public void shutdown() {
        hud.shutdown();
        thuLuyen.shutdown();
        xoaKhoBau();
        core.shutdown();
    }

    // ── Menu ──

    public void openMenu(Player p) {
        PlayerData d = core.data(p);
        Menu m = new Menu("§8Tiên Giới", 4);
        m.set(10, Material.NETHER_STAR, "§bNâng Cấp Tu Vi", () -> openNangCap(p), "§716 hệ thống");
        m.set(12, Material.DIAMOND_SWORD, "§cThí Luyện", () -> openThuLuyen(p), "§79 loại thử thách");
        m.set(14, Material.TOTEM_OF_UNDYING, "§dThiên Cơ", () -> openThienCo(p), "§7Mệnh, thiên phú, phi thăng, nhiệm vụ");
        m.set(16, Material.EMERALD, "§aĐấu Giá Hội", () -> openDauGia(p), "§7Mua bán bằng Tiên Duyên");
        m.set(20, Material.GOLDEN_HELMET, "§6Bảng Xếp Hạng", () -> hud.moBangGiua(p));
        m.set(22, Material.SUNFLOWER, "§eTiên Duyên: " + core.diem(d), null,
                "§7Chiến lực: §f" + core.chienLuc(d), "§7Tháp: §ftầng " + d.getExtraInt("tg_thap", 0));
        m.set(24, Material.WRITABLE_BOOK, "§fLệnh xã hội", () -> huongDan(p), "§7Đạo lữ, kết bái, gia tộc...");
        p.openInventory(m.getInventory());
    }

    private void openNangCap(Player p) {
        PlayerData d = core.data(p);
        Menu m = new Menu("§8Nâng Cấp Tu Vi", 3);
        int i = 0;
        for (NangCap n : NangCap.values()) {
            int c = core.cap(d, n);
            m.set(i++, n.icon, "§b" + n.ten + " §7[" + c + "/" + n.maxCap + "]", () -> {
                core.nangCap(p, n);
                openNangCap(p);
            }, "§7" + n.moTa, c >= n.maxCap ? "§aTối đa" : "§eGiá: " + n.giaCap(c) + " Tiên Duyên");
        }
        m.set(22, Material.SUNFLOWER, "§eTiên Duyên: " + core.diem(d), null);
        m.set(26, Material.ARROW, "§7Quay lại", () -> openMenu(p));
        p.openInventory(m.getInventory());
    }

    private void openThuLuyen(Player p) {
        Menu m = new Menu("§8Thí Luyện", 3);
        int i = 0;
        for (ThuLuyen t : ThuLuyen.values()) {
            m.set(i++, t.icon, "§c" + t.ten, () -> {
                p.closeInventory();
                thuLuyen.batDau(p, t);
            }, "§7Thưởng từ §e" + t.thuong + " §7Tiên Duyên");
        }
        m.set(26, Material.ARROW, "§7Quay lại", () -> openMenu(p));
        p.openInventory(m.getInventory());
    }

    private void openThienCo(Player p) {
        Menu m = new Menu("§8Thiên Cơ", 3);
        m.set(10, Material.COMPASS, "§dThiên Mệnh", () -> core.rutThienMenh(p), "§7Lần đầu miễn phí, đổi: 100");
        m.set(11, Material.AMETHYST_SHARD, "§dThiên Phú Dị Biến", () -> core.thienPhu(p), "§7Giá 120, ngẫu nhiên");
        m.set(12, Material.ELYTRA, "§6Phi Thăng", () -> core.phiThang(p), "§7Hóa Thần + 500");
        m.set(13, Material.END_CRYSTAL, "§5Luân Hồi", () -> core.luanHoi(p, false), "§7Từ Đế Tu");
        m.set(14, Material.MAP, "§aNhiệm Vụ Thế Giới", () -> nhiemVuNgay(p), "§7Mỗi ngày một lần");
        m.set(15, com.tutien.compat.Compat.CHAIN, "§aNhiệm Vụ Tông Môn", () -> nhiemVuTongMon(p), "§7Chuỗi 3 bước");
        m.set(16, Material.ENDER_CHEST, "§5Kho Tiên Giới", () -> core.moKho(p));
        m.set(26, Material.ARROW, "§7Quay lại", () -> openMenu(p));
        p.openInventory(m.getInventory());
    }

    private void openDauGia(Player p) {
        Menu m = new Menu("§8Đấu Giá Hội", 6);
        var sec = core.store.getConfigurationSection("daugia.hang");
        if (sec != null) {
            int slot = 0;
            for (String id : sec.getKeys(false)) {
                if (slot >= 53) break;
                ItemStack item = sec.getItemStack(id + ".item");
                if (item == null) continue;
                String ten = item.hasItemMeta() && item.getItemMeta().hasDisplayName()
                        ? item.getItemMeta().getDisplayName() : item.getType().name();
                m.set(slot++, item.getType(), "§f#" + id + " " + ten + " §7x" + item.getAmount(), () -> {
                    xaHoi.mua(p, id);
                    openDauGia(p);
                }, "§eGiá: " + sec.getInt(id + ".gia"),
                        "§7Người bán: " + core.name(UUID.fromString(sec.getString(id + ".chu", ""))),
                        "§8Bấm để mua (món của bạn: gỡ xuống)");
            }
        }
        m.set(53, Material.ARROW, "§7Quay lại", () -> openMenu(p), "§7Đăng bán: /tg ban <giá>");
        p.openInventory(m.getInventory());
    }

    private String homNay() { return java.time.LocalDate.now().toString(); }

    private void nhiemVuNgay(Player p) {
        PlayerData d = core.data(p);
        if (!thuLuyen.trongTheGioi(p)) { core.msg(p, "§cNhận trong Thế Giới Tu Tiên."); return; }
        String ngay = d.getExtraStr("tg_nv_ngay", "");
        long thang = d.getExtraLong("tg_tl_thang", 0);
        if (!ngay.equals(homNay())) {
            d.setExtraStr("tg_nv_ngay", homNay());
            d.setExtraLong("tg_nv_moc", thang);
            d.setExtraBool("tg_nv_xong", false);
            core.msg(p, "§eNhiệm vụ: hoàn thành 3 thí luyện trong hôm nay, rồi bấm lại.");
            return;
        }
        if (d.getExtraBool("tg_nv_xong", false)) { core.msg(p, "§aHôm nay đã nhận thưởng."); return; }
        long da = thang - d.getExtraLong("tg_nv_moc", 0);
        if (da < 3) { core.msg(p, "§eTiến độ: " + da + "/3 thí luyện."); return; }
        d.setExtraBool("tg_nv_xong", true);
        core.thuong(p, 80, 0.03);
    }

    /** Chuỗi liên hoàn: 50 quái -> 2 thí luyện -> nộp 100 Tiên Duyên; thưởng EXP tông môn. */
    private void nhiemVuTongMon(Player p) {
        var tm = plugin.getTongMonManager().getTongMon(p.getUniqueId());
        if (tm == null) { core.msg(p, "§cBạn chưa vào tông môn."); return; }
        PlayerData d = core.data(p);
        int buoc = d.getExtraInt("tg_tm_buoc", 0);
        long giet = d.getKills(), tl = d.getExtraLong("tg_tl_thang", 0);
        if (buoc == 0) {
            d.setExtraInt("tg_tm_buoc", 1);
            d.setExtraLong("tg_tm_moc", giet);
            core.msg(p, "§eBước 1/3: hạ 50 sinh vật.");
        } else if (buoc == 1) {
            long da = giet - d.getExtraLong("tg_tm_moc", 0);
            if (da < 50) { core.msg(p, "§eBước 1/3: " + da + "/50."); return; }
            d.setExtraInt("tg_tm_buoc", 2);
            d.setExtraLong("tg_tm_moc", tl);
            core.msg(p, "§eBước 2/3: thắng 2 thí luyện.");
        } else if (buoc == 2) {
            long da = tl - d.getExtraLong("tg_tm_moc", 0);
            if (da < 2) { core.msg(p, "§eBước 2/3: " + da + "/2."); return; }
            d.setExtraInt("tg_tm_buoc", 3);
            core.msg(p, "§eBước 3/3: cống nạp 100 Tiên Duyên (bấm lại).");
        } else {
            if (!core.truDiem(p, 100)) return;
            d.setExtraInt("tg_tm_buoc", 0);
            tm.addExp(300);
            plugin.getTongMonManager().save();
            core.thuong(p, 160, 0.05);
        }
    }

    // ── Cơ Duyên Đoạt Bảo ──

    private void xoaKhoBau() {
        if (khoBau != null && khoBau.getBlock().getType() == Material.ENDER_CHEST) khoBau.getBlock().setType(Material.AIR);
        khoBau = null;
    }

    private void thaKhoBau(CommandSender sender) {
        World w = plugin.getWorldManager().getOrCreateWorld();
        if (w == null) return;
        xoaKhoBau();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location s = w.getSpawnLocation();
        int x = s.getBlockX() + r.nextInt(-80, 81), z = s.getBlockZ() + r.nextInt(-80, 81);
        Block b = w.getBlockAt(x, w.getHighestBlockYAt(x, z) + 1, z);
        b.setType(Material.ENDER_CHEST);
        khoBau = b.getLocation();
        Bukkit.broadcastMessage(plugin.prefix() + "§6§lDị bảo xuất thế §etại Thế Giới Tu Tiên: " + x + ", " + b.getY() + ", " + z);
    }

    @EventHandler
    public void onDoatBao(PlayerInteractEvent e) {
        if (khoBau == null || e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        if (!e.getClickedBlock().getLocation().equals(khoBau)) return;
        e.setCancelled(true);
        xoaKhoBau();
        core.thuong(e.getPlayer(), 150, 0.05);
        Bukkit.broadcastMessage(plugin.prefix() + "§6" + e.getPlayer().getName() + " đã đoạt được dị bảo!");
    }

    // ── Lệnh ──

    private void huongDan(Player p) {
        p.closeInventory();
        p.sendMessage("§6§lLệnh Tiên Giới");
        p.sendMessage("§e/tg daolu|ketbai|dauphap <tên> §7- mời; §e/tg dongy");
        p.sendMessage("§e/tg huy daolu|ketbai");
        p.sendMessage("§e/tg giatoc lap <tên> | moi <người> | roi");
        p.sendMessage("§e/tg tongchien <tag> §7- tuyên/nhận chiến");
        p.sendMessage("§e/tg chuyen <người> <số> §7- giao dịch linh hồn");
        p.sendMessage("§e/tg ban <giá> §7- đăng đấu giá");
        p.sendMessage("§e/tg sangtao <tên> <atk|def|hp|lk>");
        p.sendMessage("§e/tg bxh §7- bảng lớn; §e/tg hud §7(Shift+F) - đổi bảng trên; §e/tg info §7- bảng phải");
        p.sendMessage("§e/tg linhvuc | nguyento <hoa|bang|loi> | kho | luanhoi");
    }

    private static int so(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] a) {
        String sub = a.length > 0 ? a[0].toLowerCase(Locale.ROOT) : "";
        if (sub.equals("sukien") || sub.equals("dibao")) {
            if (!sender.hasPermission("tutien.admin")) { sender.sendMessage("§cKhông đủ quyền."); return true; }
            if (sub.equals("sukien")) core.moSuKien(a.length > 1 ? Math.max(1, so(a[1])) : 30);
            else thaKhoBau(sender);
            return true;
        }
        if (!(sender instanceof Player p)) { sender.sendMessage("Lệnh này chỉ dùng trong game."); return true; }
        String x = a.length > 1 ? a[1] : "";
        String y = a.length > 2 ? a[2] : "";
        switch (sub) {
            case "daolu", "ketbai", "dauphap" -> xaHoi.moi(p, Bukkit.getPlayerExact(x), sub);
            case "dongy" -> xaHoi.dongY(p);
            case "huy" -> {
                if (x.equals("daolu") || x.equals("ketbai")) xaHoi.huyQuanHe(p, x);
                else huongDan(p);
            }
            case "giatoc" -> {
                if (x.equals("lap")) xaHoi.lapGiaToc(p, y);
                else if (x.equals("moi")) xaHoi.moi(p, Bukkit.getPlayerExact(y), "giatoc");
                else if (x.equals("roi")) xaHoi.roiGiaToc(p);
                else huongDan(p);
            }
            case "tongchien" -> xaHoi.tongChien(p, x);
            case "chuyen" -> xaHoi.chuyen(p, Bukkit.getPlayerExact(x), so(y));
            case "ban" -> xaHoi.ban(p, so(x));
            case "sangtao" -> {
                if (x.matches("[\\p{L}0-9_]{3,24}")) core.sangTao(p, x, y.toLowerCase(Locale.ROOT));
                else core.msg(p, "§7/tg sangtao <tên_không_dấu_cách> <atk|def|hp|lk>");
            }
            case "linhvuc" -> core.linhVuc(p);
            case "nguyento" -> core.nguyenTo(p, x.toLowerCase(Locale.ROOT));
            case "kho" -> core.moKho(p);
            case "bxh" -> hud.moBangGiua(p);
            case "hud" -> hud.doiCheDo(p);
            case "info" -> hud.batTatSidebar(p);
            case "luanhoi" -> core.luanHoi(p, x.equals("xacnhan"));
            case "help" -> huongDan(p);
            default -> openMenu(p);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] a) {
        if (a.length != 1) return null;
        String start = a[0].toLowerCase(Locale.ROOT);
        return java.util.stream.Stream.of("help", "daolu", "ketbai", "dauphap", "dongy", "huy", "giatoc", "tongchien",
                "chuyen", "ban", "sangtao", "linhvuc", "nguyento", "kho", "luanhoi", "bxh", "hud", "info").filter(v -> v.startsWith(start)).toList();
    }

    // ── Sự kiện ──

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Menu m)) return;
        e.setCancelled(true);
        if (e.getRawSlot() >= 0 && e.getRawSlot() < e.getInventory().getSize()) {
            int slot = e.getRawSlot();
            // Đổi GUI ngay trong sự kiện click không an toàn, nên lùi 1 tick
            Bukkit.getScheduler().runTask(plugin, () -> m.click(slot));
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof Menu.Kho k) core.luuKho(k.owner(), e.getInventory());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (e.getPlayer().isOnline()) core.tinhLai(e.getPlayer());
        }, 40L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        hud.roi(e.getPlayer());
        xaHoi.boCuoc(e.getPlayer());
        thuLuyen.huy(e.getPlayer().getUniqueId(), "§cThí luyện bị hủy.");
        combo.remove(e.getPlayer().getUniqueId());
        comboAt.remove(e.getPlayer().getUniqueId());
    }

    private static Player nguoiGay(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player p) return p;
        if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player p) return p;
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        LivingEntity gay = e.getDamager() instanceof LivingEntity le ? le
                : e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof LivingEntity s ? s : null;
        Player danh = nguoiGay(e);

        // Quái thí luyện đánh người: tính theo % máu tối đa để mọi cảnh giới đều có thử thách
        if (gay != null && e.getEntity() instanceof Player biDanh) {
            var ph = thuLuyen.cuaQuai(gay.getUniqueId());
            if (ph != null) {
                PlayerData d = core.data(biDanh);
                double pct = Math.min(0.25, 0.03 + 0.005 * ph.loai.heSo + 0.002 * ph.tang);
                e.setDamage(d.calculateMaxHealth() * pct / Math.max(0.5, 1 + d.getExtraDouble("tg_def", 0)));
            }
        }
        if (danh == null || !(e.getEntity() instanceof LivingEntity muc)) return;

        // Người đang đấu pháp chỉ nhận sát thương từ đối thủ
        if (muc instanceof Player nan) {
            UUID doiThu = xaHoi.doiThu(nan.getUniqueId());
            UUID cuaToi = xaHoi.doiThu(danh.getUniqueId());
            if ((doiThu != null && !doiThu.equals(danh.getUniqueId()))
                    || (cuaToi != null && !cuaToi.equals(nan.getUniqueId()))) {
                e.setCancelled(true);
                return;
            }
        }
        var ph = thuLuyen.cuaQuai(muc.getUniqueId());
        if (ph != null) {
            if (!ph.player.equals(danh.getUniqueId())) { e.setCancelled(true); return; }
            // Chuẩn hóa theo cảnh giới; nâng cấp của người chơi vẫn có tác dụng
            PlayerData d = core.data(danh);
            if (d.hasClass()) { // CombatListener chỉ nhân sát thương khi đã chọn phái
                e.setDamage(e.getDamage() / Math.max(1.0, d.getStage().getAttackMultiplier(d.getRank())));
            }
        }
        if (e.getDamager() != danh) return;
        core.danhNguyenTo(danh, muc);
        lienChieu(danh, e);
    }

    /** 5 đòn liên tiếp (cách nhau dưới 2 giây) thì đòn thứ 5 bộc phát. */
    private void lienChieu(Player p, EntityDamageByEntityEvent e) {
        int c = core.cap(core.data(p), NangCap.LIEN_CHIEU);
        if (c == 0) return;
        long now = System.currentTimeMillis();
        long truoc = comboAt.getOrDefault(p.getUniqueId(), 0L);
        int[] n = combo.computeIfAbsent(p.getUniqueId(), k -> new int[1]);
        if (now - truoc < 400) return; // bỏ qua sát thương quét/đa mục tiêu
        n[0] = now - truoc > 2000 ? 1 : n[0] + 1;
        comboAt.put(p.getUniqueId(), now);
        if (n[0] >= 5) {
            n[0] = 0;
            e.setDamage(e.getDamage() * (1.0 + 0.25 * c));
            p.sendMessage(plugin.prefix() + "§c§lLiên Chiêu!");
        }
    }

    /** Đấu pháp: đòn kết liễu bị chặn, không ai chết hay rơi đồ. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDuelEnd(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player thua)) return;
        UUID other = xaHoi.doiThu(thua.getUniqueId());
        if (other == null || thua.getHealth() - e.getFinalDamage() > 0) return;
        Player thang = Bukkit.getPlayer(other);
        if (thang == null) return;
        e.setCancelled(true);
        thua.setHealth(Math.max(1.0, thua.getHealth()));
        xaHoi.ketThucDau(thua, thang);
    }

    @EventHandler
    public void onMobDeath(EntityDeathEvent e) {
        if (thuLuyen.cuaQuai(e.getEntity().getUniqueId()) == null) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        thuLuyen.quaiChet(e.getEntity().getUniqueId());
    }

    /** Không cho quái thí luyện cháy nắng rồi tự chết (được tính là hạ gục). */
    @EventHandler
    public void onCombust(EntityCombustEvent e) {
        if (thuLuyen.cuaQuai(e.getEntity().getUniqueId()) != null) e.setCancelled(true);
    }

    /** Tông chiến và Thiên Đạo Trừng Phạt (giết người trong Thế Giới Tu Tiên tích nghiệp). */
    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent e) {
        Player nan = e.getEntity();
        xaHoi.boCuoc(nan);
        thuLuyen.huy(nan.getUniqueId(), "§cBạn đã gục ngã.");
        Player giet = nan.getKiller();
        if (giet == null || giet.equals(nan) || !thuLuyen.trongTheGioi(nan)) return;
        xaHoi.haGuc(giet, nan);
        PlayerData d = core.data(giet);
        int nghiep = d.getExtraInt("tg_nghiep", 0) + 1;
        if (nghiep >= 5) {
            nghiep = 0;
            giet.getWorld().strikeLightningEffect(giet.getLocation());
            giet.setHealth(Math.max(1.0, giet.getHealth() * 0.2));
            d.setLinhKhi((long) (d.getLinhKhi() * 0.9));
            core.msg(giet, "§4§lThiên Đạo Trừng Phạt! §cSát nghiệp quá nặng, mất 10% Linh Khí.");
        }
        d.setExtraInt("tg_nghiep", nghiep);
    }
}
