package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;
import dev.ehko.interactivecharacters.runtime.IcContext;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/** The component node: add / set / remove an ECS component on the NPC at runtime (raw-JSON data). */
public final class ComponentModule implements NodeModule {

    @Nonnull @Override public String type() { return "component"; }
    @Nonnull @Override public String label() { return "Component"; }
    @Nonnull @Override public String color() { return "#B0A0E0"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Purple_Light"; }
    @Nonnull @Override public String description() { return "Add, set (with raw JSON), or remove an ECS component on the NPC at runtime."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(
            ModuleField.dropdown("mode", "Operation", List.of(
                new String[]{"add", "Add (ensure present)"},
                new String[]{"set", "Set (apply JSON)"},
                new String[]{"remove", "Remove"})),
            ModuleField.dynamic("component", "Component", "components"),
            ModuleField.text("data", "Raw JSON", "{ ... } (blank for add/remove)"));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        if (ctx instanceof IcContext ic) ic.componentOp(node.str("mode"), node.str("component"), node.str("data"));
        return node.next();
    }
}
