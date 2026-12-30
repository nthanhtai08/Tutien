package com.tutien.an;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.floodgate.api.FloodgateApi;

import java.util.ArrayList;
import java.util.List;

/** Chỉ được nạp khi server có Floodgate (xem SealManager.openMenu). */
final class SealCumulusForm {
    private SealCumulusForm() {}

    private record Button(String text, Runnable action) {}

    static boolean open(SealManager m, Player p) {
        SealData d = m.data(p);
        List<Button> b = new ArrayList<>();
        for (SealType t : SealType.values())
            b.add(new Button(t.color + t.display + (d.equipped && d.type == t ? " §a✔" : ""), () -> detail(m, p, t)));
        b.add(new Button("Bật/Tắt Ấn", () -> { if (m.isActive(p)) m.deactivate(p); else m.activate(p); }));
        if (d.equipped) {
            b.add(new Button(d.type.skill1, () -> m.act(p, ComboManager.Action.SKILL1)));
            b.add(new Button(d.type.combo2, () -> m.act(p, ComboManager.Action.COMBO2)));
            b.add(new Button(d.type.skill3, () -> m.act(p, ComboManager.Action.SKILL3)));
            b.add(new Button(d.type.finisher, () -> m.castFinisher(p)));
            b.add(new Button("Phá cảnh", () -> m.breakthrough().start(p)));
        }
        b.add(new Button("Chế độ phím: " + d.inputMode, () -> modes(m, p)));
        String info = d.equipped
                ? d.type.display + " Lv." + d.level + "/" + d.unlockedCap + "\nĐạo Vận " + (int) d.mastery + "%\n"
                  + m.bridge().tier(p).name()
                : "Chưa đeo Ấn";
        return send(m, p, "Ấn Quyết", info, b);
    }

    private static void detail(SealManager m, Player p, SealType t) {
        SealData d = m.data(p);
        List<Button> b = new ArrayList<>();
        if (d.equipped && d.type == t) b.add(new Button("Gỡ Ấn", () -> { m.unequip(p); open(m, p); }));
        else b.add(new Button("Trang bị", () -> { m.equip(p, t); open(m, p); }));
        b.add(new Button("Quay lại", () -> open(m, p)));
        send(m, p, t.display, String.join("\n", m.describe(p, t)), b);
    }

    private static void modes(SealManager m, Player p) {
        List<Button> b = new ArrayList<>();
        for (String mode : List.of("auto", "pc", "mobile"))
            b.add(new Button(mode, () -> { m.setMode(p, mode); open(m, p); }));
        send(m, p, "Chế độ phím", "auto: Bedrock dùng phím cảm ứng", b);
    }

    private static boolean send(SealManager m, Player p, String title, String content, List<Button> buttons) {
        SimpleForm.Builder form = SimpleForm.builder().title(title).content(content);
        buttons.forEach(b -> form.button(b.text()));
        // Phản hồi form đến từ luồng mạng nên phải quay về luồng chính.
        form.validResultHandler(response -> {
            int id = response.clickedButtonId();
            Bukkit.getScheduler().runTask(m.plugin, () -> {
                if (p.isOnline() && !p.isDead() && id >= 0 && id < buttons.size()) buttons.get(id).action().run();
            });
        });
        return FloodgateApi.getInstance().sendForm(p.getUniqueId(), form.build());
    }
}
