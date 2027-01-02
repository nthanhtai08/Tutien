package com.tutien.tiengioi;

import com.tutien.TuTienPlugin;
import com.tutien.data.PlayerData;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.*;

/**
 * HUD: bảng xếp hạng chiến lực ở đỉnh màn hình (BossBar, thu gọn/mở rộng)
 * và bảng thông tin người chơi ở giữa cạnh phải (sidebar).
 */
public class HudManager {

    private static final int AN = 0, THU_GON = 1, MO = 2;

    private final TuTienPlugin plugin;
    private final TienGioiManager core;
    private final Map<UUID, List<BossBar>> bars = new HashMap<>();
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private final Map<UUID, List<String>> lines = new HashMap<>();
    private List<String> top = List.of();
    private int dem = 0;

    public HudManager(TuTienPlugin plugin, TienGioiManager core) {
        this.plugin = plugin;
        this.core = core;
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 20L);
    }

    private int cheDo(PlayerData d) { return d.getExtraInt("tg_hud", THU_GON); }

    /** Người đang bật sidebar dùng scoreboard riêng; NametagManager không được ghi đè. */
    public boolean dungSidebar(Player p) { return boards.containsKey(p.getUniqueId()); }

    public void doiCheDo(Player p) {
        PlayerData d = core.data(p);
        int moi = (cheDo(d) + 1) % 3;
        d.setExtraInt("tg_hud", moi);
        core.msg(p, "§eBảng xếp hạng: " + (moi == AN ? "ẩn" : moi == THU_GON ? "thu gọn" : "mở rộng"));
        veBossBar(p, d);
    }

    public void batTatSidebar(Player p) {
        PlayerData d = core.data(p);
        boolean bat = !d.getExtraBool("tg_sidebar", true);
        d.setExtraBool("tg_sidebar", bat);
        if (bat) veSidebar(p, d);
        else goSidebar(p);
        core.msg(p, "§eBảng thông tin: " + (bat ? "bật" : "tắt"));
    }

    private void tick() {
        // Cập nhật chiến lực người online và xếp hạng lại mỗi 10 giây
        if (dem++ % 10 == 0) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                core.store.set("bxh." + p.getUniqueId() + ".luc", core.chienLuc(core.data(p)));
            }
            xepHang();
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = core.data(p);
            veBossBar(p, d);
            if (d.getExtraBool("tg_sidebar", true)) veSidebar(p, d);
        }
    }

    private void xepHang() {
        ConfigurationSection sec = core.store.getConfigurationSection("bxh");
        if (sec == null) return;
        List<String> ids = new ArrayList<>(sec.getKeys(false));
        ids.sort(Comparator.comparingLong((String k) -> sec.getLong(k + ".luc")).reversed());
        List<String> moi = new ArrayList<>();
        for (int i = 0; i < Math.min(5, ids.size()); i++) {
            moi.add("§e#" + (i + 1) + " §f" + core.name(UUID.fromString(ids.get(i)))
                    + " §7- §c" + gon(sec.getLong(ids.get(i) + ".luc")));
        }
        top = moi;
    }

    private static String gon(long n) {
        if (n >= 1_000_000_000L) return String.format("%.1fB", n / 1e9);
        if (n >= 1_000_000L) return String.format("%.1fM", n / 1e6);
        if (n >= 1_000L) return String.format("%.1fK", n / 1e3);
        return Long.toString(n);
    }

    private static Component text(String s) {
        return LegacyComponentSerializer.legacySection().deserialize(s);
    }

    private void veBossBar(Player p, PlayerData d) {
        int cheDo = cheDo(d);
        List<String> noiDung = new ArrayList<>();
        if (cheDo == THU_GON && !top.isEmpty()) {
            noiDung.add("§6🏆 " + top.get(0) + " §8| §7/tg hud để mở");
        } else if (cheDo == MO) {
            noiDung.add("§6§l🏆 BẢNG XẾP HẠNG CHIẾN LỰC §8| §7/tg hud để ẩn");
            noiDung.addAll(top);
        }
        List<BossBar> cu = bars.computeIfAbsent(p.getUniqueId(), k -> new ArrayList<>());
        while (cu.size() > noiDung.size()) p.hideBossBar(cu.remove(cu.size() - 1));
        for (int i = 0; i < noiDung.size(); i++) {
            if (i < cu.size()) {
                cu.get(i).name(text(noiDung.get(i)));
            } else {
                BossBar bar = BossBar.bossBar(text(noiDung.get(i)), 0f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
                cu.add(bar);
                p.showBossBar(bar);
            }
        }
    }

    private void veSidebar(Player p, PlayerData d) {
        UUID id = p.getUniqueId();
        Scoreboard board = boards.computeIfAbsent(id, k -> Bukkit.getScoreboardManager().getNewScoreboard());
        Objective obj = board.getObjective("tg_info");
        if (obj == null) {
            obj = board.registerNewObjective("tg_info", "dummy", text("§b§l☯ TU TIÊN"));
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            obj.numberFormat(NumberFormat.blank()); // ẩn cột số đỏ
        }
        List<String> moi = new ArrayList<>(List.of(
                "§7Tên: §f" + p.getName(),
                "§7Cảnh giới: §a" + d.getRealmName() + " " + d.getRank(),
                "§7Môn phái: §f" + (d.hasClass() ? d.getClassType().getDisplayName() : "chưa chọn"),
                "§7Linh Khí: §b" + String.format("%,d", d.getLinhKhi()) + "§7/§b" + gon(d.getMaxLinhKhi()),
                "§7Chiến lực: §c" + gon(core.chienLuc(d)),
                "§7Máu: §c" + Math.round(p.getHealth()) + "§7/§c" + Math.round(d.calculateMaxHealth()),
                "§7Tiên Duyên: §e" + core.diem(d),
                "§7Tháp: §dtầng " + d.getExtraInt("tg_thap", 0),
                "§7Hạ gục: §f" + d.getKills()));
        if (plugin.getDongMau() != null) moi.addAll(plugin.getDongMau().dongThongTin(d));
        List<String> cu = lines.computeIfAbsent(id, k -> new ArrayList<>(Collections.nCopies(moi.size(), "")));
        while (cu.size() < moi.size()) cu.add("");
        for (int i = 0; i < moi.size(); i++) {
            // Mã màu vô hình ở đuôi giữ cho mỗi dòng là duy nhất
            String dong = moi.get(i) + "§" + Integer.toHexString(i) + "§r";
            if (dong.equals(cu.get(i))) continue;
            if (!cu.get(i).isEmpty()) board.resetScores(cu.get(i));
            obj.getScore(dong).setScore(moi.size() - i);
            cu.set(i, dong);
        }
        chepNametag(board);
        if (p.getScoreboard() != board) p.setScoreboard(board);
    }

    /** Chép các team nametag sang scoreboard riêng để tên trên đầu không bị mất. */
    private void chepNametag(Scoreboard board) {
        Scoreboard nguon = plugin.getNametagManager().getBoard();
        for (Team t : nguon.getTeams()) {
            Team b = board.getTeam(t.getName());
            if (b == null) b = board.registerNewTeam(t.getName());
            b.prefix(t.prefix());
            b.suffix(t.suffix());
            b.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
            for (String e : t.getEntries()) {
                if (!b.hasEntry(e)) b.addEntry(e);
            }
        }
    }

    private void goSidebar(Player p) {
        lines.remove(p.getUniqueId());
        if (boards.remove(p.getUniqueId()) != null) p.setScoreboard(plugin.getNametagManager().getBoard());
    }

    /** Bảng lớn ở giữa màn hình: top 10 kèm đầu người chơi. */
    public void moBangGiua(Player p) {
        ConfigurationSection sec = core.store.getConfigurationSection("bxh");
        Menu m = new Menu("§8Bảng Xếp Hạng Chiến Lực", 3);
        if (sec != null) {
            List<String> ids = new ArrayList<>(sec.getKeys(false));
            ids.sort(Comparator.comparingLong((String k) -> sec.getLong(k + ".luc")).reversed());
            int[] o = {4, 12, 14, 19, 20, 21, 22, 23, 24, 25};
            for (int i = 0; i < Math.min(o.length, ids.size()); i++) {
                UUID id = UUID.fromString(ids.get(i));
                m.setHead(o[i], id, "§e#" + (i + 1) + " §f" + core.name(id),
                        "§7Chiến lực: §c" + gon(sec.getLong(ids.get(i) + ".luc")),
                        "§7Tháp: §dtầng " + sec.getLong(ids.get(i) + ".thap"),
                        "§7Thắng đấu pháp: §f" + sec.getLong(ids.get(i) + ".thang"));
            }
        }
        p.openInventory(m.getInventory());
    }

    public void roi(Player p) {
        List<BossBar> cu = bars.remove(p.getUniqueId());
        if (cu != null) cu.forEach(p::hideBossBar);
        goSidebar(p);
    }

    public void shutdown() {
        Bukkit.getOnlinePlayers().forEach(this::roi);
    }
}
