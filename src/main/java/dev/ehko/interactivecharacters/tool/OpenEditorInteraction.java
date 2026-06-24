package dev.ehko.interactivecharacters.tool;

import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInteraction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.entities.NPCEntity;
import dev.ehko.interactivecharacters.IcPermissions;
import dev.ehko.interactivecharacters.inspect.NpcInspection;
import dev.ehko.interactivecharacters.ui.CharacterEditorPage;

import javax.annotation.Nonnull;
import java.awt.Color;

public final class OpenEditorInteraction extends SimpleInteraction {

    public static final String CODEC_ID = "InteractiveCharacters_OpenEditor";

    public static final BuilderCodec<OpenEditorInteraction> CODEC =
        BuilderCodec.builder(OpenEditorInteraction.class, OpenEditorInteraction::new).build();

    public OpenEditorInteraction() {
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
        Player player = store.getComponent(ref, Player.getComponentType());
        if (playerRef == null || player == null) return;
        if (!playerRef.hasPermission(IcPermissions.TOOL)) {
            playerRef.sendMessage(Message.raw("You don't have permission to use the editor tool.").color(Color.RED));
            return;
        }

        Ref<EntityStore> target = interactionContext.getTargetEntity();
        if (target == null || !target.isValid()) {
            playerRef.sendMessage(Message.raw("Point at an NPC and right-click to edit it.").color(Color.YELLOW));
            return;
        }

        NPCEntity npc = NpcInspection.npc(store, target);
        if (npc == null) {
            playerRef.sendMessage(Message.raw("That entity isn't an NPC.").color(Color.YELLOW));
            return;
        }

        NpcInspection inspection = NpcInspection.of(store, target);
        player.getPageManager().openCustomPage(ref, store, new CharacterEditorPage(playerRef, target, inspection));
    }
}
