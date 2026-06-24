package dev.ehko.interactivecharacters.trigger;

import dev.ehko.interactivecharacters.module.ModuleField;

import javax.annotation.Nonnull;
import java.util.List;

/**
 * A self-describing interaction-trigger type, registered by a plugin, the trigger counterpart to
 * {@link dev.ehko.interactivecharacters.module.NodeModule}. It declares the tile (label/color/icon/
 * description) so it shows in the editor's add-trigger "Plugins" tab; the trigger's node graph is
 * authored exactly like a built-in trigger's.
 *
 * <p>The built-in triggers (use / proximity / loop) keep their own firing systems. A registered
 * trigger does NOT fire on its own; the owning plugin decides when, then calls the public fire API
 * ({@code InteractiveCharactersPlugin.fireTriggers(...)} / {@code fireTrigger(...)}) to run its graph.</p>
 */
public interface TriggerModule {

    @Nonnull String type();
    @Nonnull String label();
    @Nonnull String color();
    @Nonnull String icon();
    @Nonnull String description();

    /** Custom settings fields (rendered in the trigger panel, reserved for a later version; empty = none). */
    @Nonnull
    default List<ModuleField> fields() {
        return List.of();
    }
}
