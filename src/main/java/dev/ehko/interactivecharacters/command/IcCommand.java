package dev.ehko.interactivecharacters.command;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgumentType;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractCommandCollection;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import dev.ehko.interactivecharacters.IcPermissions;
import dev.ehko.interactivecharacters.InteractiveCharactersPlugin;
import dev.ehko.interactivecharacters.runtime.FlagStore;
import dev.ehko.interactivecharacters.ui.IcGuidePage;

import javax.annotation.Nonnull;
import java.awt.Color;

public final class IcCommand extends AbstractCommandCollection {

    public IcCommand() {
        super("ic", "Interactive Characters admin commands");
        addSubCommand(new ToolSub());
        addSubCommand(new DebugToolSub());
        addSubCommand(new ReloadSub());
        addSubCommand(new UiReloadSub());
        addSubCommand(new GuideSub());
        addSubCommand(new FlagCommand());
    }

    @Override
    protected boolean canGeneratePermission() {
        return false;
    }

    public static final class ReloadSub extends AbstractPlayerCommand {

        public ReloadSub() {
            super("reload", "Reload interaction profiles and dialogue trees from disk");
            requirePermission(IcPermissions.RELOAD);
        }

        @Override
        protected boolean canGeneratePermission() {
            return false;
        }

        @Override
        protected void execute(@Nonnull CommandContext ctx,
                               @Nonnull Store<EntityStore> store,
                               @Nonnull Ref<EntityStore> ref,
                               @Nonnull PlayerRef sender,
                               @Nonnull World world) {
            InteractiveCharactersPlugin.getInstance().data().load();
            ctx.sendMessage(Message.raw("Reloaded interaction profiles and dialogue trees.").color(Color.GREEN));
        }
    }

    public static final class UiReloadSub extends AbstractPlayerCommand {

        public UiReloadSub() {
            super("uireload", "Reload the editable UI files from <data>/UI and push them to players");
            requirePermission(IcPermissions.RELOAD);
        }

        @Override
        protected boolean canGeneratePermission() {
            return false;
        }

        @Override
        protected void execute(@Nonnull CommandContext ctx,
                               @Nonnull Store<EntityStore> store,
                               @Nonnull Ref<EntityStore> ref,
                               @Nonnull PlayerRef sender,
                               @Nonnull World world) {
            int n = InteractiveCharactersPlugin.getInstance().reloadUi();
            ctx.sendMessage(Message.raw("Reloaded " + n + " UI file" + (n == 1 ? "" : "s") + ".").color(Color.GREEN));
        }
    }

    public static final class FlagCommand extends AbstractCommandCollection {

        public FlagCommand() {
            super("flag", "Set / clear a variable (global / player / character)");
            requirePermission(IcPermissions.FLAG);
            addSubCommand(new GlobalSub());
            addSubCommand(new PlayerSub());
            addSubCommand(new CharacterSub());
        }

        @Override
        protected boolean canGeneratePermission() {
            return false;
        }

        private static void apply(@Nonnull CommandContext ctx, @Nonnull String scope,
                                  @Nonnull String key, @Nonnull String name, @Nonnull String value) {
            String n = name.trim();
            FlagStore flags = InteractiveCharactersPlugin.getInstance().flags();
            if (value.equalsIgnoreCase("clear")) {
                flags.clear(scope, key, n);
                ctx.sendMessage(Message.raw("Cleared " + scope + " variable '" + n + "'.").color(Color.GREEN));
            } else {
                flags.set(scope, key, n, value);
                ctx.sendMessage(Message.raw("Set " + scope + " variable '" + n + "' = " + value).color(Color.GREEN));
            }
        }

        public static final class GlobalSub extends AbstractPlayerCommand {

            private final RequiredArg<String> nameArg;
            private final RequiredArg<String> valueArg;

            public GlobalSub() {
                super("global", "Set / clear a server-wide variable");
                requirePermission(IcPermissions.FLAG);
                this.nameArg = withRequiredArg("name", "variable name", ArgTypes.STRING);
                this.valueArg = withRequiredArg("value", "value to set, or \"clear\" to remove", ArgTypes.STRING);
            }

            @Override
            protected boolean canGeneratePermission() {
                return false;
            }

            @Override
            protected void execute(@Nonnull CommandContext ctx,
                                   @Nonnull Store<EntityStore> store,
                                   @Nonnull Ref<EntityStore> ref,
                                   @Nonnull PlayerRef sender,
                                   @Nonnull World world) {
                apply(ctx, "global", "", ctx.get(nameArg), ctx.get(valueArg));
            }
        }

        public static final class PlayerSub extends AbstractPlayerCommand {

            private final RequiredArg<PlayerRef> playerArg;
            private final RequiredArg<String> nameArg;
            private final RequiredArg<String> valueArg;

            public PlayerSub() {
                super("player", "Set / clear a player's variable");
                requirePermission(IcPermissions.FLAG);
                this.playerArg = withRequiredArg("player", "target player", (ArgumentType) ArgTypes.PLAYER_REF);
                this.nameArg = withRequiredArg("name", "variable name", ArgTypes.STRING);
                this.valueArg = withRequiredArg("value", "value to set, or \"clear\" to remove", ArgTypes.STRING);
            }

            @Override
            protected boolean canGeneratePermission() {
                return false;
            }

            @Override
            protected void execute(@Nonnull CommandContext ctx,
                                   @Nonnull Store<EntityStore> store,
                                   @Nonnull Ref<EntityStore> ref,
                                   @Nonnull PlayerRef sender,
                                   @Nonnull World world) {
                PlayerRef target = ctx.get(playerArg);
                if (target == null) {
                    ctx.sendMessage(Message.raw("That player is not online.").color(Color.YELLOW));
                    return;
                }
                apply(ctx, "player", target.getUuid().toString(), ctx.get(nameArg), ctx.get(valueArg));
            }
        }

        public static final class CharacterSub extends AbstractPlayerCommand {

            private final RequiredArg<String> uuidArg;
            private final RequiredArg<String> nameArg;
            private final RequiredArg<String> valueArg;

            public CharacterSub() {
                super("character", "Set / clear an NPC's character variable");
                requirePermission(IcPermissions.FLAG);
                this.uuidArg = withRequiredArg("uuid", "NPC uuid (from the editor id line)", ArgTypes.STRING);
                this.nameArg = withRequiredArg("name", "variable name", ArgTypes.STRING);
                this.valueArg = withRequiredArg("value", "value to set, or \"clear\" to remove", ArgTypes.STRING);
            }

            @Override
            protected boolean canGeneratePermission() {
                return false;
            }

            @Override
            protected void execute(@Nonnull CommandContext ctx,
                                   @Nonnull Store<EntityStore> store,
                                   @Nonnull Ref<EntityStore> ref,
                                   @Nonnull PlayerRef sender,
                                   @Nonnull World world) {
                String uuid = ctx.get(uuidArg).trim();
                if (uuid.isEmpty()) {
                    ctx.sendMessage(Message.raw("Provide the NPC uuid (see the editor's id line).").color(Color.YELLOW));
                    return;
                }
                apply(ctx, "character", uuid, ctx.get(nameArg), ctx.get(valueArg));
            }
        }
    }

    public static final class GuideSub extends AbstractPlayerCommand {

        public GuideSub() {
            super("guide", "Open the Interactive Characters guide");
            requirePermission(IcPermissions.GUIDE);
        }

        @Override
        protected boolean canGeneratePermission() {
            return false;
        }

        @Override
        protected void execute(@Nonnull CommandContext ctx,
                               @Nonnull Store<EntityStore> store,
                               @Nonnull Ref<EntityStore> ref,
                               @Nonnull PlayerRef sender,
                               @Nonnull World world) {
            IcGuidePage.open(sender);
        }
    }

    public static final class ToolSub extends AbstractPlayerCommand {

        public ToolSub() {
            super("tool", "Receive the Character Editor tool: right-click an NPC to edit it");
            requirePermission(IcPermissions.TOOL);
        }

        @Override
        protected boolean canGeneratePermission() {
            return false;
        }

        @SuppressWarnings("removal")
        @Override
        protected void execute(@Nonnull CommandContext ctx,
                               @Nonnull Store<EntityStore> store,
                               @Nonnull Ref<EntityStore> ref,
                               @Nonnull PlayerRef sender,
                               @Nonnull World world) {
            Player player = store.getComponent(ref, Player.getComponentType());
            if (player == null) {
                ctx.sendMessage(Message.raw("Could not resolve your player entity.").color(Color.RED));
                return;
            }
            player.getInventory().getHotbar().addItemStack(
                new ItemStack(InteractiveCharactersPlugin.EDITOR_TOOL_ITEM, 1));
            ctx.sendMessage(Message.raw("Character Editor tool added to your hotbar. Right-click an NPC to edit it.")
                .color(Color.GREEN));
        }
    }

    public static final class DebugToolSub extends AbstractPlayerCommand {

        public DebugToolSub() {
            super("debugtool", "Receive the Entity Debug tool: right-click an NPC to toggle debug overlays");
            requirePermission(IcPermissions.DEBUG);
        }

        @Override
        protected boolean canGeneratePermission() {
            return false;
        }

        @SuppressWarnings("removal")
        @Override
        protected void execute(@Nonnull CommandContext ctx,
                               @Nonnull Store<EntityStore> store,
                               @Nonnull Ref<EntityStore> ref,
                               @Nonnull PlayerRef sender,
                               @Nonnull World world) {
            Player player = store.getComponent(ref, Player.getComponentType());
            if (player == null) {
                ctx.sendMessage(Message.raw("Could not resolve your player entity.").color(Color.RED));
                return;
            }
            player.getInventory().getHotbar().addItemStack(
                new ItemStack(InteractiveCharactersPlugin.DEBUG_TOOL_ITEM, 1));
            ctx.sendMessage(Message.raw("Entity Debug tool added to your hotbar. Right-click an NPC to toggle debug overlays.")
                .color(Color.GREEN));
        }
    }

}
