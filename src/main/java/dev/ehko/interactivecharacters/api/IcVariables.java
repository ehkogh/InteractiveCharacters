package dev.ehko.interactivecharacters.api;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import dev.ehko.interactivecharacters.InteractiveCharactersPlugin;
import dev.ehko.interactivecharacters.runtime.FlagStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Read and write Interactive Characters' persisted variables from anywhere, outside an NPC
 * interaction, with no {@link NodeContext}. It's the same storage the Variable node, the Math node,
 * and conditionals use, so a value set here is visible to an NPC's graph and vice-versa.
 *
 * <p>Three scopes: <b>player</b> (keyed by the player's UUID), <b>character</b> (keyed by the NPC's
 * UUID), and <b>global</b> (server-wide). The node-only {@code temp} scope isn't here; it exists only
 * for the duration of one graph run.</p>
 *
 * <p>Values are strings; a numeric string can be used with {@code add*} and with numeric conditions.
 * Calls no-op (or return null) if the plugin isn't loaded yet; depend on Interactive Characters.</p>
 */
public final class IcVariables {

    private IcVariables() {
    }

    @Nullable
    private static FlagStore flags() {
        InteractiveCharactersPlugin p = InteractiveCharactersPlugin.getInstanceOrNull();
        return p == null ? null : p.flags();
    }

    /** The NPC entity's stored UUID (the {@code character}-scope key), or null if it isn't a UUID'd entity. */
    @Nullable
    private static String npcUuid(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> npc) {
        if (!npc.isValid()) return null;
        UUIDComponent c = store.getComponent(npc, UUIDComponent.getComponentType());
        return (c == null || c.getUuid() == null) ? null : c.getUuid().toString();
    }


    /** A player-scoped variable's value, or null if unset (or the plugin isn't loaded). */
    @Nullable
    public static String getPlayer(@Nonnull UUID player, @Nonnull String name) {
        FlagStore f = flags();
        return f == null ? null : f.get("player", player.toString(), name);
    }

    /** Set a player-scoped variable. */
    public static void setPlayer(@Nonnull UUID player, @Nonnull String name, @Nonnull String value) {
        FlagStore f = flags();
        if (f != null) f.set("player", player.toString(), name, value);
    }

    /** Numerically add {@code delta} (negative subtracts) to a player-scoped variable (absent = 0). */
    public static void addPlayer(@Nonnull UUID player, @Nonnull String name, double delta) {
        FlagStore f = flags();
        if (f != null) f.add("player", player.toString(), name, delta);
    }

    /** Unset a player-scoped variable. */
    public static void clearPlayer(@Nonnull UUID player, @Nonnull String name) {
        FlagStore f = flags();
        if (f != null) f.clear("player", player.toString(), name);
    }


    /** A character-scoped (per-NPC) variable's value, or null if unset. */
    @Nullable
    public static String getCharacter(@Nonnull UUID npc, @Nonnull String name) {
        FlagStore f = flags();
        return f == null ? null : f.get("character", npc.toString(), name);
    }

    /** Set a character-scoped (per-NPC) variable. */
    public static void setCharacter(@Nonnull UUID npc, @Nonnull String name, @Nonnull String value) {
        FlagStore f = flags();
        if (f != null) f.set("character", npc.toString(), name, value);
    }

    /** Numerically add {@code delta} (negative subtracts) to a character-scoped variable (absent = 0). */
    public static void addCharacter(@Nonnull UUID npc, @Nonnull String name, double delta) {
        FlagStore f = flags();
        if (f != null) f.add("character", npc.toString(), name, delta);
    }

    /** Unset a character-scoped (per-NPC) variable. */
    public static void clearCharacter(@Nonnull UUID npc, @Nonnull String name) {
        FlagStore f = flags();
        if (f != null) f.clear("character", npc.toString(), name);
    }


    /** A character-scoped variable on the given NPC entity, or null if unset / not a UUID'd entity. */
    @Nullable
    public static String getCharacter(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> npc, @Nonnull String name) {
        String id = npcUuid(store, npc);
        FlagStore f = flags();
        return (f == null || id == null) ? null : f.get("character", id, name);
    }

    /** Set a character-scoped variable on the given NPC entity. */
    public static void setCharacter(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> npc, @Nonnull String name, @Nonnull String value) {
        String id = npcUuid(store, npc);
        FlagStore f = flags();
        if (f != null && id != null) f.set("character", id, name, value);
    }

    /** Numerically add {@code delta} (negative subtracts) to a character-scoped variable on the NPC entity. */
    public static void addCharacter(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> npc, @Nonnull String name, double delta) {
        String id = npcUuid(store, npc);
        FlagStore f = flags();
        if (f != null && id != null) f.add("character", id, name, delta);
    }

    /** Unset a character-scoped variable on the given NPC entity. */
    public static void clearCharacter(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> npc, @Nonnull String name) {
        String id = npcUuid(store, npc);
        FlagStore f = flags();
        if (f != null && id != null) f.clear("character", id, name);
    }


    /** A global (server-wide) variable's value, or null if unset. */
    @Nullable
    public static String getGlobal(@Nonnull String name) {
        FlagStore f = flags();
        return f == null ? null : f.get("global", "", name);
    }

    /** Set a global (server-wide) variable. */
    public static void setGlobal(@Nonnull String name, @Nonnull String value) {
        FlagStore f = flags();
        if (f != null) f.set("global", "", name, value);
    }

    /** Numerically add {@code delta} (negative subtracts) to a global variable (absent = 0). */
    public static void addGlobal(@Nonnull String name, double delta) {
        FlagStore f = flags();
        if (f != null) f.add("global", "", name, delta);
    }

    /** Unset a global (server-wide) variable. */
    public static void clearGlobal(@Nonnull String name) {
        FlagStore f = flags();
        if (f != null) f.clear("global", "", name);
    }
}
