package dev.ehko.interactivecharacters.npc;

import com.hypixel.hytale.component.ArchetypeChunk;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.tick.EntityTickingSystem;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.modules.entity.component.ActiveAnimationComponent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

public final class DefaultAnimationSystem extends EntityTickingSystem<EntityStore> {

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final Query<EntityStore> QUERY =
        (Query<EntityStore>) (Query) CharacterMarkerComponent.getComponentType();

    private static final int STATUS = AnimationSlot.Status.ordinal();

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
        String animation = marker.getDefaultAnimation();
        if (animation == null || animation.isBlank()) return;

        ActiveAnimationComponent anim = chunk.getComponent(index, ActiveAnimationComponent.getComponentType());
        if (anim == null) return;
        String[] active = anim.getActiveAnimations();
        if (active.length <= STATUS || active[STATUS] != null) return;

        Ref<EntityStore> ref = chunk.getReferenceTo(index);
        if (ref == null || !ref.isValid()) return;
        anim.setPlayingAnimation(AnimationSlot.Status, animation);
        AnimationUtils.playAnimation(ref, AnimationSlot.Status, animation, true, store);
    }
}
