package dev.ehko.interactivecharacters.debug;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.math.matrix.Matrix4dUtil;
import com.hypixel.hytale.protocol.DebugShape;
import com.hypixel.hytale.protocol.ToClientPacket;
import com.hypixel.hytale.protocol.packets.player.AddOrUpdateTriggerVolumeDisplay;
import com.hypixel.hytale.protocol.packets.player.DisplayDebug;
import com.hypixel.hytale.protocol.packets.player.RemoveTriggerVolumeDisplay;
import com.hypixel.hytale.protocol.packets.player.TriggerVolumeDisplayEntry;
import com.hypixel.hytale.protocol.packets.player.TriggerVolumeShapeType;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.PlayerUtil;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import dev.ehko.interactivecharacters.InteractiveCharactersPlugin;
import dev.ehko.interactivecharacters.model.TriggerDef;
import dev.ehko.interactivecharacters.npc.CharacterMarkerComponent;
import dev.ehko.interactivecharacters.runtime.NavState;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.joml.Vector3f;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DebugDisplaySystem extends EntityTickingSystem<EntityStore> {

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final Query<EntityStore> QUERY =
        (Query<EntityStore>) (Query) CharacterMarkerComponent.getComponentType();

    private static final long INTERVAL_MS = 200;
    private static final float[][] COLORS = {
        { 0.83f, 0.69f, 0.22f }, { 0.36f, 0.84f, 0.50f }, { 0.36f, 0.60f, 0.90f },
        { 0.88f, 0.42f, 0.42f }, { 0.70f, 0.45f, 0.90f } };

    private final Map<UUID, Long> lastSent = new ConcurrentHashMap<>();

    @Override
    @Nonnull
    public Query<EntityStore> getQuery() {
        return QUERY;
    }

    @Override
    public void tick(float dt,
                     int index,
                     @Nonnull ArchetypeChunk<EntityStore> chunk,
                     @Nonnull Store<EntityStore> store,
                     @Nonnull CommandBuffer<EntityStore> commandBuffer) {
        CharacterMarkerComponent marker = chunk.getComponent(index, CharacterMarkerComponent.getComponentType());
        if (marker == null) return;
        Ref<EntityStore> npcRef = chunk.getReferenceTo(index);
        if (npcRef == null || !npcRef.isValid()) return;
        UUIDComponent uuidC = store.getComponent(npcRef, UUIDComponent.getComponentType());
        if (uuidC == null || uuidC.getUuid() == null) return;

        UUID npc = uuidC.getUuid();
        Set<UUID> watchers = DebugState.get().watchers(npc);
        if (watchers.isEmpty()) return;

        long now = System.currentTimeMillis();
        Long last = lastSent.get(npc);
        if (last != null && now - last < INTERVAL_MS) return;
        lastSent.put(npc, now);

        TransformComponent t = store.getComponent(npcRef, TransformComponent.getComponentType());
        if (t == null) return;
        Vector3d pos = t.getPosition();

        List<TriggerDef> triggers = InteractiveCharactersPlugin.getInstance().data().triggers(npc.toString());
        int useCount = 0;
        int proxCount = 0;
        for (TriggerDef tr : triggers) {
            if (tr.isProximity()) proxCount++;
            else useCount++;
        }
        String name = (marker.getNamePlate() != null && !marker.getNamePlate().isBlank()) ? marker.getNamePlate() : "NPC";
        final String label = name + "   -   " + useCount + " use, " + proxCount + " prox";
        final NavState.Nav nav = NavState.get().get(npc.toString());
        final List<DisplayDebug> navLines = new ArrayList<>();
        Vector3d navTgt = null;
        if (nav != null && !nav.waypoints().isEmpty()) {
            List<Vector3d> wps = nav.waypoints();
            int nearest = 0;
            double best = Double.MAX_VALUE;
            for (int i = 0; i < wps.size(); i++) {
                double ddx = pos.x - wps.get(i).x;
                double ddz = pos.z - wps.get(i).z;
                double d = ddx * ddx + ddz * ddz;
                if (d < best) {
                    best = d;
                    nearest = i;
                }
            }
            List<Vector3d> route = new ArrayList<>();
            route.add(new Vector3d(pos.x, pos.y + 0.3, pos.z));
            for (int i = nearest + 1; i < wps.size(); i++) {
                Vector3d w = wps.get(i);
                route.add(new Vector3d(w.x, w.y + 0.3, w.z));
            }
            if (route.size() < 2) route.add(new Vector3d(nav.tx(), nav.ty() + 0.3, nav.tz()));
            Vector3f lime = new Vector3f(0.35f, 0.95f, 0.40f);
            for (int i = 0; i + 1 < route.size(); i++) {
                Vector3d a = route.get(i);
                Vector3d b = route.get(i + 1);
                if (a.distance(b) >= 0.05) navLines.add(navLine(a, b, lime, 0.45f));
            }
            navTgt = new Vector3d(nav.tx(), nav.ty(), nav.tz());
        }
        final Vector3d navTarget = navTgt;

        PlayerUtil.forEachPlayerThatCanSeeEntity(npcRef, (playerEntityRef, playerRef, accessor) -> {
            if (!watchers.contains(playerRef.getUuid())) return;
            Set<String> ids = new HashSet<>();

            String infoId = "ic_dbg_" + npc + "_info";
            send(playerRef, infoId, TriggerVolumeShapeType.Sphere, pos,
                new Vector3f(0.6f, 0.6f, 0.6f), new Vector3f(0.35f, 0.84f, 1.0f), 0.55f, label);
            ids.add(infoId);

            int ci = 0;
            for (TriggerDef tr : triggers) {
                if (!tr.isProximity() || tr.range <= 0f) continue;
                float[] c = COLORS[ci % COLORS.length];
                ci++;
                String id = "ic_dbg_" + npc + "_" + tr.id;
                send(playerRef, id, TriggerVolumeShapeType.Cylinder, pos,
                    new Vector3f(tr.range, tr.range, tr.range), new Vector3f(c[0], c[1], c[2]), 0.22f,
                    tr.name + "  (r" + fmt(tr.range) + ")");
                ids.add(id);
            }

            for (DisplayDebug line : navLines) {
                try {
                    playerRef.getPacketHandler().write((ToClientPacket) line);
                } catch (RuntimeException ignored) {
                }
            }
            if (navTarget != null) {
                String id = "ic_dbg_" + npc + "_navtgt";
                send(playerRef, id, TriggerVolumeShapeType.Sphere, navTarget,
                    new Vector3f(0.45f, 0.45f, 0.45f), new Vector3f(0.35f, 0.95f, 0.40f), 0.75f, "Nav target");
                ids.add(id);
            }

            for (String oldId : DebugState.get().shownVolumes(playerRef.getUuid(), npc)) {
                if (!ids.contains(oldId)) {
                    try {
                        playerRef.getPacketHandler().write((ToClientPacket) new RemoveTriggerVolumeDisplay(oldId));
                    } catch (RuntimeException ignored) {
                    }
                }
            }
            DebugState.get().setShownVolumes(playerRef.getUuid(), npc, ids);
        }, store);
    }

    private static void send(@Nonnull PlayerRef playerRef, @Nonnull String volumeId, @Nonnull TriggerVolumeShapeType shape,
                             @Nonnull Vector3d pos, @Nonnull Vector3f dims, @Nonnull Vector3f color, float opacity,
                             @Nonnull String name) {
        TriggerVolumeDisplayEntry e = new TriggerVolumeDisplayEntry();
        e.shapeType = shape;
        e.position = new Vector3f((float) pos.x, (float) pos.y, (float) pos.z);
        e.dimensions = dims;
        e.color = color;
        e.opacity = opacity;
        e.name = name;
        try {
            playerRef.getPacketHandler().write((ToClientPacket) new AddOrUpdateTriggerVolumeDisplay(volumeId, e));
        } catch (RuntimeException ignored) {
        }
    }

    @Nonnull
    private static DisplayDebug navLine(@Nonnull Vector3d start, @Nonnull Vector3d end, @Nonnull Vector3f color, float time) {
        double dx = end.x - start.x;
        double dy = end.y - start.y;
        double dz = end.z - start.z;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        Matrix4d m = new Matrix4d().identity();
        m.translate(start.x, start.y, start.z);
        m.rotate(-(Math.atan2(dz, dx) + Math.PI / 2.0), 0.0, 1.0, 0.0);
        m.rotate(-Math.atan2(Math.sqrt(dx * dx + dz * dz), dy), 1.0, 0.0, 0.0);
        m.translate(0.0, length / 2.0, 0.0);
        m.scale(0.12, length, 0.12);
        return new DisplayDebug(DebugShape.Cylinder, Matrix4dUtil.asFloatData(m), color, time, (byte) 0, null, 0.85f);
    }

    @Nonnull
    private static String fmt(float f) {
        return (f == Math.floor(f)) ? String.valueOf((int) f) : String.valueOf(f);
    }
}
