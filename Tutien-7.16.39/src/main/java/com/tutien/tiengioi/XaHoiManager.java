package com.tutien.tiengioi;

import com.tutien.TuTienPlugin;
import com.tutien.data.PlayerData;
import com.tutien.tongmon.TongMon;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/** Đạo lữ, kết bái, gia tộc, đấu pháp, tông chiến, đấu giá, chuyển điểm. */
public class XaHoiManager {

    private record LoiMoi(UUID tu, String loai, long hetHan) {}

    private final TuTienPlugin plugin;
    private final TienGioiManager core;
    private final Map<UUID, LoiMoi> loiMoi = new HashMap<>();
    private final Map<UUID, UUID> dauPhap = new HashMap<>();
    private final Map<String, Integer> diemChien = new HashMap<>();
    private String[] tongChien;
    private String[] tongThachDau;

    public XaHoiManager(TuTienPlugin plugin, TienGioiManager core) {
        this.plugin = plugin;
        this.core = core;
    }

    // ── Lời mời: đạo lữ / kết bái / gia tộc / đấu pháp ──

    public void moi(Player tu, Player toi, String loai) {
        if (toi == null || toi.equals(tu)) { core.msg(tu, "§cKhông tìm thấy đối phương."); return; }
        if (loai.equals("giatoc") && !laTocTruong(tu.getUniqueId())) {
            core.msg(tu, "§cChỉ tộc trưởng được mời."); return;
        }
        loiMoi.put(toi.getUniqueId(), new LoiMoi(tu.getUniqueId(), loai, System.currentTimeMillis() + 60_000L));
        core.msg(tu, "§aĐã gửi lời mời " + loai + " tới " + toi.getName() + ".");
        core.msg(toi, "§e" + tu.getName() + " mời bạn: §f" + loai + "§e. Gõ §f/tg dongy §etrong 60 giây.");
    }

    public void dongY(Player p) {
        LoiMoi m = loiMoi.remove(p.getUniqueId());
        if (m == null || m.hetHan() < System.currentTimeMillis()) { core.msg(p, "§cKhông có lời mời nào."); return; }
        Player tu = Bukkit.getPlayer(m.tu());
        if (tu == null) { core.msg(p, "§cNgười mời đã rời mạng."); return; }
        UUID a = tu.getUniqueId(), b = p.getUniqueId();
        switch (m.loai()) {
            case "daolu", "ketbai" -> {
                if (core.store.contains(m.loai() + "." + a) || core.store.contains(m.loai() + "." + b)) {
                    core.msg(p, "§cMột trong hai người đã có " + m.loai() + "."); return;
                }
                core.store.set(m.loai() + "." + a, b.toString());
                core.store.set(m.loai() + "." + b, a.toString());
            }
            case "giatoc" -> {
                String ten = core.store.getString("giatoc.cua." + a);
                if (ten == null || core.store.contains("giatoc.cua." + b)) {
                    core.msg(p, "§cBạn đã có gia tộc hoặc gia tộc không còn."); return;
                }
                core.store.set("giatoc.cua." + b, ten);
            }
            case "dauphap" -> {
                if (!plugin.getTienGioi().thuLuyen().trongTheGioi(p)
                        || !plugin.getTienGioi().thuLuyen().trongTheGioi(tu)) {
                    core.msg(p, "§cCả hai phải ở Thế Giới Tu Tiên."); return;
                }
                if (dauPhap.containsKey(a) || dauPhap.containsKey(b)) { core.msg(p, "§cĐang có trận đấu."); return; }
                dauPhap.put(a, b);
                dauPhap.put(b, a);
            }
            default -> { return; }
        }
        core.saveStore();
        core.tinhLai(tu);
        core.tinhLai(p);
        core.msg(tu, "§a" + p.getName() + " đã đồng ý " + m.loai() + ".");
        core.msg(p, "§aĐã kết " + m.loai() + " với " + tu.getName() + ".");
    }

    public void huyQuanHe(Player p, String loai) {
        String other = core.store.getString(loai + "." + p.getUniqueId());
        if (other == null) { core.msg(p, "§cBạn chưa có " + loai + "."); return; }
        core.store.set(loai + "." + p.getUniqueId(), null);
        core.store.set(loai + "." + other, null);
        core.saveStore();
        core.tinhLai(p);
        Player o = Bukkit.getPlayer(UUID.fromString(other));
        if (o != null) core.tinhLai(o);
        core.msg(p, "§eĐã giải trừ " + loai + ".");
    }

    // ── Gia tộc ──

    private boolean laTocTruong(UUID id) {
        String ten = core.store.getString("giatoc.cua." + id);
        return ten != null && id.toString().equals(core.store.getString("giatoc.truong." + ten));
    }

    public void lapGiaToc(Player p, String ten) {
        if (!ten.matches("[\\p{L}0-9_]{3,16}")) { core.msg(p, "§cTên 3-16 ký tự chữ/số."); return; }
        if (core.store.contains("giatoc.cua." + p.getUniqueId()) || core.store.contains("giatoc.truong." + ten)) {
            core.msg(p, "§cBạn đã có gia tộc hoặc tên đã được dùng."); return;
        }
        if (!core.truDiem(p, 200)) return;
        core.store.set("giatoc.truong." + ten, p.getUniqueId().toString());
        core.store.set("giatoc.cua." + p.getUniqueId(), ten);
        core.saveStore();
        core.tinhLai(p);
        core.msg(p, "§aĐã lập gia tộc " + ten + ".");
    }

    public void roiGiaToc(Player p) {
        String ten = core.store.getString("giatoc.cua." + p.getUniqueId());
        if (ten == null) { core.msg(p, "§cBạn chưa có gia tộc."); return; }
        boolean truong = laTocTruong(p.getUniqueId());
        var sec = core.store.getConfigurationSection("giatoc.cua");
        if (truong && sec != null) {
            // Tộc trưởng rời thì giải tán cả tộc
            for (String k : new ArrayList<>(sec.getKeys(false))) {
                if (ten.equals(sec.getString(k))) sec.set(k, null);
            }
            core.store.set("giatoc.truong." + ten, null);
        } else {
            core.store.set("giatoc.cua." + p.getUniqueId(), null);
        }
        core.saveStore();
        Bukkit.getOnlinePlayers().forEach(core::tinhLai);
        core.msg(p, truong ? "§eĐã giải tán gia tộc." : "§eĐã rời gia tộc.");
    }

    // ── Đấu pháp ──

    public UUID doiThu(UUID p) { return dauPhap.get(p); }

    public void ketThucDau(Player thua, Player thang) {
        dauPhap.remove(thua.getUniqueId());
        dauPhap.remove(thang.getUniqueId());
        PlayerData d = core.data(thang);
        d.setExtraInt("tg_thang", d.getExtraInt("tg_thang", 0) + 1);
        core.tinhLai(thang);
        core.saveStore();
        Bukkit.broadcastMessage(plugin.prefix() + "§6" + thang.getName() + " thắng đấu pháp trước " + thua.getName() + "!");
    }

    public void boCuoc(Player p) {
        UUID other = dauPhap.get(p.getUniqueId());
        if (other == null) return;
        Player o = Bukkit.getPlayer(other);
        if (o != null) ketThucDau(p, o);
        else { dauPhap.remove(p.getUniqueId()); dauPhap.remove(other); }
    }

    // ── Tông Môn Chiến: tính mạng hạ gục trong Thế Giới Tu Tiên, 10 phút ──

    public void tongChien(Player p, String tag) {
        TongMon ta = plugin.getTongMonManager().getTongMon(p.getUniqueId());
        if (ta == null || !ta.isOwner(p.getUniqueId())) { core.msg(p, "§cChỉ Môn Chủ được tuyên chiến."); return; }
        TongMon dich = plugin.getTongMonManager().getAllTongMons().stream()
                .filter(t -> t.getTag().equalsIgnoreCase(tag)).findFirst().orElse(null);
        if (dich == null || dich.getId().equals(ta.getId())) { core.msg(p, "§cKhông có tông môn mang tag đó."); return; }
        if (tongChien != null) { core.msg(p, "§cĐang có một trận tông chiến."); return; }
        // Đối phương đã tuyên chiến với mình trước đó => khai chiến
        if (tongThachDau != null && tongThachDau[0].equals(dich.getId()) && tongThachDau[1].equals(ta.getId())) {
            tongChien = new String[]{dich.getId(), ta.getId()};
            tongThachDau = null;
            diemChien.clear();
            Bukkit.broadcastMessage(plugin.prefix() + "§c§lTông chiến: " + dich.getName() + " vs " + ta.getName() + " (10 phút)!");
            Bukkit.getScheduler().runTaskLater(plugin, this::ketThucTongChien, 20L * 600);
        } else {
            tongThachDau = new String[]{ta.getId(), dich.getId()};
            plugin.getTongMonManager().notifyMembers(dich, "§c" + ta.getName() + " tuyên chiến! Môn Chủ gõ /tg tongchien " + ta.getTag());
            core.msg(p, "§eĐã gửi chiến thư.");
        }
    }

    public void haGuc(Player giet, Player nanNhan) {
        if (tongChien == null) return;
        TongMon a = plugin.getTongMonManager().getTongMon(giet.getUniqueId());
        TongMon b = plugin.getTongMonManager().getTongMon(nanNhan.getUniqueId());
        if (a == null || b == null || a.getId().equals(b.getId())) return;
        Set<String> ben = Set.of(tongChien);
        if (ben.contains(a.getId()) && ben.contains(b.getId())) diemChien.merge(a.getId(), 1, Integer::sum);
    }

    private void ketThucTongChien() {
        if (tongChien == null) return;
        int x = diemChien.getOrDefault(tongChien[0], 0);
        int y = diemChien.getOrDefault(tongChien[1], 0);
        TongMon thang = x == y ? null : plugin.getTongMonManager().getTongMonById(tongChien[x > y ? 0 : 1]);
        Bukkit.broadcastMessage(plugin.prefix() + "§6Tông chiến kết thúc " + x + " - " + y + ": "
                + (thang == null ? "hòa" : thang.getName() + " thắng"));
        if (thang != null) {
            thang.addExp(500);
            plugin.getTongMonManager().save();
            for (UUID id : thang.getMembers().keySet()) {
                Player m = Bukkit.getPlayer(id);
                if (m != null) core.thuong(m, 100, 0.02);
            }
        }
        tongChien = null;
    }

    // ── Giao dịch linh hồn: chuyển Tiên Duyên ──

    public void chuyen(Player tu, Player toi, int n) {
        if (toi == null || toi.equals(tu) || n <= 0) { core.msg(tu, "§7/tg chuyen <người chơi online> <số>"); return; }
        if (!core.truDiem(tu, n)) return;
        core.congDiem(core.data(toi), n);
        plugin.getDataManager().save(core.data(tu));
        plugin.getDataManager().save(core.data(toi));
        core.msg(tu, "§aĐã chuyển " + n + " Tiên Duyên cho " + toi.getName() + ".");
        core.msg(toi, "§aNhận " + n + " Tiên Duyên từ " + tu.getName() + ".");
    }

    // ── Đấu giá (trong một server): bán giá cố định bằng Tiên Duyên ──

    public void ban(Player p, int gia) {
        ItemStack item = p.getInventory().getItemInMainHand();
        if (gia <= 0 || item.getType().isAir()) { core.msg(p, "§7Cầm vật phẩm rồi gõ /tg ban <giá>"); return; }
        int id = core.store.getInt("daugia.next", 1);
        core.store.set("daugia.next", id + 1);
        core.store.set("daugia.hang." + id + ".item", item.clone());
        core.store.set("daugia.hang." + id + ".gia", gia);
        core.store.set("daugia.hang." + id + ".chu", p.getUniqueId().toString());
        p.getInventory().setItemInMainHand(null);
        core.saveStore();
        core.msg(p, "§aĐã đăng bán món #" + id + " giá " + gia + " Tiên Duyên.");
    }

    /** Mua món hàng; chủ hàng mua lại chính mình nghĩa là gỡ xuống. */
    public void mua(Player p, String id) {
        String path = "daugia.hang." + id;
        ItemStack item = core.store.getItemStack(path + ".item");
        String chu = core.store.getString(path + ".chu");
        if (item == null || chu == null) { core.msg(p, "§cMón hàng không còn."); return; }
        if (p.getInventory().firstEmpty() < 0) { core.msg(p, "§cTúi đồ đã đầy."); return; }
        UUID chuId = UUID.fromString(chu);
        if (!chuId.equals(p.getUniqueId())) {
            PlayerData nguoiBan = plugin.getDataManager().get(chuId);
            if (nguoiBan == null) { core.msg(p, "§cKhông đọc được dữ liệu người bán."); return; }
            int gia = core.store.getInt(path + ".gia");
            if (!core.truDiem(p, gia)) return;
            core.congDiem(nguoiBan, gia);
            plugin.getDataManager().save(nguoiBan);
            plugin.getDataManager().save(core.data(p));
        }
        core.store.set(path, null);
        core.saveStore();
        p.getInventory().addItem(item);
        core.msg(p, "§aĐã nhận vật phẩm.");
    }
}
