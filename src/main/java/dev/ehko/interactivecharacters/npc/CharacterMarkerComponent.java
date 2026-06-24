package dev.ehko.interactivecharacters.npc;

import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.codec.codecs.simple.BooleanCodec;
import com.hypixel.hytale.codec.codecs.simple.FloatCodec;
import com.hypixel.hytale.codec.codecs.simple.StringCodec;
import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.Component;
import com.hypixel.hytale.component.ComponentRegistryProxy;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.modules.entity.component.Interactable;
import com.hypixel.hytale.server.core.modules.interaction.Interactions;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.entities.NPCEntity;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Objects;
import java.util.UUID;

public final class CharacterMarkerComponent implements Component<EntityStore> {

    public static final String COMPONENT_ID = "dev.ehko.interactivecharacters.Character";

    private static final StringCodec STRING_CODEC = new StringCodec();
    private static final BooleanCodec BOOL_CODEC = new BooleanCodec();
    private static final FloatCodec FLOAT_CODEC = new FloatCodec();

    public static final BuilderCodec<CharacterMarkerComponent> CODEC = BuilderCodec
        .builder(CharacterMarkerComponent.class, CharacterMarkerComponent::new)
        .append(new KeyedCodec<>("Id", STRING_CODEC),
            CharacterMarkerComponent::setId, CharacterMarkerComponent::getId).add()
        .append(new KeyedCodec<>("ProfileId", STRING_CODEC),
            CharacterMarkerComponent::setProfileId, CharacterMarkerComponent::getProfileId).add()
        .append(new KeyedCodec<>("NamePlate", STRING_CODEC),
            CharacterMarkerComponent::setNamePlate, CharacterMarkerComponent::getNamePlate).add()
        .append(new KeyedCodec<>("NamePlateVisible", BOOL_CODEC),
            CharacterMarkerComponent::setNamePlateVisibleBoxed, CharacterMarkerComponent::getNamePlateVisibleBoxed).add()
        .append(new KeyedCodec<>("DefaultAnimation", STRING_CODEC),
            CharacterMarkerComponent::setDefaultAnimation, CharacterMarkerComponent::getDefaultAnimation).add()
        .append(new KeyedCodec<>("ProximityRange", FLOAT_CODEC),
            CharacterMarkerComponent::setProximityRange, CharacterMarkerComponent::getProximityRange).add()
        .append(new KeyedCodec<>("ProximityCooldown", FLOAT_CODEC),
            CharacterMarkerComponent::setProximityCooldown, CharacterMarkerComponent::getProximityCooldown).add()
        .append(new KeyedCodec<>("SavedRole", STRING_CODEC),
            CharacterMarkerComponent::setSavedRole, CharacterMarkerComponent::getSavedRole).add()
        .append(new KeyedCodec<>("Configured", BOOL_CODEC),
            CharacterMarkerComponent::setConfiguredBoxed, CharacterMarkerComponent::getConfiguredBoxed).add()
        .build();

    private static volatile ComponentType<EntityStore, CharacterMarkerComponent> TYPE;

    public static void register(@Nonnull ComponentRegistryProxy<EntityStore> registry) {
        if (TYPE != null) return;
        TYPE = registry.registerComponent(CharacterMarkerComponent.class, COMPONENT_ID, CODEC);
    }

    @Nonnull
    public static ComponentType<EntityStore, CharacterMarkerComponent> getComponentType() {
        ComponentType<EntityStore, CharacterMarkerComponent> t = TYPE;
        if (t == null) throw new IllegalStateException("CharacterMarkerComponent has not been registered yet");
        return t;
    }

    @Nonnull
    public static Ref<EntityStore> assign(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> ref,
                                          @Nonnull String profileId, @Nullable String nameplate) {
        if (!ref.isValid()) return ref;
        Ref<EntityStore> result = ref;

        CharacterMarkerComponent existing = store.getComponent(ref, getComponentType());
        if (existing != null) {
            existing.setProfileId(profileId);
            if (nameplate != null && !nameplate.isBlank()) existing.setNamePlate(nameplate);
        } else {
            CharacterMarkerComponent marker = new CharacterMarkerComponent();
            marker.setId(UUID.randomUUID().toString());
            marker.setProfileId(profileId);
            if (nameplate != null && !nameplate.isBlank()) marker.setNamePlate(nameplate);
            NPCEntity nativeNpc = store.getComponent(ref, NPCEntity.getComponentType());
            if (nativeNpc != null && nativeNpc.getRoleName() != null && !nativeNpc.getRoleName().isBlank()) {
                marker.setSavedRole(nativeNpc.getRoleName());
            }

            Holder<EntityStore> holder = store.removeEntity(ref, RemoveReason.REMOVE);
            holder.addComponent(getComponentType(), marker);
            if (holder.getComponent(Interactable.getComponentType()) == null) {
                holder.addComponent(Interactable.getComponentType(), Interactable.INSTANCE);
            }
            Interactions interactions = holder.getComponent(Interactions.getComponentType());
            if (interactions == null) {
                interactions = new Interactions();
                holder.addComponent(Interactions.getComponentType(), interactions);
            }
            interactions.setInteractionId(InteractionType.Use, CharacterUseInteraction.ASSET_ID);
            result = store.addEntity(holder, AddReason.SPAWN);
        }

        markNeedsSave(store, result);
        return result;
    }

    public static void clear(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> ref) {
        if (!ref.isValid()) return;
        CharacterMarkerComponent m = store.getComponent(ref, getComponentType());
        if (m != null) {
            m.setProfileId("");
            markNeedsSave(store, ref);
        }
    }

    private static void markNeedsSave(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> ref) {
        ComponentType<EntityStore, NPCEntity> npcType = NPCEntity.getComponentType();
        if (npcType == null) return;
        NPCEntity npc = store.getComponent(ref, npcType);
        if (npc != null) npc.markNeedsSave();
    }

    private String id = "";
    private String profileId = "";
    private String namePlate = "";
    private boolean namePlateVisible = true;
    private String defaultAnimation = "";
    private float proximityRange = 0f;
    private float proximityCooldown = 0f;
    private String savedRole = "";
    private boolean configured = false;

    public CharacterMarkerComponent() {
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = Objects.requireNonNullElse(id, ""); }

    public String getProfileId() { return profileId; }
    public void setProfileId(String profileId) { this.profileId = Objects.requireNonNullElse(profileId, ""); }

    public String getNamePlate() { return namePlate; }
    public void setNamePlate(String namePlate) { this.namePlate = Objects.requireNonNullElse(namePlate, ""); }

    public boolean isNamePlateVisible() { return namePlateVisible; }
    public void setNamePlateVisible(boolean v) { this.namePlateVisible = v; }
    Boolean getNamePlateVisibleBoxed() { return namePlateVisible; }
    void setNamePlateVisibleBoxed(Boolean v) { this.namePlateVisible = (v == null) || v; }

    public String getDefaultAnimation() { return defaultAnimation; }
    public void setDefaultAnimation(String a) { this.defaultAnimation = Objects.requireNonNullElse(a, ""); }

    public float getProximityRange() { return proximityRange; }
    public void setProximityRange(Float r) { this.proximityRange = (r == null) ? 0f : r; }

    public float getProximityCooldown() { return proximityCooldown; }
    public void setProximityCooldown(Float c) { this.proximityCooldown = (c == null) ? 0f : c; }

    public String getSavedRole() { return savedRole; }
    public void setSavedRole(String r) { this.savedRole = Objects.requireNonNullElse(r, ""); }

    public boolean isConfigured() { return configured; }
    public void setConfigured(boolean c) { this.configured = c; }
    Boolean getConfiguredBoxed() { return configured; }
    void setConfiguredBoxed(Boolean v) { this.configured = (v != null) && v; }

    @Nonnull
    @Override
    public Component<EntityStore> clone() {
        CharacterMarkerComponent c = new CharacterMarkerComponent();
        c.id = this.id;
        c.profileId = this.profileId;
        c.namePlate = this.namePlate;
        c.namePlateVisible = this.namePlateVisible;
        c.defaultAnimation = this.defaultAnimation;
        c.proximityRange = this.proximityRange;
        c.proximityCooldown = this.proximityCooldown;
        c.savedRole = this.savedRole;
        c.configured = this.configured;
        return c;
    }
}
