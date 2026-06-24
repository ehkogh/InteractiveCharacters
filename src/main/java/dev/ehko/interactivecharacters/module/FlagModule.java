package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;
import dev.ehko.interactivecharacters.runtime.FlagStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/** The flag node: set / add / subtract / clear a scoped variable. */
public final class FlagModule implements NodeModule {

    @Nonnull @Override public String type() { return "flag"; }
    @Nonnull @Override public String label() { return "Set variable"; }
    @Nonnull @Override public String color() { return "#E0B85A"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Yellow"; }
    @Nonnull @Override public String description() { return "Set, add to, subtract from, or clear a variable (player / character / global scope)."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(
            ModuleField.text("flag", "Variable name", "e.g. gold"),
            ModuleField.dropdown("scope", "Scope", List.of(
                new String[]{"player", "Player (per-player)"},
                new String[]{"character", "Character (this NPC)"},
                new String[]{"global", "Global (server-wide)"},
                new String[]{"temp", "Temporary (this run only)"})),
            ModuleField.dropdown("mode", "Operation", List.of(
                new String[]{"set", "Set"},
                new String[]{"add", "Add"},
                new String[]{"subtract", "Subtract"},
                new String[]{"clear", "Clear"})),
            ModuleField.text("value", "Value", "number or text (blank set = on)"));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        String name = node.str("flag");
        if (name.isBlank()) return node.next();
        String scope = node.str("scope").isBlank() ? "player" : node.str("scope");
        switch (node.str("mode")) {
            case "clear" -> ctx.clearVar(scope, name);
            case "add" -> ctx.addVar(scope, name, FlagStore.parseNum(ctx.expand(node.str("value")), 1));
            case "subtract" -> ctx.addVar(scope, name, -FlagStore.parseNum(ctx.expand(node.str("value")), 1));
            default -> {
                String val = ctx.expand(node.str("value"));
                ctx.setVar(scope, name, val.isBlank() ? "1" : val);
            }
        }
        return node.next();
    }
}
