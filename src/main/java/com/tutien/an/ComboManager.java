package com.tutien.an;

import java.util.*;

/** Đổi input thô thành hành động. Không đụng Bukkit nên dễ test. */
public final class ComboManager {
    public enum Input { ATTACK, USE, DROP, SWAP, SNEAK }
    public enum Action { NONE, SKILL1, COMBO2, SKILL3, TOGGLE }

    private static final class Buffer {
        final Deque<Input> seq = new ArrayDeque<>();
        long last, lastSneak, suppressAttack;
        final EnumMap<Input, Long> seen = new EnumMap<>(Input.class);
    }

    private final Map<UUID, Buffer> buffers = new HashMap<>();
    private final long pcTimeout, touchTimeout, debounce, doubleSneak;

    public ComboManager(long pcTimeout, long touchTimeout, long debounce, long doubleSneak) {
        this.pcTimeout = pcTimeout; this.touchTimeout = touchTimeout;
        this.debounce = debounce; this.doubleSneak = doubleSneak;
    }

    public Action feed(UUID id, ClientProfile cp, Input in, boolean sneaking, long now) {
        Buffer b = buffers.computeIfAbsent(id, k -> new Buffer());
        // Chống gói tin đúp của Geyser.
        if (now - b.seen.getOrDefault(in, 0L) < debounce) return Action.NONE;
        b.seen.put(in, now);
        // Vứt đồ / chuột phải kéo theo một cú vung tay giả.
        if (in == Input.ATTACK && now < b.suppressAttack) return Action.NONE;
        if (in == Input.DROP || in == Input.USE) b.suppressAttack = now + 150;
        if (now - b.last > (cp.touch() ? touchTimeout : pcTimeout)) b.seq.clear();
        b.last = now;

        if (in == Input.USE && sneaking) { b.seq.clear(); return Action.TOGGLE; }
        if (!cp.touch()) {
            if (in == Input.DROP) { b.seq.clear(); return Action.SKILL1; }
            if (in == Input.SWAP) { b.seq.clear(); return Action.SKILL3; }
            if (in == Input.ATTACK) { push(b, in); return Action.NONE; }
            if (in == Input.USE) {
                boolean combo = b.seq.size() >= 2;
                b.seq.clear();
                return combo ? Action.COMBO2 : Action.NONE;
            }
            return Action.NONE;
        }
        if (in == Input.SWAP) { b.seq.clear(); return Action.SKILL3; }
        if (in == Input.ATTACK) {
            if (sneaking) { b.seq.clear(); return Action.SKILL1; }
            push(b, in);
            if (b.seq.size() >= 3) { b.seq.clear(); return Action.COMBO2; }
        }
        if (in == Input.SNEAK) {
            if (b.seq.size() >= 2) { b.seq.clear(); b.lastSneak = 0; return Action.COMBO2; }
            if (now - b.lastSneak < doubleSneak) { b.lastSneak = 0; return Action.SKILL3; }
            b.lastSneak = now;
        }
        return Action.NONE;
    }

    private static void push(Buffer b, Input in) {
        b.seq.addLast(in);
        while (b.seq.size() > 3) b.seq.removeFirst();
    }

    public void clear(UUID id) { buffers.remove(id); }
}
