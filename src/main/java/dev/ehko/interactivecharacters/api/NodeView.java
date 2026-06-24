package dev.ehko.interactivecharacters.api;

import javax.annotation.Nonnull;
import java.util.List;
import java.util.Map;

/**
 * Read-only view of a node's configured data, passed to a node type's {@code run} method. The values
 * come from the fields the node type declared.
 */
public interface NodeView {

    /** This node's unique id within the NPC's graph. */
    @Nonnull
    String id();

    /** This node's type id (the one used at registration). */
    @Nonnull
    String type();

    /** A configured field as a string, or {@code ""} if absent. */
    @Nonnull
    String str(@Nonnull String key);

    /** A configured field as an int, or {@code def} if absent/unparseable. */
    int i(@Nonnull String key, int def);

    /** The node's configured "next" target (id of the node to continue to), or {@code ""}. */
    @Nonnull
    String next();

    /** A configured list-of-rows field (each row a map of sub-field key -> value), or empty. */
    @Nonnull
    List<Map<String, Object>> rows(@Nonnull String key);
}
