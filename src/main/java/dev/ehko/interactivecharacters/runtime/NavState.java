package dev.ehko.interactivecharacters.runtime;

import org.joml.Vector3d;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class NavState {

    public record Nav(double tx, double ty, double tz, long deadlineMs, @Nonnull List<Vector3d> waypoints) {
    }

    private static final NavState INSTANCE = new NavState();

    @Nonnull
    public static NavState get() {
        return INSTANCE;
    }

    private NavState() {
    }

    private final Map<String, Nav> navs = new ConcurrentHashMap<>();

    public void set(@Nonnull String npcUuid, @Nonnull Vector3d target, long deadlineMs, @Nonnull List<Vector3d> waypoints) {
        if (npcUuid.isBlank()) return;
        navs.put(npcUuid, new Nav(target.x, target.y, target.z, deadlineMs, List.copyOf(waypoints)));
    }

    @Nullable
    public Nav get(@Nonnull String npcUuid) {
        return navs.get(npcUuid);
    }

    public void clear(@Nonnull String npcUuid) {
        navs.remove(npcUuid);
    }
}
