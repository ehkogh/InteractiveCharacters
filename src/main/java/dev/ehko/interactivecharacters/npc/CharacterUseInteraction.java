package dev.ehko.interactivecharacters.npc;

import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.InteractionState;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInstantInteraction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import dev.ehko.interactivecharacters.InteractiveCharactersPlugin;
import dev.ehko.interactivecharacters.model.InteractionProfile;
import dev.ehko.interactivecharacters.model.NodeGraph;
import dev.ehko.interactivecharacters.runtime.IcContext;
import dev.ehko.interactivecharacters.runtime.NodeRuntime;

import javax.annotation.Nonnull;
import java.util.logging.Level;

public final class CharacterUseInteraction extends SimpleInstantInteraction {

    public static final String ASSET_ID = "*Ic_CharacterUse";
    public static final String CODEC_ID = "InteractiveCharacters_CharacterUse";

    @Nonnull
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static final BuilderCodec<CharacterUseInteraction> CODEC = ((BuilderCodec.Builder) BuilderCodec
        .builder(CharacterUseInteraction.class, CharacterUseInteraction::new, SimpleInstantInteraction.CODEC)
        .documentation("Runs an Interactive Characters NPC's interaction profile on Use."))
        .build();

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    public CharacterUseInteraction(@Nonnull String id) {
        super(id);
    }

    protected CharacterUseInteraction() {
    }

    @Override
    protected void firstRun(@Nonnull InteractionType type,
                            @Nonnull InteractionContext context,
                            @Nonnull CooldownHandler cooldown) {
        CommandBuffer<EntityStore> cb = context.getCommandBuffer();
        if (cb == null) {
            context.getState().state = InteractionState.Failed;
            return;
        }

        Ref<EntityStore> sourceRef = context.getEntity();
        if (sourceRef == null || !sourceRef.isValid()) {
            context.getState().state = InteractionState.Failed;
            return;
        }
        PlayerRef player = cb.getComponent(sourceRef, PlayerRef.getComponentType());
        if (player == null) {
            context.getState().state = InteractionState.Failed;
            return;
        }

        Ref<EntityStore> targetRef = context.getTargetEntity();
        if (targetRef == null || !targetRef.isValid()) {
            context.getState().state = InteractionState.Failed;
            return;
        }
        CharacterMarkerComponent marker = cb.getComponent(targetRef, CharacterMarkerComponent.getComponentType());
        if (marker == null) {
            context.getState().state = InteractionState.Failed;
            return;
        }

        Store<EntityStore> store = sourceRef.getStore();
        if (store == null) {
            context.getState().state = InteractionState.Failed;
            return;
        }
        InteractiveCharactersPlugin plugin = InteractiveCharactersPlugin.getInstance();

        UUIDComponent uuid = cb.getComponent(targetRef, UUIDComponent.getComponentType());
        if (uuid != null && uuid.getUuid() != null) {
            String npcId = uuid.getUuid().toString();
            IcContext ctx = new IcContext(player, targetRef, store, plugin.flags(), plugin.data());

            if (plugin.data().hasManifest(npcId)) {
                for (var trigger : plugin.data().triggers(npcId)) {
                    if (!"use".equals(trigger.type)) continue;
                    if (!NodeRuntime.passes(ctx, trigger.rules)) continue;
                    NodeGraph graph = new NodeGraph(plugin.data().nodes(npcId, trigger.id));
                    if (graph.isEmpty()) continue;
                    try {
                        NodeRuntime.start(ctx, graph);
                    } catch (Throwable t) {
                        ((HytaleLogger.Api) LOGGER.at(Level.SEVERE).withCause(t))
                            .log("Node graph threw for player %s", player.getUsername());
                    }
                    return;
                }
                return;
            }

            NodeGraph graph = new NodeGraph(plugin.data().nodes(npcId, "use"));
            if (!graph.isEmpty()) {
                try {
                    NodeRuntime.start(ctx, graph);
                } catch (Throwable t) {
                    ((HytaleLogger.Api) LOGGER.at(Level.SEVERE).withCause(t))
                        .log("Node graph threw for player %s", player.getUsername());
                }
                return;
            }
        }

        String profileId = marker.getProfileId();
        if (profileId == null || profileId.isBlank()) return;
        InteractionProfile profile = plugin.data().profile(profileId);
        if (profile == null) {
            LOGGER.at(Level.WARNING).log("NPC %s references unknown profile '%s'", marker.getId(), profileId);
            return;
        }
        try {
            profile.run(new IcContext(player, targetRef, store, plugin.flags(), plugin.data()));
        } catch (Throwable t) {
            ((HytaleLogger.Api) LOGGER.at(Level.SEVERE).withCause(t))
                .log("Interaction profile '%s' threw for player %s", profileId, player.getUsername());
        }
    }
}
