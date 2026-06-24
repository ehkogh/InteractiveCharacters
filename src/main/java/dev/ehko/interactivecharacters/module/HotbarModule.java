package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/** The hotbar node: switch which hotbar slot the NPC is holding. */
public final class HotbarModule implements NodeModule {

    @Nonnull @Override public String type() { return "hotbar"; }
    @Nonnull @Override public String label() { return "Held item"; }
    @Nonnull @Override public String color() { return "#9AB0C0"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Gray_Light"; }
    @Nonnull @Override public String description() { return "Switch which hotbar slot (0-based) the NPC is holding."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(ModuleField.dynamic("slot", "Hotbar slot", "hotbar"));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        ctx.setHeldSlot(node.i("slot", 0));
        return node.next();
    }
}
