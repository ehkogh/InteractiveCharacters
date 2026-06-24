package dev.ehko.interactivecharacters.debug;

import javax.annotation.Nonnull;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DebugState {

    private static final DebugState INSTANCE = new DebugState();

    @Nonnull
    public static DebugState get() {
        return INSTANCE;
    }

    private DebugState() {
    }

    private final Map<UUID, Set<UUID>> watchers = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> shown = new ConcurrentHashMap<>();

    public boolean toggle(@Nonnull UUID player, @Nonnull UUID npc) {
        Set<UUID> set = watchers.computeIfAbsent(npc, k -> ConcurrentHashMap.newKeySet());
        if (set.remove(player)) {
            if (set.isEmpty()) watchers.remove(npc);
            return false;
        }
        set.add(player);
        return true;
    }

    @Nonnull
    public Set<UUID> watchers(@Nonnull UUID npc) {
        return watchers.getOrDefault(npc, Set.of());
    }

    @Nonnull
    public Set<String> shownVolumes(@Nonnull UUID player, @Nonnull UUID npc) {
        return shown.getOrDefault(key(player, npc), Set.of());
    }

    public void setShownVolumes(@Nonnull UUID player, @Nonnull UUID npc, @Nonnull Set<String> ids) {
        shown.put(key(player, npc), ids);
    }

    public void clearShown(@Nonnull UUID player, @Nonnull UUID npc) {
        shown.remove(key(player, npc));
    }

    @Nonnull
    private static String key(@Nonnull UUID player, @Nonnull UUID npc) {
        return player + "|" + npc;
    }
}
