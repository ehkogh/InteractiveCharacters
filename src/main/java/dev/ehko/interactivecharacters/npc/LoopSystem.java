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
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class LoopSystem extends EntityTickingSystem<EntityStore> {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final Query<EntityStore> QUERY =
        (Query<EntityStore>) (Query) CharacterMarkerComponent.getComponentType();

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
        if (chunk.getComponent(index, CharacterMarkerComponent.getComponentType()) == null) return;
        Ref<EntityStore> npcRef = chunk.getReferenceTo(index);
        if (npcRef == null || !npcRef.isValid()) return;
        TransformComponent npcT = store.getComponent(npcRef, TransformComponent.getComponentType());
        UUIDComponent npcUuidC = store.getComponent(npcRef, UUIDComponent.getComponentType());
        if (npcT == null || npcUuidC == null || npcUuidC.getUuid() == null) return;

        String npcId = npcUuidC.getUuid().toString();
        long nowMs = System.currentTimeMillis();
        InteractiveCharactersPlugin plugin = InteractiveCharactersPlugin.getInstance();
        List<TriggerDef> manifest = plugin.data().triggersView(npcId);
        if (manifest == null) return;

        List<TriggerDef> due = new ArrayList<>();
        for (TriggerDef t : manifest) {
            if (!t.isLoop()) continue;
            long periodMs = (long) (Math.max(0.1f, t.interval) * 1000f);
            Long lf = lastFired.get(npcId + "|" + t.id);
            if (lf == null || nowMs - lf >= periodMs) due.add(t);
        }
        if (due.isEmpty()) return;

        Vector3d npcPos = npcT.getPosition();
        PlayerRef[] nearest = { null };
        double[] bestD2 = { Double.MAX_VALUE };
        PlayerUtil.forEachPlayerThatCanSeeEntity(npcRef, (playerEntityRef, playerRef, accessor) -> {
            if (playerEntityRef == null || !playerEntityRef.isValid()) return;
            TransformComponent pT = store.getComponent(playerEntityRef, TransformComponent.getComponentType());
            if (pT == null) return;
            double d2 = npcPos.distanceSquared(pT.getPosition());
            if (d2 < bestD2[0]) {
                bestD2[0] = d2;
                nearest[0] = playerRef;
            }
        }, store);
        if (nearest[0] == null) return;

        IcContext ctx = new IcContext(nearest[0], npcRef, store, plugin.flags(), plugin.data());
        for (TriggerDef t : due) {
            lastFired.put(npcId + "|" + t.id, nowMs);
            NodeGraph graph = new NodeGraph(plugin.data().nodes(npcId, t.id));
            if (graph.isEmpty()) continue;
            if (!NodeRuntime.passes(ctx, t.rules)) continue;
            try {
                NodeRuntime.start(ctx, graph, false);
            } catch (Throwable e) {
                ((HytaleLogger.Api) LOGGER.at(Level.WARNING).withCause(e)).log("Loop graph threw");
            }
        }
    }
}
