package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/**
 * The wait node: pause the graph, then continue after a delay. The pause/resume is orchestrated by the
 * live runtime ({@code NodeRuntime}), so this module only declares the editor's field; {@code run} is a
 * no-op for the standalone test harness (it can't pause a single node).
 */
public final class WaitModule implements NodeModule {

    @Nonnull @Override public String type() { return "wait"; }
    @Nonnull @Override public String label() { return "Wait"; }
    @Nonnull @Override public String color() { return "#9BA7B5"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_White"; }
    @Nonnull @Override public String description() { return "Pause the graph, then continue after a delay in seconds."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(ModuleField.text("seconds", "Delay (seconds)", "1"));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        return node.next();
    }
}
