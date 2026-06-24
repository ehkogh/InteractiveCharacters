package dev.ehko.interactivecharacters.module;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registry of all {@link NodeModule node modules}, and the public entry point third-party plugins use to
 * add their own node types. First-party modules register during this plugin's setup (so the built-in ids
 * are claimed first); dependent plugins register theirs in their own setup. The editor's event-data codec
 * is assembled from this registry at page-construction time, and since everything registers before any
 * editor opens, the registry is complete by then, so there's no fixed field pool / ceiling.
 */
public final class ModuleRegistry {

    private static final Map<String, NodeModule> MODULES = new LinkedHashMap<>();

    /** Built-in ids with bespoke editor/runtime handling (no module): cannot be claimed by a plugin. */
    private static final java.util.Set<String> RESERVED = java.util.Set.of("dialogue");

    private ModuleRegistry() {
    }

    /**
     * Register a node type. The {@link NodeModule#type() type id} must be unique - an already-registered
     * id (including any built-in) cannot be overridden, nor can a reserved bespoke id ({@code dialogue}).
     *
     * @throws IllegalArgumentException if the type id is blank, reserved, or already registered
     */
    public static void register(@Nonnull NodeModule module) {
        String type = module.type();
        if (type.isBlank()) throw new IllegalArgumentException("node type id must not be blank");
        if (RESERVED.contains(type)) throw new IllegalArgumentException("node type '" + type + "' is reserved");
        if (MODULES.containsKey(type)) throw new IllegalArgumentException("node type '" + type + "' is already registered");
        MODULES.put(type, module);
    }

    @Nullable
    public static NodeModule get(@Nonnull String type) {
        return MODULES.get(type);
    }

    @Nonnull
    public static List<NodeModule> all() {
        return new ArrayList<>(MODULES.values());
    }
}
