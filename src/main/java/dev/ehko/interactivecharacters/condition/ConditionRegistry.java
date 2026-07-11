package dev.ehko.interactivecharacters.condition;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Registry of custom {@link ConditionModule conditions}, and the public entry point plugins use to add
 * their own entry-rule / branch conditions. Built-in condition ids (permission, chance, flag, not_flag,
 * has_item, and the {@code var_*} operators) are reserved and evaluated privately by the runtime;
 * registered ids are evaluated by their module. The editor's entry-rule picker reads this registry for
 * its Plugins tab.
 */
public final class ConditionRegistry {

    private static final Map<String, ConditionModule> MODULES = new LinkedHashMap<>();
    private static final Set<String> RESERVED = Set.of(
        "permission", "chance", "flag", "not_flag", "has_item",
        "var_set", "var_unset", "var_eq", "var_ne", "var_gt", "var_lt", "var_gte", "var_lte");

    private ConditionRegistry() {
    }

    /**
     * Register a custom condition. The id must be unique and must not be a reserved built-in id (or start
     * with {@code var_}).
     *
     * @throws IllegalArgumentException if the id is blank, reserved, or already registered
     */
    public static void register(@Nonnull ConditionModule condition) {
        String id = condition.id();
        if (id.isBlank()) throw new IllegalArgumentException("condition id must not be blank");
        if (RESERVED.contains(id) || id.startsWith("var_")) {
            throw new IllegalArgumentException("condition id '" + id + "' is reserved");
        }
        if (MODULES.containsKey(id)) throw new IllegalArgumentException("condition id '" + id + "' is already registered");
        MODULES.put(id, condition);
    }

    @Nullable
    public static ConditionModule get(@Nonnull String id) {
        return MODULES.get(id);
    }

    @Nonnull
    public static List<ConditionModule> all() {
        return new ArrayList<>(MODULES.values());
    }
}
