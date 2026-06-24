package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;
import dev.ehko.interactivecharacters.runtime.IcContext;
import dev.ehko.interactivecharacters.runtime.NodeRuntime;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/** The conditional node: evaluate a condition, then branch to "if true" / "if false". */
public final class ConditionalModule implements NodeModule {

    @Nonnull @Override public String type() { return "conditional"; }
    @Nonnull @Override public String label() { return "Branch (if)"; }
    @Nonnull @Override public String color() { return "#E0A86B"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Orange"; }
    @Nonnull @Override public String description() { return "Check a condition, then continue one of two ways (if true / if false)."; }

    @Nonnull @Override public PointerKind pointers() { return PointerKind.BRANCH; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(
            ModuleField.dropdown("condition", "Condition", List.of(
                new String[]{"always", "Always"},
                new String[]{"permission", "Has permission"},
                new String[]{"has_item", "Has item"},
                new String[]{"chance", "Random chance"},
                new String[]{"flag", "Flag is set"},
                new String[]{"not_flag", "Flag is NOT set"},
                new String[]{"var_set", "Variable is set"},
                new String[]{"var_unset", "Variable is NOT set"},
                new String[]{"var_eq", "Variable == value"},
                new String[]{"var_ne", "Variable != value"},
                new String[]{"var_gt", "Variable > value"},
                new String[]{"var_lt", "Variable < value"},
                new String[]{"var_gte", "Variable >= value"},
                new String[]{"var_lte", "Variable <= value"})),
            ModuleField.text("value", "Value / name", "permission, flag, variable ref, %, or item id"),
            ModuleField.text("value2", "Compare to", "for item count or variable comparisons"));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        if (ctx instanceof IcContext ic) {
            boolean pass = NodeRuntime.evalRule(ic, node.str("condition"), node.str("value"), node.str("value2"));
            return pass ? node.str("ifTrue") : node.str("ifFalse");
        }
        return node.next();
    }
}
