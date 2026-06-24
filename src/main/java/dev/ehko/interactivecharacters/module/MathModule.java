package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;
import dev.ehko.interactivecharacters.runtime.FlagStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/**
 * The math node: compute {@code A <op> B} and store the result in a variable. {@code A} and {@code B}
 * are number literals or variable refs ({@code %temp:score%}, {@code %player:gold%}); the result writes
 * to {@code out} in {@code outScope} (default {@code temp}: scratch space for this run). Chain math
 * nodes (each reading the previous one's temp var) to build larger expressions.
 */
public final class MathModule implements NodeModule {

    @Nonnull @Override public String type() { return "math"; }
    @Nonnull @Override public String label() { return "Math"; }
    @Nonnull @Override public String color() { return "#6FA8DC"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Cyan"; }
    @Nonnull @Override public String description() { return "Compute A <op> B (add, subtract, multiply, divide, modulo, min/max, power, random) and store the result in a variable (temp / player / character / global)."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(
            ModuleField.text("out", "Store result in", "variable name, e.g. total"),
            ModuleField.dropdown("outScope", "Result scope", List.of(
                new String[]{"temp", "Temporary (this run only)"},
                new String[]{"player", "Player (per-player)"},
                new String[]{"character", "Character (this NPC)"},
                new String[]{"global", "Global (server-wide)"})),
            ModuleField.text("a", "Value A", "number or ref, e.g. %temp:score%"),
            ModuleField.dropdown("op", "Operation", List.of(
                new String[]{"add", "A + B"},
                new String[]{"subtract", "A - B"},
                new String[]{"multiply", "A x B"},
                new String[]{"divide", "A / B"},
                new String[]{"modulo", "A % B (remainder)"},
                new String[]{"min", "Min(A, B)"},
                new String[]{"max", "Max(A, B)"},
                new String[]{"power", "A ^ B (power)"},
                new String[]{"random", "Random between A and B"},
                new String[]{"randomint", "Random whole number A..B"})),
            ModuleField.text("b", "Value B", "number or ref, e.g. 10"));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        String out = node.str("out");
        if (!out.isBlank()) {
            double a = FlagStore.parseNum(ctx.expand(node.str("a")), 0);
            double b = FlagStore.parseNum(ctx.expand(node.str("b")), 0);
            double r = FlagStore.applyOp(node.str("op"), a, b);
            String scope = node.str("outScope").isBlank() ? "temp" : node.str("outScope");
            ctx.setVar(scope, out, FlagStore.fmtNum(r));
        }
        return node.next();
    }
}
