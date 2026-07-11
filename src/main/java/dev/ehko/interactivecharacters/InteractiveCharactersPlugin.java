package dev.ehko.interactivecharacters;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.packets.interface_.Page;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.CustomUIPage;
import com.hypixel.hytale.server.core.entity.entities.player.pages.PageManager;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.RootInteraction;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import dev.ehko.interactivecharacters.command.IcCommand;
import dev.ehko.interactivecharacters.debug.DebugDisplaySystem;
import dev.ehko.interactivecharacters.npc.CharacterMarkerComponent;
import dev.ehko.interactivecharacters.npc.CharacterUseInteraction;
import dev.ehko.interactivecharacters.npc.DefaultAnimationSystem;
import dev.ehko.interactivecharacters.npc.EnsureCharacterInteractionsSystem;
import dev.ehko.interactivecharacters.npc.ProximitySystem;
import dev.ehko.interactivecharacters.npc.LoopSystem;
import dev.ehko.interactivecharacters.module.ModuleRegistry;
import dev.ehko.interactivecharacters.module.RoleModule;
import dev.ehko.interactivecharacters.module.CommandModule;
import dev.ehko.interactivecharacters.module.ItemModule;
import dev.ehko.interactivecharacters.module.RemoveItemModule;
import dev.ehko.interactivecharacters.module.ConditionalModule;
import dev.ehko.interactivecharacters.module.FlagModule;
import dev.ehko.interactivecharacters.module.MathModule;
import dev.ehko.interactivecharacters.module.AnimationModule;
import dev.ehko.interactivecharacters.module.SoundModule;
import dev.ehko.interactivecharacters.module.WaitModule;
import dev.ehko.interactivecharacters.module.HotbarModule;
import dev.ehko.interactivecharacters.module.ComboModule;
import dev.ehko.interactivecharacters.module.FunctionModule;
import dev.ehko.interactivecharacters.module.NavigateModule;
import dev.ehko.interactivecharacters.module.StopModule;
import dev.ehko.interactivecharacters.module.ComponentModule;
import dev.ehko.interactivecharacters.runtime.NavStopSystem;
import dev.ehko.interactivecharacters.runtime.FlagStore;
import dev.ehko.interactivecharacters.runtime.IcContext;
import dev.ehko.interactivecharacters.runtime.NodeRuntime;
import dev.ehko.interactivecharacters.model.NodeGraph;
import dev.ehko.interactivecharacters.model.TriggerDef;
import dev.ehko.interactivecharacters.trigger.TriggerRegistry;
import dev.ehko.interactivecharacters.store.YamlStore;
import dev.ehko.interactivecharacters.tool.OpenEditorInteraction;
import dev.ehko.interactivecharacters.tool.ToggleDebugInteraction;
import dev.ehko.interactivecharacters.ui.EditableUi;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;
import java.util.logging.Level;

public final class InteractiveCharactersPlugin extends JavaPlugin {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    public static final String EDITOR_TOOL_ITEM = "Ic_Editor_Tool";
    public static final String DEBUG_TOOL_ITEM = "Ic_Debug_Tool";

    private static volatile InteractiveCharactersPlugin instance;

    private FlagStore flags;
    private YamlStore data;

    public InteractiveCharactersPlugin(@Nonnull JavaPluginInit init) {
        super(init);
    }

    @Nonnull
    public static InteractiveCharactersPlugin getInstance() {
        InteractiveCharactersPlugin i = instance;
        if (i == null) throw new IllegalStateException("InteractiveCharacters not initialized");
        return i;
    }

    @Nullable
    public static InteractiveCharactersPlugin getInstanceOrNull() {
        return instance;
    }

    @Nonnull
    public YamlStore data() {
        return data;
    }

    @Nonnull
    public FlagStore flags() {
        return flags;
    }


    public void fireTriggers(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> npcRef,
                             @Nonnull String type, @Nonnull PlayerRef player) {
        if (!npcRef.isValid()) return;
        IcContext ctx = new IcContext(player, npcRef, store, flags, data);
        String npcUuid = ctx.npcUuid();
        if (npcUuid.isEmpty()) return;
        for (TriggerDef t : data.triggers(npcUuid)) {
            if (type.equals(t.type)) runTriggerGraph(ctx, npcUuid, t);
        }
    }

    public void fireTrigger(@Nonnull Store<EntityStore> store, @Nonnull Ref<EntityStore> npcRef,
                            @Nonnull String triggerId, @Nonnull PlayerRef player) {
        if (!npcRef.isValid()) return;
        IcContext ctx = new IcContext(player, npcRef, store, flags, data);
        String npcUuid = ctx.npcUuid();
        if (npcUuid.isEmpty()) return;
        for (TriggerDef t : data.triggers(npcUuid)) {
            if (triggerId.equals(t.id)) { runTriggerGraph(ctx, npcUuid, t); return; }
        }
    }

    private void runTriggerGraph(@Nonnull IcContext ctx, @Nonnull String npcUuid, @Nonnull TriggerDef t) {
        NodeGraph graph = new NodeGraph(data.nodes(npcUuid, t.id));
        if (graph.isEmpty()) return;
        if (!NodeRuntime.passes(ctx, t.rules)) return;
        try {
            NodeRuntime.start(ctx, graph);
        } catch (Throwable e) {
            ((HytaleLogger.Api) LOGGER.at(Level.WARNING).withCause(e)).log("fireTrigger graph threw for %s", t.id);
        }
    }

    @Override
    protected void setup() {
        instance = this;
        this.data = new YamlStore(getDataDirectory());
        this.flags = new FlagStore(data);

        CharacterMarkerComponent.register(getEntityStoreRegistry());

        getCodecRegistry(Interaction.CODEC).register(
            OpenEditorInteraction.CODEC_ID, OpenEditorInteraction.class, OpenEditorInteraction.CODEC);
        getCodecRegistry(Interaction.CODEC).register(
            ToggleDebugInteraction.CODEC_ID, ToggleDebugInteraction.class, ToggleDebugInteraction.CODEC);
        getCodecRegistry(Interaction.CODEC).register(
            CharacterUseInteraction.CODEC_ID, CharacterUseInteraction.class, CharacterUseInteraction.CODEC);

        try {
            Interaction.getAssetStore().loadAssets("ThirdParty:InteractiveCharacters",
                List.of(new CharacterUseInteraction(CharacterUseInteraction.ASSET_ID)));
            RootInteraction.getAssetStore().loadAssets("ThirdParty:InteractiveCharacters",
                List.of(new RootInteraction(CharacterUseInteraction.ASSET_ID, CharacterUseInteraction.ASSET_ID)));
        } catch (Exception e) {
            ((HytaleLogger.Api) LOGGER.at(Level.WARNING).withCause(e)).log("Failed to load Use interaction assets");
        }

        getEntityStoreRegistry().registerSystem(new EnsureCharacterInteractionsSystem());
        getEntityStoreRegistry().registerSystem(new DefaultAnimationSystem());
        getEntityStoreRegistry().registerSystem(new ProximitySystem());
        getEntityStoreRegistry().registerSystem(new LoopSystem());
        getEntityStoreRegistry().registerSystem(new DebugDisplaySystem());
        getEntityStoreRegistry().registerSystem(new NavStopSystem());

        ModuleRegistry.register(new CommandModule());
        ModuleRegistry.register(new ItemModule());
        ModuleRegistry.register(new RemoveItemModule());
        ModuleRegistry.register(new ConditionalModule());
        ModuleRegistry.register(new FlagModule());
        ModuleRegistry.register(new MathModule());
        ModuleRegistry.register(new AnimationModule());
        ModuleRegistry.register(new SoundModule());
        ModuleRegistry.register(new WaitModule());
        ModuleRegistry.register(new HotbarModule());
        ModuleRegistry.register(new ComboModule());
        ModuleRegistry.register(new FunctionModule());
        ModuleRegistry.register(new NavigateModule());
        ModuleRegistry.register(new StopModule());
        ModuleRegistry.register(new RoleModule());
        ModuleRegistry.register(new ComponentModule());

        LOGGER.at(Level.INFO).log("InteractiveCharacters setup complete");
    }

    @Override
    protected void start() {
        data.load();
        EditableUi.install(getDataDirectory());
        getCommandRegistry().registerCommand(new IcCommand());
        getEventRegistry().register(PlayerDisconnectEvent.class, this::onPlayerDisconnect);
        UpdateChecker.checkForUpdatesAsync(LOGGER, manifestVersion());
        LOGGER.at(Level.INFO).log("InteractiveCharacters started (/ic command registered)");
    }

    /** Close any open Interactive Characters page when its player leaves, so it can't linger or leak. */
    private void onPlayerDisconnect(@Nonnull PlayerDisconnectEvent event) {
        try {
            Ref<EntityStore> ref = event.getPlayerRef().getReference();
            if (ref == null || !ref.isValid()) return;
            Store<EntityStore> store = ref.getStore();
            if (store == null) return;
            Player player = store.getComponent(ref, Player.getComponentType());
            if (player == null) return;
            PageManager pages = player.getPageManager();
            CustomUIPage page = pages.getCustomPage();
            if (page != null && page.getClass().getName().startsWith("dev.ehko.interactivecharacters.")) {
                pages.setPage(ref, store, Page.None);
            }
        } catch (Exception e) {
            LOGGER.at(Level.FINE).log("Could not close editor UI on disconnect: %s", e.getMessage());
        }
    }

    @Nullable
    private String manifestVersion() {
        try (java.io.InputStream in = getClass().getResourceAsStream("/manifest.json")) {
            if (in == null) return null;
            String json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"Version\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
            return m.find() ? m.group(1) : null;
        } catch (java.io.IOException e) {
            return null;
        }
    }

    public int reloadUi() {
        return EditableUi.reload(getDataDirectory());
    }

    public boolean claimFirstEditorUse() {
        java.nio.file.Path marker = getDataDirectory().resolve(".editor-welcomed");
        if (java.nio.file.Files.exists(marker)) return false;
        try {
            java.nio.file.Files.createFile(marker);
            return true;
        } catch (java.nio.file.FileAlreadyExistsException e) {
            return false;
        } catch (java.io.IOException e) {
            LOGGER.at(Level.WARNING).log("Could not write first-use marker: %s", e.getMessage());
            return false;
        }
    }

    private static final String DEFAULT_WELCOME =
        "Hi there! Thank you for using Interactive Characters!\n\nThis has been a passion project of mine since Feburary 2026 and I finally get to share it with everyone!\nI wanted to make a way for everyone to make cool NPCs without learning ECS, the JSON Asset Editor, and all of its quirks.\n\nOf course, I likely missed stuff or there's stuff you want added, i've made the plugin very extendible, but if there's something you want added or fixed, the best thing you can do is let me know.\n\nYou can use /ic guide to learn about everything, and i'd love to see whatever you create!\nOnce again, thank you for using Interactive Characters!\n\n- ehko";

    @Nonnull
    public String welcomeMessage() {
        try (java.io.InputStream in = getClass().getResourceAsStream("/welcome.txt")) {
            if (in != null) return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException ignored) {
        }
        return DEFAULT_WELCOME;
    }

    @Override
    protected void shutdown() {
        instance = null;
        LOGGER.at(Level.INFO).log("InteractiveCharacters shutdown complete");
    }
}
