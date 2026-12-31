package com.tutien.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

/**
 * Tự tải bản mới từ GitHub Releases vào plugins/update/.
 * Server tự thay JAR cũ ở lần khởi động kế tiếp (không xóa JAR đang chạy).
 */
public final class TuCapNhat {
    private static final String API = "https://api.github.com/repos/nthanhtai08/Tutien/releases/latest";
    private static final String TIEN_TO = "TuTienPlugin-free-";

    private final JavaPlugin plugin;
    private final File jarDangChay;
    private final HttpClient http = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(15))
            .build();
    private String daTai;

    public TuCapNhat(JavaPlugin plugin, File jarDangChay) {
        this.plugin = plugin;
        this.jarDangChay = jarDangChay;
    }

    public void batDau() {
        if (!plugin.getConfig().getBoolean("auto-update.enabled", true)) return;
        long chuKy = Math.max(1, plugin.getConfig().getLong("auto-update.check-hours", 6)) * 72000L;
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::kiemTra, 200L, chuKy);
    }

    private synchronized void kiemTra() {
        Path tam = null;
        try {
            HttpResponse<String> res = http.send(yeuCau(API), HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) throw new IllegalStateException("GitHub trả về " + res.statusCode());
            JsonObject release = JsonParser.parseString(res.body()).getAsJsonObject();
            String moi = release.get("tag_name").getAsString().replaceFirst("^v", "");
            if (moi.equals(daTai) || !moiHon(moi, plugin.getDescription().getVersion())) return;

            for (JsonElement e : release.getAsJsonArray("assets")) {
                JsonObject a = e.getAsJsonObject();
                String ten = a.get("name").getAsString();
                if (!ten.startsWith(TIEN_TO) || !ten.endsWith(".jar")) continue;
                if (!a.has("digest") || a.get("digest").isJsonNull())
                    throw new IllegalStateException("Release thiếu SHA-256, bỏ qua");

                Files.createDirectories(plugin.getDataFolder().toPath());
                tam = plugin.getDataFolder().toPath().resolve("update.tmp");
                HttpResponse<Path> file = http.send(yeuCau(a.get("browser_download_url").getAsString()),
                        HttpResponse.BodyHandlers.ofFile(tam));
                if (file.statusCode() != 200) throw new IllegalStateException("Tải lỗi " + file.statusCode());
                String sha = "sha256:" + HexFormat.of().formatHex(
                        MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(tam)));
                if (!sha.equalsIgnoreCase(a.get("digest").getAsString()))
                    throw new IllegalStateException("SHA-256 không khớp");

                Path thuMuc = Bukkit.getUpdateFolderFile().toPath();
                Files.createDirectories(thuMuc);
                // phải trùng tên JAR đang chạy thì server mới thay đúng file
                Files.move(tam, thuMuc.resolve(jarDangChay.getName()), StandardCopyOption.REPLACE_EXISTING);
                daTai = moi;
                Bukkit.getScheduler().runTask(plugin, () -> thongBao(moi));
                return;
            }
            throw new IllegalStateException("Không thấy JAR trong release " + moi);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            plugin.getLogger().warning("Tự cập nhật thất bại: " + ex.getMessage());
        } finally {
            if (tam != null) tam.toFile().delete();
        }
    }

    private void thongBao(String moi) {
        plugin.getLogger().info("Đã tải bản " + moi + ", sẽ áp dụng khi server khởi động lại.");
        if (!plugin.getConfig().getBoolean("auto-update.auto-restart", false)) return;
        Bukkit.broadcastMessage("§e[Tu Tiên] Server khởi động lại sau 60 giây để cập nhật bản " + moi + ".");
        Bukkit.getScheduler().runTaskLater(plugin, () -> Bukkit.spigot().restart(), 1200L);
    }

    private HttpRequest yeuCau(String url) {
        return HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", "TuTienPlugin")
                .timeout(Duration.ofMinutes(2))
                .build();
    }

    /** So theo số: 7.16.10 mới hơn 7.16.9. Chuỗi lạ thì coi như không mới. */
    static boolean moiHon(String a, String b) {
        if (!a.matches("\\d+(\\.\\d+)*") || !b.matches("\\d+(\\.\\d+)*")) return false;
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int m = i < x.length ? Integer.parseInt(x[i]) : 0;
            int n = i < y.length ? Integer.parseInt(y[i]) : 0;
            if (m != n) return m > n;
        }
        return false;
    }
}
