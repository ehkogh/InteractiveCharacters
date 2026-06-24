package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;
import dev.ehko.interactivecharacters.runtime.IcContext;
import dev.ehko.interactivecharacters.runtime.NodeRuntime;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/** The stop node: interrupt the NPC's movement and/or cancel its pending wait-chains (loops/delays). */
public final class StopModule implements NodeModule {

    @Nonnull @Override public String type() { return "stop"; }
    @Nonnull @Override public String label() { return "Stop"; }
    @Nonnull @Override public String color() { return "#E07A7A"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Red"; }
    @Nonnull @Override public String description() { return "Interrupt the NPC: stop movement, cancel pending wait-chains, or both."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(ModuleField.dropdown("scope", "Stop", List.of(
            new String[]{"all", "Everything (movement + routines)"},
            new String[]{"nav", "Movement only"},
            new String[]{"routines", "Routines only (waits/loops)"})));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        if (!(ctx instanceof IcContext ic)) return node.next();
        String scope = node.str("scope");
        if (!"routines".equals(scope)) ic.stopNavigation();
        if (!"nav".equals(scope)) NodeRuntime.stopRoutines(ic.npcUuid());
        return node.next();
    }
}
