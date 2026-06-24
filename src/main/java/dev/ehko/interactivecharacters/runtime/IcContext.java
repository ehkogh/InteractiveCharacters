package dev.ehko.interactivecharacters.runtime;

import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.AnimationSlot;
import com.hypixel.hytale.protocol.SoundCategory;
import com.hypixel.hytale.protocol.ToClientPacket;
import com.hypixel.hytale.protocol.packets.entities.PlayAnimation;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandManager;
import com.hypixel.hytale.server.core.console.ConsoleSender;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.core.entity.AnimationUtils;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.component.ActiveAnimationComponent;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.builtin.path.path.TransientPath;
import com.hypixel.hytale.builtin.path.waypoint.RelativeWaypointDefinition;
import com.hypixel.hytale.builtin.triggervolumes.TriggerVolumesPlugin;
import com.hypixel.hytale.builtin.triggervolumes.manager.TriggerVolumeManager;
import com.hypixel.hytale.builtin.triggervolumes.manager.VolumeEntry;
import com.hypixel.hytale.server.core.modules.entity.tracker.NetworkId;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent;
import com.hypixel.hytale.server.core.asset.type.entityeffect.config.EntityEffect;
import com.hypixel.hytale.server.core.entity.effect.EffectControllerComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.SoundUtil;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.path.IPath;
import com.hypixel.hytale.server.core.universe.world.path.IPathWaypoint;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.entities.NPCEntity;
import com.hypixel.hytale.server.npc.NPCPlugin;
import com.hypixel.hytale.server.npc.role.Role;
import com.hypixel.hytale.server.npc.systems.RoleChangeSystem;
import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.inspect.ComponentFields;
import dev.ehko.interactivecharacters.npc.CharacterMarkerComponent;
import dev.ehko.interactivecharacters.store.YamlStore;
import org.joml.Vector3d;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

public final class IcContext implements NodeContext {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private static final long NAV_TIMEOUT_MS = 30_000;
    private static final java.util.Set<String> WARNED_SCOPES = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final PlayerRef player;
    @Nullable private final Ref<EntityStore> npc;
    private final Store<EntityStore> store;
    private final FlagStore flags;
    private final YamlStore data;
    @Nullable private DialogueControl dialogue;
    private final java.util.Map<String, String> temp = new java.util.LinkedHashMap<>();

    public IcContext(@Nonnull PlayerRef player,
                     @Nullable Ref<EntityStore> npc,
                     @Nonnull Store<EntityStore> store,
                     @Nonnull FlagStore flags,
                     @Nonnull YamlStore data) {
        this.player = player;
        this.npc = npc;
        this.store = store;
        this.flags = flags;
        this.data = data;
    }

    @Nonnull
    @Override
    public PlayerRef player() {
        return player;
    }

    @Nonnull
    @Override
    public UUID playerId() {
        return player.getUuid();
    }

    @Nullable
    @Override
    public Ref<EntityStore> npc() {
        return npc;
    }

    @Nonnull
    @Override
    public Store<EntityStore> store() {
        return store;
    }

    @Nonnull
    public FlagStore flags() {
        return flags;
    }

    @Nonnull
    public YamlStore data() {
        return data;
    }

    @Nullable
    public DialogueControl dialogue() {
        return dialogue;
    }

    public void setDialogue(@Nullable DialogueControl dialogue) {
        this.dialogue = dialogue;
    }


    @Override
    public boolean hasFlag(@Nonnull String flag) {
        return flags.has(playerId(), flag);
    }

    @Override
    public void setFlag(@Nonnull String flag) {
        if (!flag.isBlank()) flags.set(playerId(), flag);
    }

    @Override
    public void clearFlag(@Nonnull String flag) {
        if (!flag.isBlank()) flags.clear(playerId(), flag);
    }


    @Nullable
    @Override
    public String getVar(@Nonnull String scope, @Nonnull String name) {
        if (!persisted(scope)) return name.isBlank() ? null : temp.get(name);
        return flags.get(scope, scopeKey(scope), name);
    }

    @Override
    public void setVar(@Nonnull String scope, @Nonnull String name, @Nonnull String value) {
        if (!persisted(scope)) { if (!name.isBlank()) temp.put(name, value); return; }
        flags.set(scope, scopeKey(scope), name, value);
    }

    @Override
    public void addVar(@Nonnull String scope, @Nonnull String name, double delta) {
        if (!persisted(scope)) {
            if (!name.isBlank()) temp.put(name, FlagStore.fmtNum(FlagStore.parseNum(temp.get(name), 0) + delta));
            return;
        }
        flags.add(scope, scopeKey(scope), name, delta);
    }

    @Override
    public void clearVar(@Nonnull String scope, @Nonnull String name) {
        if (!persisted(scope)) { temp.remove(name); return; }
        flags.clear(scope, scopeKey(scope), name);
    }

    private boolean persisted(@Nonnull String scope) {
        if (scope.equals("player") || scope.equals("character") || scope.equals("global")) return true;
        if (!scope.equals("temp") && WARNED_SCOPES.add(scope))
            LOGGER.at(Level.WARNING).log("Unknown variable scope '%s' - treated as temp (use player/character/global/temp)", scope);
        return false;
    }

    @Nonnull
    private String scopeKey(@Nonnull String scope) {
        return switch (scope) {
            case "character" -> npcUuid();
            case "global" -> "";
            default -> playerId().toString();
        };
    }

    @Nonnull
    public String npcUuid() {
        if (npc == null || !npc.isValid()) return "";
        UUIDComponent c = store.getComponent(npc, UUIDComponent.getComponentType());
        return (c == null || c.getUuid() == null) ? "" : c.getUuid().toString();
    }

    public void setMoveSpeed(@Nonnull String level) {
        if (npc == null || !npc.isValid()) return;
        EffectControllerComponent ec = store.getComponent(npc, EffectControllerComponent.getComponentType());
        if (ec == null) return;
        removeSpeedEffect(ec, "Ic_Speed_Run");
        removeSpeedEffect(ec, "Ic_Speed_Sprint");
        String id = switch (level) {
            case "run" -> "Ic_Speed_Run";
            case "sprint" -> "Ic_Speed_Sprint";
            default -> null;
        };
        if (id == null) return;
        int idx = EntityEffect.getAssetMap().getIndex(id);
        if (idx == Integer.MIN_VALUE) return;
        EntityEffect eff = EntityEffect.getAssetMap().getAsset(idx);
        if (eff != null) {
            try {
                ec.addEffect(npc, eff, store);
            } catch (RuntimeException e) {
                ((HytaleLogger.Api) LOGGER.at(Level.FINE).withCause(e)).log("setMoveSpeed failed");
            }
        }
    }

    private void removeSpeedEffect(@Nonnull EffectControllerComponent ec, @Nonnull String id) {
        int idx = EntityEffect.getAssetMap().getIndex(id);
        if (idx == Integer.MIN_VALUE) return;
        try {
            ec.removeEffect(npc, idx, store);
        } catch (RuntimeException ignored) {
        }
    }

    public void setRole(@Nonnull String mode) {
        if (npc == null || !npc.isValid() || mode.isBlank()) return;
        NPCEntity npcEntity = store.getComponent(npc, NPCEntity.getComponentType());
        if (npcEntity == null) return;
        CharacterMarkerComponent marker = store.getComponent(npc, CharacterMarkerComponent.getComponentType());
        String current = npcEntity.getRoleName() == null ? "" : npcEntity.getRoleName();
        boolean ours = "Ic_Controllable".equals(current) || "Ic_Wander".equals(current);

        String target = switch (mode) {
            case "controllable" -> "Ic_Controllable";
            case "wander" -> "Ic_Wander";
            case "original" -> marker == null ? "" : marker.getSavedRole();
            default -> mode;
        };
        if (target.isBlank() || target.equals(current)) return;

        int idx = NPCPlugin.get().getIndex(target);
        if (idx < 0) return;

        try {
            if (!"original".equals(mode) && !ours && marker != null) {
                marker.setSavedRole(current);
                npcEntity.markNeedsSave();
            }
            Role role = npcEntity.getRole();
            if (role != null) {
                RoleChangeSystem.requestRoleChange(npc, role, idx, false, store);
            } else {
                npcEntity.setRoleName(target);
                npcEntity.setRoleIndex(idx);
            }
        } catch (RuntimeException e) {
            ((HytaleLogger.Api) LOGGER.at(Level.FINE).withCause(e)).log("setRole failed");
        }
    }

    public void stopNavigation() {
        if (npc == null || !npc.isValid()) return;
        NavState.get().clear(npcUuid());
        NPCEntity npcComp = store.getComponent(npc, NPCEntity.getComponentType());
        if (npcComp != null) {
            try {
                npcComp.getPathManager().setTransientPath(new TransientPath());
            } catch (RuntimeException ignored) {
            }
        }
    }

    private static final java.util.regex.Pattern TOKEN =
        java.util.regex.Pattern.compile("%([A-Za-z0-9_]+(?::[A-Za-z0-9_.\\-]+)?)%");

    @Nonnull
    @Override
    public String expand(@Nonnull String text) {
        if (text.indexOf('%') < 0) return text;
        java.util.regex.Matcher m = TOKEN.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String tok = m.group(1);
            String rep;
            int colon = tok.indexOf(':');
            if (colon > 0) {
                String scope = tok.substring(0, colon);
                String name = tok.substring(colon + 1);
                if (scope.equals("player") || scope.equals("character") || scope.equals("global") || scope.equals("temp")) {
                    String v = getVar(scope, name);
                    rep = v == null ? "" : v;
                } else {
                    rep = m.group(0);
                }
            } else if (tok.equals("player")) {
                rep = player.getUsername();
            } else {
                rep = m.group(0);
            }
            m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    @Override
    @SuppressWarnings("removal")
    public boolean hasItem(@Nonnull String itemId, int count) {
        if (itemId.isBlank()) return false;
        Ref<EntityStore> ref = player.getReference();
        if (ref == null || !ref.isValid()) return false;
        Store<EntityStore> st = ref.getStore();
        if (st == null) return false;
        try {
            ItemContainer c = InventoryComponent.getCombined(st, ref, InventoryComponent.EVERYTHING);
            if (c == null) return false;
            int found = 0;
            short cap = c.getCapacity();
            for (short s = 0; s < cap; s++) {
                ItemStack stk = c.getItemStack(s);
                if (stk != null && !stk.isEmpty() && itemId.equals(stk.getItemId())) {
                    found += stk.getQuantity();
                    if (found >= count) return true;
                }
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }


    @Override
    public void sendMessage(@Nonnull Message message) {
        player.sendMessage(message);
    }

    @Override
    public void runCommand(@Nonnull String command, boolean asServer) {
        String cmd = command.startsWith("/") ? command.substring(1) : command;
        cmd = expand(cmd);
        if (cmd.isBlank()) return;
        final String finalCmd = cmd;
        try {
            if (asServer) {
                World world = world();
                Runnable run = () -> CommandManager.get().handleCommand(ConsoleSender.INSTANCE, finalCmd);
                if (world != null) world.execute(run);
                else run.run();
            } else {
                CommandManager.get().handleCommand(player, finalCmd);
            }
        } catch (Throwable t) {
            ((HytaleLogger.Api) LOGGER.at(Level.WARNING).withCause(t)).log("Node command failed: %s", finalCmd);
        }
    }

    @Override
    @SuppressWarnings("removal")
    public void giveItem(@Nonnull String itemId, int count) {
        if (itemId.isBlank()) return;
        Ref<EntityStore> ref = player.getReference();
        if (ref == null || !ref.isValid()) return;
        Store<EntityStore> st = ref.getStore();
        if (st == null) return;
        Player p = st.getComponent(ref, Player.getComponentType());
        if (p == null) return;
        p.getInventory().getHotbar().addItemStack(new ItemStack(itemId, Math.max(1, count)));
    }

    @Override
    @SuppressWarnings("removal")
    public void removeItem(@Nonnull String itemId, int count) {
        if (itemId.isBlank() || count <= 0) return;
        Ref<EntityStore> ref = player.getReference();
        if (ref == null || !ref.isValid()) return;
        Store<EntityStore> st = ref.getStore();
        if (st == null) return;
        try {
            ItemContainer c = InventoryComponent.getCombined(st, ref, InventoryComponent.EVERYTHING);
            if (c == null) return;
            int remaining = count;
            short cap = c.getCapacity();
            for (short s = 0; s < cap && remaining > 0; s++) {
                ItemStack stk = c.getItemStack(s);
                if (stk != null && !stk.isEmpty() && itemId.equals(stk.getItemId())) {
                    int take = Math.min(stk.getQuantity(), remaining);
                    c.removeItemStackFromSlot(s, take);
                    remaining -= take;
                }
            }
        } catch (Exception e) {
            ((HytaleLogger.Api) LOGGER.at(Level.FINE).withCause(e)).log("removeItem failed");
        }
    }

    @Override
    public void playAnimation(@Nonnull String animationId, @Nonnull String slot) {
        applyAnimation(slotOf(slot), animationId.isBlank() ? null : animationId);
    }

    @Override
    public void clearAnimation(@Nonnull String slot) {
        applyAnimation(slotOf(slot), null);
    }

    @Override
    public void stopAnimations() {
        for (AnimationSlot slot : AnimationSlot.VALUES) applyAnimation(slot, null);
    }

    private void applyAnimation(@Nonnull AnimationSlot slot, @Nullable String animationId) {
        if (npc == null || !npc.isValid()) return;
        try {
            ActiveAnimationComponent anim = store.getComponent(npc, ActiveAnimationComponent.getComponentType());
            if (anim != null) anim.setPlayingAnimation(slot, animationId);
            if (animationId == null) {
                AnimationUtils.stopAnimation(npc, slot, true, store);
            } else {
                AnimationUtils.playAnimation(npc, slot, animationId, true, store);
            }
        } catch (RuntimeException e) {
            ((HytaleLogger.Api) LOGGER.at(Level.FINE).withCause(e)).log("applyAnimation failed");
        }
    }

    public void componentOp(@Nonnull String mode, @Nonnull String compId, @Nonnull String rawJson) {
        if (npc == null || !npc.isValid() || compId.isBlank()) return;
        if ("remove".equals(mode)) {
            ComponentType<EntityStore, ?> type = ComponentFields.typeById(compId);
            if (type != null) ComponentFields.remove(store, npc, type);
            return;
        }
        ComponentFields.add(store, npc, compId);
        if (!rawJson.isBlank()) {
            ComponentType<EntityStore, ?> type = ComponentFields.typeById(compId);
            if (type != null) ComponentFields.applyRaw(store, npc, type, rawJson);
        }
    }

    public void navigate(@Nonnull java.util.List<double[]> hops, double scale) {
        if (npc == null || !npc.isValid() || hops.isEmpty()) return;
        NPCEntity npcComp = store.getComponent(npc, NPCEntity.getComponentType());
        TransformComponent t = store.getComponent(npc, TransformComponent.getComponentType());
        HeadRotation hr = store.getComponent(npc, HeadRotation.getComponentType());
        if (npcComp == null || t == null || hr == null) return;
        java.util.ArrayDeque<RelativeWaypointDefinition> deque = new java.util.ArrayDeque<>();
        for (double[] hop : hops) {
            deque.add(new RelativeWaypointDefinition((float) hop[0], hop[1]));
        }
        try {
            applyPath(TransientPath.buildPath(t.getPosition(), hr.getRotation(), deque, scale <= 0 ? 1.0 : scale));
        } catch (RuntimeException e) {
            ((HytaleLogger.Api) LOGGER.at(Level.FINE).withCause(e)).log("navigate failed");
        }
    }

    private void applyPath(@Nonnull IPath<?> path) {
        if (npc == null || !npc.isValid()) return;
        NPCEntity npcComp = store.getComponent(npc, NPCEntity.getComponentType());
        if (npcComp == null) return;
        npcComp.getPathManager().setTransientPath(path);
        int n = path.length();
        List<Vector3d> waypoints = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            IPathWaypoint wp = path.get(i);
            if (wp != null) waypoints.add(new Vector3d(wp.getWaypointPosition(store)));
        }
        if (!waypoints.isEmpty()) {
            Vector3d dest = waypoints.get(waypoints.size() - 1);
            NavState.get().set(npcUuid(), dest, System.currentTimeMillis() + NAV_TIMEOUT_MS, waypoints);
        }
    }

    public void navigateTo(@Nullable Vector3d target) {
        if (npc == null || !npc.isValid() || target == null) return;
        NPCEntity npcComp = store.getComponent(npc, NPCEntity.getComponentType());
        TransformComponent t = store.getComponent(npc, TransformComponent.getComponentType());
        HeadRotation hr = store.getComponent(npc, HeadRotation.getComponentType());
        if (npcComp == null || t == null || hr == null) return;
        try {
            TransientPath path = new TransientPath();
            path.addWaypoint(t.getPosition(), hr.getRotation());
            path.addWaypoint(new Vector3d(target), hr.getRotation());
            applyPath(path);
        } catch (RuntimeException e) {
            ((HytaleLogger.Api) LOGGER.at(Level.FINE).withCause(e)).log("navigateTo failed");
        }
    }

    @Nullable
    public Vector3d playerPos() {
        Ref<EntityStore> ref = player.getReference();
        if (ref == null || !ref.isValid()) return null;
        Store<EntityStore> st = ref.getStore();
        if (st == null) return null;
        TransformComponent t = st.getComponent(ref, TransformComponent.getComponentType());
        return t == null ? null : t.getPosition();
    }

    @Nullable
    public Vector3d volumePos(@Nonnull String name) {
        if (name.isBlank()) return null;
        try {
            TriggerVolumesPlugin plugin = TriggerVolumesPlugin.get();
            if (plugin == null) return null;
            TriggerVolumeManager manager = store.getResource(plugin.getManagerResourceType());
            if (manager == null) return null;
            VolumeEntry entry = manager.getVolume(name);
            return entry == null ? null : entry.getPosition();
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public void setHeldSlot(int slot) {
        if (npc == null || !npc.isValid()) return;
        InventoryComponent.Hotbar hotbar = store.getComponent(npc, InventoryComponent.Hotbar.getComponentType());
        if (hotbar == null) return;
        hotbar.setActiveSlot((byte) slot, npc, store);
        NPCEntity npcEntity = store.getComponent(npc, NPCEntity.getComponentType());
        if (npcEntity != null) npcEntity.markNeedsSave();
    }

    @Override
    public void playSound(@Nonnull String soundId) {
        int idx = soundIndex(soundId);
        Vector3d pos = npcPos();
        if (idx == 0 || pos == null) return;
        SoundUtil.playSoundEvent3d(idx, SoundCategory.SFX, pos, store);
    }

    @Override
    public void playSoundFor(@Nonnull String soundId) {
        int idx = soundIndex(soundId);
        Vector3d pos = npcPos();
        Ref<EntityStore> pRef = player.getReference();
        if (idx == 0 || pos == null || pRef == null || !pRef.isValid()) return;
        SoundUtil.playSoundEvent3dToPlayer(pRef, idx, SoundCategory.SFX, pos, store);
    }

    private static int soundIndex(@Nonnull String soundId) {
        if (soundId.isBlank()) return 0;
        try {
            return SoundEvent.getAssetMap().getIndex(soundId);
        } catch (RuntimeException e) {
            return 0;
        }
    }

    @Nullable
    private Vector3d npcPos() {
        if (npc == null || !npc.isValid()) return null;
        TransformComponent t = store.getComponent(npc, TransformComponent.getComponentType());
        return t == null ? null : t.getPosition();
    }

    @Override
    public void playAnimationFor(@Nonnull String animationId, @Nonnull String slot) {
        sendAnimationPacket(animationId.isBlank() ? null : animationId, slotOf(slot));
    }

    @Override
    public void clearAnimationFor(@Nonnull String slot) {
        sendAnimationPacket(null, slotOf(slot));
    }

    @Override
    public void restoreDefaultAnimationFor() {
        if (npc == null || !npc.isValid()) return;
        CharacterMarkerComponent marker = store.getComponent(npc, CharacterMarkerComponent.getComponentType());
        if (marker == null) return;
        String def = marker.getDefaultAnimation();
        if (def == null || def.isBlank()) return;
        sendAnimationPacket(def, AnimationSlot.Status);
    }

    private void sendAnimationPacket(@Nullable String animationId, @Nonnull AnimationSlot slot) {
        if (npc == null || !npc.isValid()) return;
        try {
            NetworkId networkId = store.getComponent(npc, NetworkId.getComponentType());
            if (networkId == null) return;
            player.getPacketHandler().write((ToClientPacket) new PlayAnimation(networkId.getId(), null, animationId, slot));
        } catch (RuntimeException e) {
            ((HytaleLogger.Api) LOGGER.at(Level.FINE).withCause(e)).log("sendAnimationPacket failed");
        }
    }

    @Nonnull
    private static AnimationSlot slotOf(@Nonnull String name) {
        for (AnimationSlot s : AnimationSlot.VALUES) {
            if (s.name().equalsIgnoreCase(name)) return s;
        }
        return AnimationSlot.Action;
    }

    @Nullable
    private World world() {
        try {
            return ((EntityStore) store.getExternalData()).getWorld();
        } catch (Exception e) {
            return null;
        }
    }
}
