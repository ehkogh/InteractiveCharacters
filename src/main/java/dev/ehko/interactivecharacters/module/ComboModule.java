package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/**
 * The combo node: fire several member nodes at once, then continue to next. The members list is a
 * graph-pointer ({@link PointerKind#COMBO}), injected by the editor, so this module declares no data
 * fields. The live runtime ({@code NodeRuntime}) fires the members; this {@code run} is a no-op for the
 * standalone test harness (no graph).
 */
public final class ComboModule implements NodeModule {

    @Nonnull @Override public String type() { return "combo"; }
    @Nonnull @Override public String label() { return "Combo"; }
    @Nonnull @Override public String color() { return "#888888"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Black"; }
    @Nonnull @Override public String description() { return "Fire several nodes at once, then continue to this node's next."; }

    @Nonnull @Override public PointerKind pointers() { return PointerKind.COMBO; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of();
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        return node.next();
    }
}
