package dev.ehko.interactivecharacters.tool;

import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.ToClientPacket;
import com.hypixel.hytale.protocol.packets.player.RemoveTriggerVolumeDisplay;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInteraction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.entities.NPCEntity;
import com.hypixel.hytale.server.npc.role.RoleDebugFlags;
import dev.ehko.interactivecharacters.IcPermissions;
import dev.ehko.interactivecharacters.debug.DebugState;

import javax.annotation.Nonnull;
import java.awt.Color;
import java.util.EnumSet;
import java.util.UUID;

public final class ToggleDebugInteraction extends SimpleInteraction {

    public static final String CODEC_ID = "InteractiveCharacters_ToggleDebug";

    public static final BuilderCodec<ToggleDebugInteraction> CODEC =
        BuilderCodec.builder(ToggleDebugInteraction.class, ToggleDebugInteraction::new).build();

    private static final EnumSet<RoleDebugFlags> AI_DEBUG = EnumSet.of(
        RoleDebugFlags.VisPath, RoleDebugFlags.VisMarkedTargets, RoleDebugFlags.VisSensorRanges);

    public ToggleDebugInteraction() {
    }

    @Override
    public void handle(@Nonnull Ref<EntityStore> ref,
                       boolean firstRun,
                       float time,
                       @Nonnull InteractionType type,
                       @Nonnull InteractionContext interactionContext) {
        super.handle(ref, firstRun, time, type, interactionContext);
        if (!firstRun) return;

        Store<EntityStore> store = ref.getStore();
        if (store == null) return;
        PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
        if (playerRef == null) return;
        if (!playerRef.hasPermission(IcPermissions.DEBUG)) {
            playerRef.sendMessage(Message.raw("You don't have permission to use the debug tool.").color(Color.RED));
            return;
        }

        Ref<EntityStore> target = interactionContext.getTargetEntity();
        if (target == null || !target.isValid()) {
            playerRef.sendMessage(Message.raw("Point at an entity and right-click to toggle debug.").color(Color.YELLOW));
            return;
        }
        UUIDComponent uuidC = store.getComponent(target, UUIDComponent.getComponentType());
        if (uuidC == null || uuidC.getUuid() == null) {
            playerRef.sendMessage(Message.raw("That entity has no id to debug.").color(Color.YELLOW));
            return;
        }

        UUID npc = uuidC.getUuid();
        UUID player = playerRef.getUuid();
        NPCEntity npcEntity = store.getComponent(target, NPCEntity.getComponentType());

        boolean on = DebugState.get().toggle(player, npc);
        int watchers = DebugState.get().watchers(npc).size();
        if (on) {
            if (watchers == 1 && npcEntity != null) {
                try {
                    npcEntity.setRoleDebugFlags(AI_DEBUG.clone());
                } catch (RuntimeException ignored) {
                }
            }
            playerRef.sendMessage(Message.raw("Debug ON Right-click again to stop.")
                .color(new Color(0x55D6FF)));
        } else {
            for (String volId : DebugState.get().shownVolumes(player, npc)) {
                try {
                    playerRef.getPacketHandler().write((ToClientPacket) new RemoveTriggerVolumeDisplay(volId));
                } catch (RuntimeException ignored) {
                }
            }
            DebugState.get().clearShown(player, npc);
            if (watchers == 0 && npcEntity != null) {
                try {
                    npcEntity.setRoleDebugFlags(EnumSet.noneOf(RoleDebugFlags.class));
                } catch (RuntimeException ignored) {
                }
            }
            playerRef.sendMessage(Message.raw("Debug OFF.").color(Color.YELLOW));
        }
    }
}
