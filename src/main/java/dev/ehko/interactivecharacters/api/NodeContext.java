package dev.ehko.interactivecharacters.api;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.UUID;

/**
 * The execution context handed to a node type's {@code run} method: who's interacting, the NPC being
 * used, and a set of ready-made effects (the same ones the built-in nodes use) so a custom node rarely
 * needs to touch the raw engine. Anything not covered here can still be done via {@link #player()},
 * {@link #npc()} and {@link #store()}.
 */
public interface NodeContext {

    /** The interacting player. */
    @Nonnull
    PlayerRef player();

    /** The interacting player's UUID. */
    @Nonnull
    UUID playerId();

    /** The NPC entity being interacted with, or null if unavailable. */
    @Nullable
    Ref<EntityStore> npc();

    /** The world entity store. */
    @Nonnull
    Store<EntityStore> store();


    boolean hasFlag(@Nonnull String flag);

    void setFlag(@Nonnull String flag);

    void clearFlag(@Nonnull String flag);


    /** A scoped variable's value, or null if unset. */
    @Nullable
    String getVar(@Nonnull String scope, @Nonnull String name);

    /** Set a scoped variable to a value. */
    void setVar(@Nonnull String scope, @Nonnull String name, @Nonnull String value);

    /** Numerically add {@code delta} (negative to subtract) to a scoped variable (absent = 0). */
    void addVar(@Nonnull String scope, @Nonnull String name, double delta);

    /** Unset a scoped variable. */
    void clearVar(@Nonnull String scope, @Nonnull String name);

    /**
     * Expand placeholders in {@code text}: {@code %player%} -> the interactor's name, and
     * {@code %scope:name%} (e.g. {@code %player:gold%}, {@code %character:mood%}) -> that variable's
     * value (empty if unset). Unknown tokens are left untouched.
     */
    @Nonnull
    String expand(@Nonnull String text);

    /** Whether the player holds at least {@code count} of {@code itemId} across their inventory. */
    boolean hasItem(@Nonnull String itemId, int count);


    void sendMessage(@Nonnull Message message);

    /** Run a console command. {@code asServer=false} runs it as the player; {@code %player%} is the name. */
    void runCommand(@Nonnull String command, boolean asServer);

    /** Give the player an item stack. */
    void giveItem(@Nonnull String itemId, int count);

    /** Remove up to {@code count} of an item from the player's inventory (best-effort across all slots). */
    void removeItem(@Nonnull String itemId, int count);

    /** Play an animation on the NPC ({@code slot} = an AnimationSlot name, e.g. "Status"). */
    void playAnimation(@Nonnull String animationId, @Nonnull String slot);

    /** Stop/clear one animation slot; the NPC reverts to its Movement slot (Idle / Walk). */
    void clearAnimation(@Nonnull String slot);

    /** Clear every animation slot on the NPC (stops looping animations). */
    void stopAnimations();

    /** Play an animation visible only to the interacting player (the shared state is untouched). */
    void playAnimationFor(@Nonnull String animationId, @Nonnull String slot);

    /** Clear a slot for only the interacting player (e.g. to hide the NPC's default loop from them). */
    void clearAnimationFor(@Nonnull String slot);

    /**
     * Re-send the NPC's default (resting) loop to only the interacting player, re-syncing them with
     * what everyone else sees. No-op if the NPC has no default animation. Pairs with a private play
     * ({@link #playAnimationFor}) that hid the default; call it when stopping a private animation.
     */
    void restoreDefaultAnimationFor();

    /** Set which hotbar slot the NPC actively holds/wields. */
    void setHeldSlot(int slot);

    /** Play a sound event (by its id) at the NPC, audible to everyone nearby. No-op if the id is unknown. */
    void playSound(@Nonnull String soundId);

    /** Play a sound event (by its id) at the NPC, audible only to the interacting player. */
    void playSoundFor(@Nonnull String soundId);
}
