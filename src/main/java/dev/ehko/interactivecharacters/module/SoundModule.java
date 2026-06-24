package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/** The sound node: play a sound event at the NPC, for everyone nearby or just the interacting player. */
public final class SoundModule implements NodeModule {

    @Nonnull @Override public String type() { return "sound"; }
    @Nonnull @Override public String label() { return "Sound"; }
    @Nonnull @Override public String color() { return "#E08FB0"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Pink"; }
    @Nonnull @Override public String description() { return "Play a sound event at the NPC. Private plays only for the interacting player."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(
            ModuleField.searchable("sound", "Sound", "sounds"),
            ModuleField.dropdown("mode", "Heard by", List.of(
                new String[]{"everyone", "Everyone nearby"},
                new String[]{"private", "This player only"})));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        if ("private".equals(node.str("mode"))) ctx.playSoundFor(node.str("sound"));
        else ctx.playSound(node.str("sound"));
        return node.next();
    }
}
