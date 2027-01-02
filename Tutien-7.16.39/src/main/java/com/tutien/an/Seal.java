package com.tutien.an;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Mỗi loại Ấn implement interface này. skill1/combo2 tự trả phí; skill3 và finisher do SkillExecutor lo một phần. */
public interface Seal {
    void skill1(Player p);
    void combo2(Player p);
    void skill3(Player p);
    void finisher(Player p);

    /** Xả chiêu gồng, ratio 0..1. */
    default void release(Player p, double ratio) {}
    /** true: di chuyển sẽ xả sớm. */
    default boolean holdStill() { return false; }
    /** Gọi mỗi 2 tick khi đang gồng. */
    default void chargeTick(Player p, int ticks) {}
    /** Đòn của Ấn hoặc đòn đánh thường đã trúng. */
    default void onHit(Player p, LivingEntity target) {}
    /** Chủ Ấn bị thực thể đánh; trả về sát thương mới. */
    default double onHurt(Player p, double damage) { return damage; }
    /** Huyết Nộ kiểu nội tại: tỉ lệ 0..1 để cộng tốc đánh/tốc chạy. */
    default double passiveRatio(Player p) { return 0; }
    /** Xoá mọi trạng thái của người chơi này. */
    default void cleanup(UUID id) {}
}
