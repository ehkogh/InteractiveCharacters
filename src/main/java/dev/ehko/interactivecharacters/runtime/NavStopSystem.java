package dev.ehko.interactivecharacters.runtime;

import com.hypixel.hytale.builtin.path.path.TransientPath;
import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.entities.NPCEntity;
import dev.ehko.interactivecharacters.npc.CharacterMarkerComponent;
import org.joml.Vector3d;

import javax.annotation.Nonnull;

public final class NavStopSystem extends EntityTickingSystem<EntityStore> {

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final Query<EntityStore> QUERY =
        (Query<EntityStore>) (Query) CharacterMarkerComponent.getComponentType();

    private static final double ARRIVAL_SQ = 1.6 * 1.6;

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
        Ref<EntityStore> ref = chunk.getReferenceTo(index);
        if (ref == null || !ref.isValid()) return;
        UUIDComponent uuidC = store.getComponent(ref, UUIDComponent.getComponentType());
        if (uuidC == null || uuidC.getUuid() == null) return;
        String uuid = uuidC.getUuid().toString();

        NavState.Nav nav = NavState.get().get(uuid);
        if (nav == null) return;

        boolean stop = System.currentTimeMillis() > nav.deadlineMs();
        if (!stop) {
            TransformComponent t = store.getComponent(ref, TransformComponent.getComponentType());
            if (t == null) {
                NavState.get().clear(uuid);
                return;
            }
            Vector3d p = t.getPosition();
            double dx = p.x - nav.tx();
            double dz = p.z - nav.tz();
            stop = (dx * dx + dz * dz) <= ARRIVAL_SQ;
        }
        if (stop) {
            NPCEntity npc = store.getComponent(ref, NPCEntity.getComponentType());
            if (npc != null) {
                try {
                    npc.getPathManager().setTransientPath(new TransientPath());
                } catch (RuntimeException ignored) {
                }
            }
            NavState.get().clear(uuid);
        }
    }
}
