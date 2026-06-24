package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;
import dev.ehko.interactivecharacters.runtime.IcContext;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/** Sample module: switch the NPC's role / movement mode (a single dropdown field). */
public final class RoleModule implements NodeModule {

    @Nonnull @Override public String type() { return "role"; }
    @Nonnull @Override public String label() { return "Set role"; }
    @Nonnull @Override public String color() { return "#A88BD0"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Purple_Light"; }
    @Nonnull @Override public String description() { return "Switch the NPC's role / movement mode at runtime."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(ModuleField.other("role", "Switch to", List.of(
            new String[]{"original", "Original (entity AI)"},
            new String[]{"controllable", "Controllable (forced nav)"},
            new String[]{"wander", "Wander (auto-roam)"})));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        if (ctx instanceof IcContext ic) ic.setRole(node.str("role"));
        return node.next();
    }
}
