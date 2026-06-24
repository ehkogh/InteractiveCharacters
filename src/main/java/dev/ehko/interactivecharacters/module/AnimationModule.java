package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/** The animation node: play / stop an animation, for everyone or privately for the interacting player. */
public final class AnimationModule implements NodeModule {

    @Nonnull @Override public String type() { return "animation"; }
    @Nonnull @Override public String label() { return "Animation"; }
    @Nonnull @Override public String color() { return "#5AC8E0"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Cyan"; }
    @Nonnull @Override public String description() { return "Play or stop an animation on the NPC. Private modes affect only the interacting player."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(
            ModuleField.dropdown("mode", "Mode", List.of(
                new String[]{"play", "Play (everyone)"},
                new String[]{"stop", "Stop (everyone)"},
                new String[]{"private", "Play (this player only)"},
                new String[]{"stop_private", "Stop (this player only)"})),
            ModuleField.searchable("animation", "Animation", "animations"),
            ModuleField.dropdown("slot", "Slot", List.of(
                new String[]{"Status", "Status"},
                new String[]{"Action", "Action"},
                new String[]{"Emote", "Emote"},
                new String[]{"Face", "Face"},
                new String[]{"Movement", "Movement"})));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        switch (node.str("mode")) {
            case "stop" -> ctx.clearAnimation(node.str("slot"));
            case "private" -> {
                ctx.clearAnimationFor("Status");
                ctx.playAnimationFor(node.str("animation"), node.str("slot"));
            }
            case "stop_private" -> {
                ctx.clearAnimationFor(node.str("slot"));
                ctx.restoreDefaultAnimationFor();
            }
            default -> ctx.playAnimation(node.str("animation"), node.str("slot"));
        }
        return node.next();
    }
}
