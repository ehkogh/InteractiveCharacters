package dev.ehko.interactivecharacters.npc;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.modules.entity.component.Interactable;
import com.hypixel.hytale.server.core.modules.interaction.Interactions;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

public final class EnsureCharacterInteractionsSystem extends EntityTickingSystem<EntityStore> {

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final Query<EntityStore> QUERY =
        (Query<EntityStore>) (Query) CharacterMarkerComponent.getComponentType();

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

        Interactions interactions = chunk.getComponent(index, Interactions.getComponentType());
        if (interactions == null) {
            Ref<EntityStore> ref = chunk.getReferenceTo(index);
            if (ref == null || !ref.isValid()) return;
            store.ensureComponent(ref, Interactable.getComponentType());
            store.ensureComponent(ref, Interactions.getComponentType());
            Interactions installed = store.getComponent(ref, Interactions.getComponentType());
            if (installed != null) {
                installed.setInteractionId(InteractionType.Use, CharacterUseInteraction.ASSET_ID);
            }
            return;
        }
        if (!CharacterUseInteraction.ASSET_ID.equals(interactions.getInteractionId(InteractionType.Use))) {
            interactions.setInteractionId(InteractionType.Use, CharacterUseInteraction.ASSET_ID);
        }
    }
}
