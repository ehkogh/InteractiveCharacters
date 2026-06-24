package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/**
 * The command node, ported to the module system: a text field for the command + a dropdown for who
 * runs it. Demonstrates a multi-field module (text + dropdown) with zero bespoke editor wiring.
 */
public final class CommandModule implements NodeModule {

    @Nonnull @Override public String type() { return "command"; }
    @Nonnull @Override public String label() { return "Command"; }
    @Nonnull @Override public String color() { return "#A86BE0"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Purple"; }
    @Nonnull @Override public String description() { return "Run a console command, as the player or as the server. %player% and %scope:var% are substituted."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(
            ModuleField.text("command", "Command", "e.g. give %player% Apple 1"),
            ModuleField.dropdown("runAs", "Run as", List.of(
                new String[]{"player", "Player"},
                new String[]{"server", "Server (console)"})));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        ctx.runCommand(node.str("command"), "server".equals(node.str("runAs")));
        return node.next();
    }
}
