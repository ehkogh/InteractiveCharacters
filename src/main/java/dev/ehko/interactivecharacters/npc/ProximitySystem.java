package dev.ehko.interactivecharacters.npc;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.PlayerUtil;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import dev.ehko.interactivecharacters.InteractiveCharactersPlugin;
import dev.ehko.interactivecharacters.model.NodeGraph;
import dev.ehko.interactivecharacters.model.TriggerDef;
import dev.ehko.interactivecharacters.runtime.IcContext;
import dev.ehko.interactivecharacters.runtime.NodeRuntime;
import org.joml.Vector3d;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class ProximitySystem extends EntityTickingSystem<EntityStore> {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final Query<EntityStore> QUERY =
        (Query<EntityStore>) (Query) CharacterMarkerComponent.getComponentType();

    private final Map<String, Set<UUID>> inside = new ConcurrentHashMap<>();
    private final Map<String, Long> lastFired = new ConcurrentHashMap<>();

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
        TransformComponent npcT = store.getComponent(npcRef, TransformComponent.getComponentType());
        UUIDComponent npcUuidC = store.getComponent(npcRef, UUIDComponent.getComponentType());
        if (npcT == null || npcUuidC == null || npcUuidC.getUuid() == null) return;

        String npcId = npcUuidC.getUuid().toString();
        Vector3d npcPos = npcT.getPosition();
        long nowMs = System.currentTimeMillis();
        InteractiveCharactersPlugin plugin = InteractiveCharactersPlugin.getInstance();

        List<TriggerDef> manifest = plugin.data().triggersView(npcId);
        if (manifest == null) {
            legacyTick(marker, npcRef, store, npcId, npcPos, nowMs, plugin);
            return;
        }

        List<TriggerDef> prox = new ArrayList<>();
        double maxR2 = 0;
        for (TriggerDef t : manifest) {
            if (t.isProximity() && t.range > 0f) {
                prox.add(t);
                maxR2 = Math.max(maxR2, (double) t.range * t.range);
            }
        }
        if (prox.isEmpty()) return;

        Map<String, Set<UUID>> now = new java.util.HashMap<>();
        for (TriggerDef t : prox) now.put(t.id, ConcurrentHashMap.newKeySet());
        final double maxRangeSq = maxR2;

        PlayerUtil.forEachPlayerThatCanSeeEntity(npcRef, (playerEntityRef, playerRef, accessor) -> {
            if (playerEntityRef == null || !playerEntityRef.isValid()) return;
            TransformComponent pT = store.getComponent(playerEntityRef, TransformComponent.getComponentType());
            if (pT == null) return;
            double d2 = npcPos.distanceSquared(pT.getPosition());
            if (d2 > maxRangeSq) return;

            UUID pid = playerRef.getUuid();
            IcContext ctx = null;
            for (TriggerDef t : prox) {
                if (d2 > (double) t.range * t.range) continue;
                now.get(t.id).add(pid);

                String insideKey = npcId + "|" + t.id;
                if (inside.getOrDefault(insideKey, Set.of()).contains(pid)) continue;

                String cdKey = insideKey + "|" + pid;
                Long lf = lastFired.get(cdKey);
                if (lf != null && nowMs - lf < (long) (t.cooldown * 1000f)) continue;

                NodeGraph graph = new NodeGraph(plugin.data().nodes(npcId, t.id));
                if (graph.isEmpty()) continue;
                if (ctx == null) ctx = new IcContext(playerRef, npcRef, store, plugin.flags(), plugin.data());
                if (!NodeRuntime.passes(ctx, t.rules)) continue;

                lastFired.put(cdKey, nowMs);
                fire(ctx, graph);
            }
        }, store);

        for (TriggerDef t : prox) {
            String insideKey = npcId + "|" + t.id;
            Set<UUID> s = now.get(t.id);
            if (s.isEmpty()) inside.remove(insideKey);
            else inside.put(insideKey, s);
        }
    }

    private void legacyTick(@Nonnull CharacterMarkerComponent marker, @Nonnull Ref<EntityStore> npcRef,
                            @Nonnull Store<EntityStore> store, @Nonnull String npcId, @Nonnull Vector3d npcPos,
                            long nowMs, @Nonnull InteractiveCharactersPlugin plugin) {
        float range = marker.getProximityRange();
        if (range <= 0f) return;
        double r2 = (double) range * range;
        long cooldownMs = (long) (marker.getProximityCooldown() * 1000f);
        String insideKey = npcId + "|proximity";
        Set<UUID> prev = inside.getOrDefault(insideKey, Set.of());
        Set<UUID> now = ConcurrentHashMap.newKeySet();
        NodeGraph[] graph = new NodeGraph[1];

        PlayerUtil.forEachPlayerThatCanSeeEntity(npcRef, (playerEntityRef, playerRef, accessor) -> {
            if (playerEntityRef == null || !playerEntityRef.isValid()) return;
            TransformComponent pT = store.getComponent(playerEntityRef, TransformComponent.getComponentType());
            if (pT == null || npcPos.distanceSquared(pT.getPosition()) > r2) return;
            UUID pid = playerRef.getUuid();
            now.add(pid);
            if (prev.contains(pid)) return;
            String cdKey = insideKey + "|" + pid;
            Long lf = lastFired.get(cdKey);
            if (lf != null && nowMs - lf < cooldownMs) return;
            if (graph[0] == null) graph[0] = new NodeGraph(plugin.data().nodes(npcId, "proximity"));
            if (graph[0].isEmpty()) return;
            lastFired.put(cdKey, nowMs);
            fire(new IcContext(playerRef, npcRef, store, plugin.flags(), plugin.data()), graph[0]);
        }, store);

        if (now.isEmpty()) inside.remove(insideKey);
        else inside.put(insideKey, now);
    }

    private void fire(@Nonnull IcContext ctx, @Nonnull NodeGraph graph) {
        try {
            NodeRuntime.start(ctx, graph, false);
        } catch (Throwable t) {
            ((HytaleLogger.Api) LOGGER.at(Level.WARNING).withCause(t)).log("Proximity graph threw");
        }
    }
}
