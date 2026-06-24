package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/**
 * The function node: run a saved, named node tree (a "function" backed by the template store) inline,
 * then continue. The live runtime ({@code NodeRuntime}) walks the function's graph; this {@code run} is a
 * graph-context no-op for the standalone test harness.
 */
public final class FunctionModule implements NodeModule {

    @Nonnull @Override public String type() { return "function"; }
    @Nonnull @Override public String label() { return "Run function"; }
    @Nonnull @Override public String color() { return "#6B9BE0"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Blue"; }
    @Nonnull @Override public String description() { return "Run a saved, named node tree (a function) inline, then continue. Make one by exporting a tree."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(ModuleField.dynamic("function", "Function", "templates"));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        return node.next();
    }
}
