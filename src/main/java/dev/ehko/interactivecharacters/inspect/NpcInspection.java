package dev.ehko.interactivecharacters.inspect;

import com.hypixel.hytale.component.Archetype;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.asset.type.model.config.Model;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent;
import com.hypixel.hytale.server.core.modules.entity.component.ModelComponent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.entities.NPCEntity;
import dev.ehko.interactivecharacters.npc.CharacterMarkerComponent;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public final class NpcInspection {

    public final String name;
    public final String modelId;
    public final String entityId;
    public final String roleName;
    public final boolean managed;
    public final String profileId;
    public final String defaultAnimation;
    public final List<String> components;
    public final float scale;

    private NpcInspection(String name, String modelId, String entityId, String roleName,
                          boolean managed, String profileId, String defaultAnimation,
                          List<String> components, float scale) {
        this.name = name;
        this.modelId = modelId;
        this.entityId = entityId;
        this.roleName = roleName;
        this.managed = managed;
        this.profileId = profileId;
        this.defaultAnimation = defaultAnimation;
        this.components = components;
        this.scale = scale;
    }

    @Nonnull
    public static NpcInspection of(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> target) {
        List<String> names = new ArrayList<>();
        Archetype<EntityStore> arch = store.getArchetype(target);
        for (int i = arch.getMinIndex(); i < arch.length(); i++) {
            ComponentType<EntityStore, ?> ct = arch.get(i);
            if (ct != null) {
                names.add(ct.getTypeClass().getSimpleName());
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);

        NPCEntity npc = npc(store, target);
        String roleName = (npc != null && npc.getRoleName() != null) ? npc.getRoleName() : "";

        CharacterMarkerComponent marker = store.getComponent(target, CharacterMarkerComponent.getComponentType());
        boolean managed = marker != null;
        String nameplate = managed ? marker.getNamePlate() : "";
        String profileId = managed ? marker.getProfileId() : "";
        String defaultAnimation = managed ? marker.getDefaultAnimation() : "";

        ModelComponent model = store.getComponent(target, ModelComponent.getComponentType());
        Model modelAsset = (model != null) ? model.getModel() : null;
        String mid = (modelAsset != null) ? modelAsset.getModelAssetId() : null;
        String modelId = (mid != null && !mid.isBlank()) ? mid : "(unknown)";

        UUIDComponent uuid = store.getComponent(target, UUIDComponent.getComponentType());
        String entityId = (uuid != null && uuid.getUuid() != null) ? uuid.getUuid().toString() : "(no uuid)";

        EntityScaleComponent scaleComp = store.getComponent(target, EntityScaleComponent.getComponentType());
        float scale = (scaleComp != null) ? scaleComp.getScale() : 1.0f;

        String name = !nameplate.isBlank() ? nameplate
            : !roleName.isBlank() ? roleName
            : "(unnamed)";

        return new NpcInspection(name, modelId, entityId, roleName, managed, profileId, defaultAnimation, names, scale);
    }

    @Nullable
    public static NPCEntity npc(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> target) {
        ComponentType<EntityStore, NPCEntity> type = NPCEntity.getComponentType();
        return (type == null) ? null : store.getComponent(target, type);
    }
}
