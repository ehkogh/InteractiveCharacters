package dev.ehko.interactivecharacters.trigger;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Registry of plugin-registered {@link TriggerModule trigger types}, mirroring the node ModuleRegistry. */
public final class TriggerRegistry {

    private static final Map<String, TriggerModule> REGISTRY = new LinkedHashMap<>();

    private TriggerRegistry() {
    }

    public static void register(@Nonnull TriggerModule trigger) {
        REGISTRY.put(trigger.type(), trigger);
    }

    @Nullable
    public static TriggerModule get(@Nonnull String type) {
        return REGISTRY.get(type);
    }

    @Nonnull
    public static List<TriggerModule> all() {
        return new ArrayList<>(REGISTRY.values());
    }

    /** True if {@code type} is a registered (plugin) trigger type. */
    public static boolean has(@Nonnull String type) {
        return REGISTRY.containsKey(type);
    }
}
