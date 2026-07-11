package dev.ehko.interactivecharacters.ui;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Archetype;
import com.hypixel.hytale.component.ComponentAccessor;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.ToClientPacket;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.protocol.packets.interface_.Page;
import com.hypixel.hytale.protocol.packets.player.AddOrUpdateTriggerVolumeDisplay;
import com.hypixel.hytale.protocol.packets.player.RemoveTriggerVolumeDisplay;
import com.hypixel.hytale.protocol.packets.player.TriggerVolumeDisplayEntry;
import com.hypixel.hytale.protocol.packets.player.TriggerVolumeShapeType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.protocol.packets.interface_.NotificationStyle;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.asset.type.item.config.Item;
import com.hypixel.hytale.server.core.asset.type.model.config.ModelAsset;
import com.hypixel.hytale.server.core.asset.type.soundevent.config.SoundEvent;
import com.hypixel.hytale.server.core.entity.entities.player.windows.ContainerWindow;
import com.hypixel.hytale.server.core.entity.nameplate.Nameplate;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.InventoryUtils;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.modules.entity.component.EntityScaleComponent;
import com.hypixel.hytale.server.core.modules.entity.component.Interactable;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.component.Invulnerable;
import com.hypixel.hytale.server.core.ui.DropdownEntryInfo;
import com.hypixel.hytale.server.core.ui.ItemGridSlot;
import com.hypixel.hytale.server.core.ui.LocalizableString;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.HytaleServer;
import com.hypixel.hytale.server.core.entity.UUIDComponent;
import com.hypixel.hytale.server.npc.entities.NPCEntity;
import com.hypixel.hytale.server.npc.NPCPlugin;
import com.hypixel.hytale.server.npc.role.Role;
import com.hypixel.hytale.server.npc.systems.RoleChangeSystem;
import dev.ehko.interactivecharacters.InteractiveCharactersPlugin;
import dev.ehko.interactivecharacters.UpdateChecker;
import dev.ehko.interactivecharacters.condition.ConditionModule;
import dev.ehko.interactivecharacters.condition.ConditionRegistry;
import dev.ehko.interactivecharacters.inspect.ComponentFields;
import dev.ehko.interactivecharacters.inspect.NpcInspection;
import dev.ehko.interactivecharacters.model.InteractionProfile;
import dev.ehko.interactivecharacters.model.Node;
import dev.ehko.interactivecharacters.module.ModuleField;
import dev.ehko.interactivecharacters.module.ModuleRegistry;
import dev.ehko.interactivecharacters.module.NodeModule;
import dev.ehko.interactivecharacters.trigger.TriggerModule;
import dev.ehko.interactivecharacters.trigger.TriggerRegistry;
import dev.ehko.interactivecharacters.model.RuleSpec;
import dev.ehko.interactivecharacters.model.TriggerDef;
import dev.ehko.interactivecharacters.runtime.IcContext;
import dev.ehko.interactivecharacters.npc.CharacterMarkerComponent;
import dev.ehko.interactivecharacters.store.YamlStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.Locale;
import java.util.Map;

public final class CharacterEditorPage extends InteractiveCustomUIPage<CharacterEditorPage.Data> {

    private static final String UI = "InteractiveCharacters/Pages/CharacterEditor.ui";
    private static final int PROFILE_SLOTS = 8;
    private static final String TAB_NONE = "none";
    private static final String TAB_COMPONENTS = "components";
    private static final String TAB_INTERACTIONS = "interactions";
    private static final String TAB_IDENTITY = "identity";
    private static final String TAB_INVENTORY = "inventory";

    private final PlayerRef playerRef;
    private Ref<EntityStore> npcRef;
    private NpcInspection inspection;

    private String tab = TAB_NONE;
    @Nullable private String selectedComp;
    private String compFilter = "";
    private String interactionView = "home";
    @Nullable private String selectedNodeId;
    @Nullable private String menuNodeId;
    @Nullable private String menuGroup;
    private final java.util.Set<String> collapsedFolders = new java.util.HashSet<>();
    private String nodeFilter = "";
    private final java.util.Map<String, String> ddSearch = new java.util.HashMap<>();
    private String modPickerProvider;
    private boolean rangeDisplayShown = false;
    private String modal = "none";
    private boolean quickstartChecked = false;
    private boolean pendingQuickstart = false;
    private boolean updateChecked = false;
    private final List<Toast> toasts = new ArrayList<>();
    private int toastGen = 0;
    @Nullable private World pageWorld;
    private volatile boolean closed = false;
    private static final long TOAST_MS = 4000;
    private static final int MAX_TOASTS = 4;

    private record Toast(Message msg, NotificationStyle style, int gen) {}
    private String ruleModalTab = "builtin";
    private String ruleModalType = "variable";
    private String ruleModalSearch = "";
    private int ruleEditIndex = -1;
    private String rmScope = "player", rmName = "", rmOp = "set", rmCompare = "";
    private String rmItem = "", rmCount = "", rmPerm = "", rmChance = "";
    private String rmVal1 = "", rmVal2 = "";
    private String nodeModalTab = "builtin";
    private String nodeModalType = "dialogue";
    private String nodeModalSearch = "";
    private String nodeModalName = "";
    private String trigModalTab = "builtin";
    private String trigModalType = "use";
    private String trigModalSearch = "";
    private String trigModalName = "";

    private String modelFilter = "";
    @Nullable private String selectedModel;
    private float identScale = 1.0f;
    private boolean nameplateOn;
    private boolean interactableOn;
    private boolean invulnerableOn;

    private static final int[] SECTION_IDS = {
        InventoryComponent.ARMOR_SECTION_ID, InventoryComponent.HOTBAR_SECTION_ID,
        InventoryComponent.STORAGE_SECTION_ID, InventoryComponent.UTILITY_SECTION_ID,
        InventoryComponent.TOOLS_SECTION_ID, InventoryComponent.BACKPACK_SECTION_ID };
    private static final String[] SECTION_SEC = { "#SecArmor", "#SecHotbar", "#SecStorage", "#SecUtility", "#SecTools", "#SecBackpack" };
    private static final String[] SECTION_GRID = { "#ArmorGrid", "#HotbarGrid", "#StorageGrid", "#UtilityGrid", "#ToolsGrid", "#BackpackGrid" };
    private static final String[] SECTION_EDIT = { "#EditArmor", "#EditHotbar", "#EditStorage", "#EditUtility", "#EditTools", "#EditBackpack" };
    private static final String[] SECTION_NAME = { "Armor", "Hotbar", "Storage", "Utility", "Tools", "Backpack" };

    public CharacterEditorPage(@Nonnull PlayerRef playerRef, @Nonnull Ref<EntityStore> npcRef,
                               @Nonnull NpcInspection inspection) {
        super(playerRef, CustomPageLifetime.CanDismiss, Data.CODEC);
        this.playerRef = playerRef;
        this.npcRef = npcRef;
        this.inspection = inspection;
        this.selectedModel = (inspection.modelId != null && !inspection.modelId.startsWith("(")) ? inspection.modelId : null;
        this.nameplateOn = inspection.components.contains("Nameplate");
        this.interactableOn = inspection.components.contains("Interactable");
        this.invulnerableOn = inspection.components.contains("Invulnerable");
        this.identScale = inspection.scale;
    }

    public static void open(@Nonnull PlayerRef player, @Nonnull Ref<EntityStore> npcRef) {
        Ref<EntityStore> ref = player.getReference();
        if (ref == null || !ref.isValid() || !npcRef.isValid()) return;
        Store<EntityStore> store = ref.getStore();
        if (store == null) return;
        Player component = store.getComponent(ref, Player.getComponentType());
        if (component == null) return;
        component.getPageManager().openCustomPage(ref, store,
            new CharacterEditorPage(player, npcRef, NpcInspection.of(store, npcRef)));
    }


    @Override
    public void build(@Nonnull Ref<EntityStore> ref,
                      @Nonnull UICommandBuilder ui,
                      @Nonnull UIEventBuilder events,
                      @Nonnull Store<EntityStore> store) {
        ui.append(UI);
        try { this.pageWorld = ((EntityStore) store.getExternalData()).getWorld(); } catch (Exception ignored) { }

        if (!quickstartChecked) {
            quickstartChecked = true;
            CharacterMarkerComponent qm = store.getComponent(npcRef, CharacterMarkerComponent.getComponentType());
            boolean needsQs = qm == null || (!qm.isConfigured() && qm.getProfileId().isBlank());
            if (InteractiveCharactersPlugin.getInstance().claimFirstEditorUse()) {
                modal = "welcome";
                pendingQuickstart = needsQs;
            } else if (needsQs) {
                modal = "quickstart";
            }
        }

        if (!updateChecked) {
            updateChecked = true;
            String update = UpdateChecker.availableUpdate();
            if (update != null) {
                queueToast(Message.raw("Interactive Characters v" + update + " is available! Update from GitHub releases."),
                    NotificationStyle.Success);
            }
        }

        ui.set("#InfoModel.Text", inspection.modelId);
        ui.set("#InfoId.Text", inspection.entityId);
        ui.set("#InfoManaged.Text", inspection.managed ? "Yes" : "No");

        styleTab(ui, events, "#TabComponents", "COMPONENTS", TAB_COMPONENTS);
        styleTab(ui, events, "#TabInteractions", "INTERACTIONS", TAB_INTERACTIONS);
        styleTab(ui, events, "#TabIdentity", "IDENTITY", TAB_IDENTITY);
        styleTab(ui, events, "#TabInventory", "INVENTORY", TAB_INVENTORY);
        boolean comp = TAB_COMPONENTS.equals(tab), inter = TAB_INTERACTIONS.equals(tab),
            ident = TAB_IDENTITY.equals(tab), inv = TAB_INVENTORY.equals(tab);
        ui.set("#PaneHub.Visible", !comp && !inter && !ident && !inv);
        renderToasts(ui);
        ui.set("#HubText.Text", "Inspect and edit this character.\n\nChoose Components, Interactions, Identity, or Inventory from the tabs above to get started.");
        ui.set("#PaneComponents.Visible", comp);
        ui.set("#PaneInteractions.Visible", inter);
        ui.set("#PaneIdentity.Visible", ident);
        ui.set("#PaneInventory.Visible", inv);

        if (comp) buildComponents(ui, events, store);
        else if (inter) buildInteractions(ui, events, store);
        else if (ident) buildIdentity(ui, events);
        else if (inv) buildInventory(ui, events, store);

        buildInvFlyout(ui, events, store);
        bind(events, CustomUIEventBindingType.MouseEntered, "#TabInventory",
            EventData.of(Data.KEY_ACTION, Data.ACTION_FLYOUT_SHOW));
        bind(events, CustomUIEventBindingType.MouseEntered, "#TabComponents",
            EventData.of(Data.KEY_ACTION, Data.ACTION_FLYOUT_HIDE));
        bind(events, CustomUIEventBindingType.MouseEntered, "#TabInteractions",
            EventData.of(Data.KEY_ACTION, Data.ACTION_FLYOUT_HIDE));
        bind(events, CustomUIEventBindingType.MouseEntered, "#TabIdentity",
            EventData.of(Data.KEY_ACTION, Data.ACTION_FLYOUT_HIDE));

        buildModals(ui, events);
        buildNodeMenu(ui, events);
        buildGroupMenu(ui, events);
        updateRangeDisplay(store);
    }

    @Override
    public void onDismiss(@Nonnull Ref<EntityStore> ref, @Nonnull Store<EntityStore> store) {
        closed = true;
        if (rangeDisplayShown) {
            clearRangeDisplay();
            rangeDisplayShown = false;
        }
        super.onDismiss(ref, store);
    }


    private void updateRangeDisplay(@Nonnull Store<EntityStore> store) {
        boolean show = TAB_INTERACTIONS.equals(tab) && !"home".equals(interactionView)
            && "proximity".equals(currentTriggerType());
        if (show) {
            sendRangeDisplay(store);
            rangeDisplayShown = true;
        } else if (rangeDisplayShown) {
            clearRangeDisplay();
            rangeDisplayShown = false;
        }
    }

    private void sendRangeDisplay(@Nonnull Store<EntityStore> store) {
        if (!npcRef.isValid()) return;
        TransformComponent t = store.getComponent(npcRef, TransformComponent.getComponentType());
        if (t == null) return;
        TriggerDef trig = currentTrigger();
        float range = (trig != null && trig.isProximity() && trig.range > 0f) ? trig.range : 5f;
        Vector3d p = t.getPosition();

        TriggerVolumeDisplayEntry entry = new TriggerVolumeDisplayEntry();
        entry.shapeType = TriggerVolumeShapeType.Cylinder;
        entry.position = new Vector3f((float) p.x, (float) p.y, (float) p.z);
        entry.dimensions = new Vector3f(range, range, range);
        entry.color = new Vector3f(0.83f, 0.69f, 0.22f);
        entry.opacity = 0.28f;
        try {
            playerRef.getPacketHandler().write((ToClientPacket) new AddOrUpdateTriggerVolumeDisplay(rangeVolumeId(), entry));
        } catch (RuntimeException ignored) {
        }
    }

    private void clearRangeDisplay() {
        try {
            playerRef.getPacketHandler().write((ToClientPacket) new RemoveTriggerVolumeDisplay(rangeVolumeId()));
        } catch (RuntimeException ignored) {
        }
    }

    @Nonnull
    private String rangeVolumeId() {
        return "ic_prox_" + inspection.entityId;
    }

    private void buildNodeMenu(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        boolean open = menuNodeId != null;
        ui.set("#NodeMenu.Visible", open);
        if (!open) return;
        ui.set("#NodeMenuTitle.Text", "Node: " + menuNodeId);
        ui.set("#MenuRename.Value", menuNodeId);
        List<Node> nodes = loadNodes();
        String curFolder = "";
        for (Node n : nodes) if (n.id.equals(menuNodeId)) { curFolder = n.folder; break; }
        List<DropdownEntryInfo> groupEntries = new ArrayList<>();
        groupEntries.add(new DropdownEntryInfo(LocalizableString.fromString("(None)"), ""));
        for (String g : groupsUnion(nodes)) groupEntries.add(new DropdownEntryInfo(LocalizableString.fromString(g), g));
        ui.set("#MenuFolder.Entries", groupEntries);
        ui.set("#MenuFolder.Value", curFolder);
        bind(events, CustomUIEventBindingType.ValueChanged, "#MenuFolder",
            EventData.of(Data.KEY_ACTION, Data.ACTION_MOVE_FOLDER).append(Data.KEY_MENU_FOLDER, "#MenuFolder.Value"));
        bind(events, CustomUIEventBindingType.Activating, "#NodeMenuBackdrop",
            EventData.of(Data.KEY_ACTION, Data.ACTION_MENU_CLOSE));
        bind(events, CustomUIEventBindingType.Activating, "#MenuCancelBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_MENU_CLOSE));
        bind(events, CustomUIEventBindingType.Activating, "#MenuRenameBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_RENAME_NODE).append(Data.KEY_RENAME, "#MenuRename.Value"));
        bind(events, CustomUIEventBindingType.Activating, "#MenuDupBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_DUP_NODE));
        bind(events, CustomUIEventBindingType.Activating, "#MenuStartBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_SET_START));
        bind(events, CustomUIEventBindingType.Activating, "#MenuRemoveBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_DELETE_NODE));
    }

    private void buildGroupMenu(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        boolean open = menuGroup != null;
        ui.set("#GroupMenu.Visible", open);
        if (!open) return;
        ui.set("#GroupMenuTitle.Text", "Group: " + menuGroup);
        ui.set("#GroupRename.Value", menuGroup);
        bind(events, CustomUIEventBindingType.Activating, "#GroupMenuBackdrop",
            EventData.of(Data.KEY_ACTION, Data.ACTION_MENU_CLOSE));
        bind(events, CustomUIEventBindingType.Activating, "#GroupCancelBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_MENU_CLOSE));
        bind(events, CustomUIEventBindingType.Activating, "#GroupRenameBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_RENAME_GROUP).append(Data.KEY_GROUP_RENAME, "#GroupRename.Value"));
        bind(events, CustomUIEventBindingType.Activating, "#GroupDeleteBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_DELETE_GROUP));
    }

    private void renameGroup(@Nullable String oldName, @Nullable String rawNew) {
        if (oldName == null || oldName.isEmpty()) return;
        String name = folderSafe(rawNew);
        if (name.isEmpty() || name.equalsIgnoreCase(oldName)) return;
        List<Node> nodes = loadNodes();
        for (Node n : nodes) if (n.folder.equalsIgnoreCase(oldName)) n.folder = name;
        persistNodes(nodes);
        List<TriggerDef> list = manifestTriggers();
        for (TriggerDef t : list) {
            if (!t.id.equals(interactionView)) continue;
            t.groups.removeIf(g -> g.equalsIgnoreCase(oldName) || g.equalsIgnoreCase(name));
            t.groups.add(name);
            break;
        }
        saveManifest(list);
        if (collapsedFolders.remove(oldName)) collapsedFolders.add(name);
    }

    private void deleteGroup(@Nullable String name) {
        if (name == null || name.isEmpty()) return;
        List<Node> nodes = loadNodes();
        for (Node n : nodes) if (n.folder.equalsIgnoreCase(name)) n.folder = "";
        persistNodes(nodes);
        List<TriggerDef> list = manifestTriggers();
        for (TriggerDef t : list) {
            if (!t.id.equals(interactionView)) continue;
            t.groups.removeIf(g -> g.equalsIgnoreCase(name));
            break;
        }
        saveManifest(list);
        collapsedFolders.remove(name);
    }

    private void buildWelcomeModal(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        ui.set("#WelcomeBody.Text", InteractiveCharactersPlugin.getInstance().welcomeMessage());
        bind(events, CustomUIEventBindingType.Activating, "#WelcomeBackdrop", EventData.of(Data.KEY_ACTION, Data.ACTION_CLOSE_MODAL));
        bind(events, CustomUIEventBindingType.Activating, "#WelcomeClose", EventData.of(Data.KEY_ACTION, Data.ACTION_CLOSE_MODAL));
    }

    private void buildModals(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        boolean exp = "export".equals(modal);
        boolean imp = "import".equals(modal);
        boolean rule = "rule".equals(modal);
        boolean nodeAdd = "node".equals(modal);
        boolean trigAdd = "trigger".equals(modal);
        boolean qs = "quickstart".equals(modal);
        boolean welcome = "welcome".equals(modal);
        ui.set("#ExportModal.Visible", exp);
        ui.set("#ImportModal.Visible", imp);
        ui.set("#RuleModal.Visible", rule);
        ui.set("#NodeAddModal.Visible", nodeAdd);
        ui.set("#TrigAddModal.Visible", trigAdd);
        ui.set("#QuickstartModal.Visible", qs);
        ui.set("#WelcomeModal.Visible", welcome);
        if (rule) buildRuleModal(ui, events);
        if (nodeAdd) buildNodeAddModal(ui, events);
        if (trigAdd) buildTriggerAddModal(ui, events);
        if (qs) buildQuickstartModal(ui, events);
        if (welcome) buildWelcomeModal(ui, events);

        if (exp) {
            String def = (inspection.modelId == null || inspection.modelId.startsWith("(")) ? "" : inspection.modelId;
            ui.set("#ExportName.Value", def);
            bind(events, CustomUIEventBindingType.Activating, "#ExportBackdrop",
                EventData.of(Data.KEY_ACTION, Data.ACTION_CLOSE_MODAL));
            bind(events, CustomUIEventBindingType.Activating, "#ExportCancel",
                EventData.of(Data.KEY_ACTION, Data.ACTION_CLOSE_MODAL));
            bind(events, CustomUIEventBindingType.Activating, "#ExportConfirm",
                EventData.of(Data.KEY_ACTION, Data.ACTION_EXPORT).append(Data.KEY_EXPORT_NAME, "#ExportName.Value"));
        }
        if (imp) {
            List<String> models = InteractiveCharactersPlugin.getInstance().data().templateModels();
            List<DropdownEntryInfo> entries = new ArrayList<>();
            for (String m : models) entries.add(new DropdownEntryInfo(LocalizableString.fromString(m), m));
            ui.set("#ImportModalPick.Entries", entries);
            String def = models.contains(inspection.modelId) ? inspection.modelId
                : (models.isEmpty() ? "" : models.get(0));
            ui.set("#ImportModalPick.Value", def);
            ui.set("#ImportModalEmpty.Visible", models.isEmpty());
            ui.set("#ImportConfirm.Visible", !models.isEmpty());
            bind(events, CustomUIEventBindingType.Activating, "#ImportBackdrop",
                EventData.of(Data.KEY_ACTION, Data.ACTION_CLOSE_MODAL));
            bind(events, CustomUIEventBindingType.Activating, "#ImportCancel",
                EventData.of(Data.KEY_ACTION, Data.ACTION_CLOSE_MODAL));
            bind(events, CustomUIEventBindingType.Activating, "#ImportConfirm",
                EventData.of(Data.KEY_ACTION, Data.ACTION_IMPORT)
                    .append(Data.KEY_IMPORT_MODEL, "#ImportModalPick.Value")
                    .append(Data.KEY_MERGE, "#MergeToggle.Value"));
        }
    }

    private void buildQuickstartModal(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        List<String> models = InteractiveCharactersPlugin.getInstance().data().templateModels();
        List<DropdownEntryInfo> tmpl = new ArrayList<>();
        tmpl.add(new DropdownEntryInfo(LocalizableString.fromString("(none)"), ""));
        for (String m : models) tmpl.add(new DropdownEntryInfo(LocalizableString.fromString(m), m));
        ui.set("#QsImportPick.Entries", tmpl);
        ui.set("#QsImportPick.Value", "");
        ui.set("#QsImportEmpty.Visible", models.isEmpty());

        ui.set("#QsNameplate.Value", inspection.name.startsWith("(") ? "" : inspection.name);
        ui.set("#QsInteractable.Value", true);
        ui.set("#QsInvulnerable.Value", invulnerableOn);

        List<DropdownEntryInfo> moveModes = new ArrayList<>();
        moveModes.add(new DropdownEntryInfo(LocalizableString.fromString("Original (entity AI)"), "original"));
        moveModes.add(new DropdownEntryInfo(LocalizableString.fromString("Controllable (forced nav)"), "controllable"));
        moveModes.add(new DropdownEntryInfo(LocalizableString.fromString("Wander (auto-roam)"), "wander"));
        ui.set("#QsMoveMode.Entries", moveModes);
        ui.set("#QsMoveMode.Value", "original");

        bind(events, CustomUIEventBindingType.Activating, "#QsBackdrop",
            EventData.of(Data.KEY_ACTION, Data.ACTION_QUICKSTART_SKIP));
        bind(events, CustomUIEventBindingType.Activating, "#QsSkip",
            EventData.of(Data.KEY_ACTION, Data.ACTION_QUICKSTART_SKIP));
        bind(events, CustomUIEventBindingType.Activating, "#QsSave",
            EventData.of(Data.KEY_ACTION, Data.ACTION_QUICKSTART_SAVE)
                .append(Data.KEY_IMPORT_MODEL, "#QsImportPick.Value")
                .append(Data.KEY_NAMEPLATE, "#QsNameplate.Value")
                .append(Data.KEY_INTERACTABLE, "#QsInteractable.Value")
                .append(Data.KEY_INVULNERABLE, "#QsInvulnerable.Value")
                .append(Data.KEY_MOVE_MODE, "#QsMoveMode.Value"));
    }

    private static void bind(@Nonnull UIEventBuilder events, @Nonnull CustomUIEventBindingType type,
                             @Nonnull String selector, @Nonnull EventData data) {
        events.addEventBinding(type, selector, data, false);
    }

    private void styleTab(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events,
                          @Nonnull String selector, @Nonnull String text, @Nonnull String id) {
        boolean active = id.equals(tab);
        ui.set(selector + "Label.TextSpans", Message.raw(text).color(active ? new Color(0xFFFFFF) : new Color(0x7C8B99)));
        ui.set(selector + "Underline.Visible", active);
        bind(events,CustomUIEventBindingType.Activating, selector,
            EventData.of(Data.KEY_ACTION, Data.ACTION_TAB).append(Data.KEY_TAB, id));
    }

    private void buildComponents(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events,
                                 @Nonnull Store<EntityStore> store) {
        ui.set("#CompSearch.Value", compFilter);
        bind(events,CustomUIEventBindingType.ValueChanged, "#CompSearch",
            EventData.of(Data.KEY_ACTION, Data.ACTION_SEARCH).append(Data.KEY_SEARCH, "#CompSearch.Value"));

        appendCompRows(ui, events);

        List<String[]> addable = ComponentFields.addable(store, npcRef);
        String compQ = ddSearch.getOrDefault("addcomp", "").trim().toLowerCase();
        List<DropdownEntryInfo> options = new ArrayList<>();
        String firstId = null;
        for (String[] c : addable) {
            if (!compQ.isEmpty() && !c[1].toLowerCase().contains(compQ) && !c[0].toLowerCase().contains(compQ)) continue;
            options.add(new DropdownEntryInfo(LocalizableString.fromString(c[1]), c[0]));
            if (firstId == null) firstId = c[0];
        }
        ui.set("#AddCompDropdown.Entries", options);
        if (firstId != null) ui.set("#AddCompDropdown.Value", firstId);
        ui.set("#AddCompSearch.Value", ddSearch.getOrDefault("addcomp", ""));
        bind(events, CustomUIEventBindingType.ValueChanged, "#AddCompSearch",
            EventData.of(Data.KEY_ACTION, Data.ACTION_DD_SEARCH).append(Data.KEY_DD_ID, "addcomp").append(Data.KEY_DD_SEARCH, "#AddCompSearch.Value"));
        ui.set("#AddCompBtn.Visible", !options.isEmpty());
        bind(events, CustomUIEventBindingType.Activating, "#AddCompBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_ADD_COMP).append(Data.KEY_ADD_COMP, "#AddCompDropdown.Value"));

        ComponentType<EntityStore, ?> type = (selectedComp == null) ? null : typeOf(store, selectedComp);
        boolean canEdit = type != null;
        ui.set("#CompFieldHeading.Text", selectedComp == null ? "Select a component" : selectedComp);
        ui.set("#CompRaw.Visible", canEdit);
        if (canEdit) {
            ui.set("#CompRawEditor.Value", ComponentFields.readRaw(store, npcRef, type));
        }

        EventData save = EventData.of(Data.KEY_ACTION, Data.ACTION_SAVE_COMP)
            .append(Data.KEY_RAW, "#CompRawEditor.Value");
        ui.set("#CompSaveBtn.Visible", canEdit);
        bind(events, CustomUIEventBindingType.Activating, "#CompSaveBtn", save);

        ui.set("#RemoveCompBtn.Visible", selectedComp != null);
        bind(events, CustomUIEventBindingType.Activating, "#RemoveCompBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_REMOVE_COMP));
    }

    private void appendCompRows(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        String filter = compFilter.trim().toLowerCase();
        for (int i = 0; i < inspection.components.size(); i++) {
            String name = inspection.components.get(i);
            if (!filter.isEmpty() && !name.toLowerCase().contains(filter)) continue;
            String bg = name.equals(selectedComp) ? "#26334A" : "#00000000";
            ui.appendInline("#CompList",
                "Button #Comp" + i + " { Anchor: (Height: 24, Bottom: 2); "
                    + "Style: ( Default: (Background: " + bg + "), Hovered: (Background: #26334A), Pressed: (Background: #1A2333) ); "
                    + "Label { Anchor: (Full: 0); Padding: (Horizontal: 8); "
                    + "Style: (FontSize: 13, TextColor: #C8D4E6, VerticalAlignment: Center); Text: \"" + name + "\"; } }");
            bind(events,CustomUIEventBindingType.Activating, "#Comp" + i,
                EventData.of(Data.KEY_COMP, name));
        }
    }

    private void refreshCompList() {
        UICommandBuilder ui = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        ui.clear("#CompList");
        appendCompRows(ui, events);
        sendUpdate(ui, events, false);
    }

    private static final String[] NODE_TYPES = { "dialogue", "item", "removeitem", "command", "conditional", "flag", "math", "animation", "sound", "wait", "hotbar", "combo", "function", "component", "navigate", "stop", "role" };
    private static final String[][] NODE_TILES = {
        { "dialogue",    "Dialogue",    "#5B9BD5", "Cloth_Block_Wool_Blue",   "Show a dialogue box: speaker, text, and clickable choices that branch the conversation." },
        { "item",        "Give item",   "#5BD580", "Cloth_Block_Wool_Green",  "Give the interacting player one or more items." },
        { "removeitem",  "Remove item", "#D56B5B", "Cloth_Block_Wool_Red",    "Remove one or more items from the interacting player's inventory." },
        { "command",     "Command",     "#A86BE0", "Cloth_Block_Wool_Purple", "Run a console command, as the player or as the server. %player% and %scope:var% are substituted." },
        { "conditional", "Branch (if)", "#E0A86B", "Cloth_Block_Wool_Orange", "Check a condition, then continue one of two ways (if true / if false)." },
        { "flag",        "Variable",    "#5BD5D5", "Cloth_Block_Wool_Cyan",   "Set, add to, subtract from, or clear a scoped variable (player / character / global / temp)." },
        { "math",        "Math",        "#6FA8DC", "Cloth_Block_Wool_Cyan",   "Compute A <op> B (add, subtract, multiply, divide, modulo, min/max, power, random) and store the result in a variable. Operands can be numbers or refs like %temp:score%." },
        { "animation",   "Animation",   "#E06BB5", "Cloth_Block_Wool_Pink",   "Play or stop an animation on the NPC - for everyone, or just the interacting player." },
        { "sound",       "Sound",       "#E0D56B", "Cloth_Block_Wool_Yellow", "Play a sound at the NPC - for everyone nearby, or just the interacting player." },
        { "wait",        "Wait",        "#9BA7B5", "Cloth_Block_Wool_White",  "Pause the graph, then continue after a delay in seconds." },
        { "hotbar",      "Held item",   "#E06B6B", "Cloth_Block_Wool_Red",    "Set which hotbar slot the NPC actively holds / wields." },
        { "combo",       "Combo",       "#888888", "Cloth_Block_Wool_Black",  "Fire several nodes at once, then continue to this node's next." },
        { "function",    "Run function","#6B9BE0", "Cloth_Block_Wool_Blue",   "Run a saved, named node tree (a function) inline, then continue. Make one by exporting a tree." },
        { "component",   "Component",   "#8FA8C0", "Tool_Hammer_Iron",        "Add, set, or remove an ECS component on the NPC. Set uses raw JSON from the Components tab." },
        { "navigate",    "Navigate",    "#7FB069", "Cloth_Block_Wool_Green_Light", "Make the NPC walk to a target: forward, or go to a position / player / trigger volume. Needs the Controllable movement mode (Identity tab)." },
        { "stop",        "Stop",        "#D9534F", "Cloth_Block_Wool_Gray",   "Interrupt what the NPC is doing: stop its movement and/or cancel its running wait-loops, then continue to do something else." },
        { "role",        "Set role",    "#A88BD0", "Cloth_Block_Wool_Purple_Light", "Switch the NPC's role / movement mode at runtime: Controllable (forced nav), Wander, back to its Original role, or any role id. Lets a trigger flip the NPC's whole brain." } };
    private static final String[][] TRIGGER_TILES = {
        { "use",       "On Use (F)",    "#5B9BD5", "Cloth_Block_Wool_Blue",   "Fires when a player presses F (Use) on this NPC - the classic talk / interact trigger." },
        { "proximity", "On Proximity",  "#E0A86B", "Cloth_Block_Wool_Orange", "Fires when a player comes within range of this NPC. Set the radius + cooldown in its settings." },
        { "loop",      "Loop",          "#9B6BE0", "Cloth_Block_Wool_Purple", "Fires every few seconds (its interval) while a player is nearby - the NPC's autonomous 'think' tick. Use entry rules (distance, line-of-sight, variables) to decide what it does: chase, patrol, react." } };
    private static final String OTHER_VALUE = "__other__";
    private static final String OTHER_LABEL = "(Other - custom id)";
    private static final String CONTROLLABLE_ROLE = "Ic_Controllable";
    private static final String WANDER_ROLE = "Ic_Wander";
    private static final String[][] SOUND_MODES = {
        { "global", "Play (everyone)" }, { "private", "Play (only interactor)" } };
    private static final int MAX_COMBO = 6;
    private static final String[][] FLAG_SCOPES = {
        { "player", "Player (the interactor)" }, { "character", "Character (this NPC)" }, { "global", "Global (world)" } };
    private static final String[][] RULE_OPS = {
        { "set", "is set" }, { "unset", "is NOT set" },
        { "eq", "equals  (==)" }, { "ne", "not equals  (!=)" },
        { "gt", "greater than  (>)" }, { "lt", "less than  (<)" },
        { "gte", "at least  (>=)" }, { "lte", "at most  (<=)" } };
    private static final int MAX_CHOICES = 4;
    private static final int MAX_ITEMS = 4;

    private static final String[][] INTERACTION_TYPES = { { "use", "On Use (F key)" }, { "proximity", "On Proximity" } };

    private void buildInteractionHome(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events,
                                      @Nonnull Store<EntityStore> store) {
        YamlStore data = InteractiveCharactersPlugin.getInstance().data();
        List<TriggerDef> triggers = manifestTriggers();
        ui.clear("#TriggerList");
        ui.set("#NoTriggers.Visible", triggers.isEmpty());
        for (int i = 0; i < triggers.size(); i++) {
            TriggerDef t = triggers.get(i);
            int count = data.nodes(inspection.entityId, t.id).size();
            String typeLabel = t.isProximity() ? "Proximity" : t.isLoop() ? "Loop" : "Use (F)";
            String rulesLabel = t.rules.isEmpty() ? "" : ("  ·  " + t.rules.size() + (t.rules.size() == 1 ? " rule" : " rules"));
            String meta = typeLabel + "  ·  " + count + (count == 1 ? " node" : " nodes") + rulesLabel;
            ui.appendInline("#TriggerList",
                "Group { Anchor: (Height: 40, Bottom: 8); LayoutMode: Left; Background: #1A2333(0.6); Padding: (Horizontal: 10, Vertical: 6); "
                    + "Button #Trig" + i + " { FlexWeight: 1; Style: ( Default: (Background: #00000000), Hovered: (Background: #26334A), Pressed: (Background: #141C29) ); "
                    + "Label { Anchor: (Full: 0); Padding: (Left: 4); Style: (FontSize: 13, TextColor: #E6ECF5, VerticalAlignment: Center); Text: \"" + esc(t.name) + "      " + esc(meta) + "\"; } } "
                    + "Button #TrigDel" + i + " { Anchor: (Width: 84, Height: 28, Left: 8); Style: ( Default: (Background: #3A2730), Hovered: (Background: #4A2F3A), Pressed: (Background: #2A1C24) ); "
                    + "Label { Anchor: (Full: 0); Padding: (Horizontal: 8); Style: (FontSize: 12, TextColor: #E0A0A0, HorizontalAlignment: Center, VerticalAlignment: Center); Text: \"Remove\"; } } }");
            bind(events, CustomUIEventBindingType.Activating, "#Trig" + i,
                EventData.of(Data.KEY_ACTION, Data.ACTION_INT_EDIT).append(Data.KEY_INT_TYPE, t.id));
            bind(events, CustomUIEventBindingType.Activating, "#TrigDel" + i,
                EventData.of(Data.KEY_ACTION, Data.ACTION_DELETE_TRIGGER).append(Data.KEY_INT_TYPE, t.id));
        }

        bind(events, CustomUIEventBindingType.Activating, "#OpenTrigAddBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_TRIG_ADD_OPEN));
    }

    @Nonnull
    private static String numText(float f) {
        return (f == Math.floor(f)) ? String.valueOf((int) f) : String.valueOf(f);
    }

    private void buildTriggerSettings(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events, @Nonnull TriggerDef t) {
        ui.set("#TrigName.Value", t.name);
        ui.set("#TrigProxRow.Visible", t.isProximity());
        ui.set("#TrigRange.Value", numText(t.range));
        ui.set("#TrigCooldown.Value", numText(t.cooldown));
        ui.set("#TrigLoopRow.Visible", t.isLoop());
        ui.set("#TrigInterval.Value", numText(t.interval));

        ui.clear("#RuleList");
        ui.set("#RuleEmpty.Visible", t.rules.isEmpty());
        for (int i = 0; i < t.rules.size(); i++) {
            ui.appendInline("#RuleList",
                "Group { Anchor: (Height: 34, Bottom: 6); LayoutMode: Left; Background: #1A2333(0.6); Padding: (Horizontal: 10, Vertical: 5); "
                    + "Button #Rule" + i + " { FlexWeight: 1; Style: ( Default: (Background: #00000000), Hovered: (Background: #26334A), Pressed: (Background: #141C29) ); "
                    + "Label { Anchor: (Full: 0); Padding: (Left: 4); Style: (FontSize: 12, TextColor: #C8D4E6, VerticalAlignment: Center); Text: \"" + esc(ruleSummary(t.rules.get(i))) + "\"; } } "
                    + "Button #RuleDel" + i + " { Anchor: (Width: 72, Height: 26, Left: 8); Style: ( Default: (Background: #3A2730), Hovered: (Background: #4A2F3A), Pressed: (Background: #2A1C24) ); "
                    + "Label { Anchor: (Full: 0); Padding: (Horizontal: 6); Style: (FontSize: 11, TextColor: #E0A0A0, HorizontalAlignment: Center, VerticalAlignment: Center); Text: \"Remove\"; } } }");
            bind(events, CustomUIEventBindingType.Activating, "#Rule" + i,
                EventData.of(Data.KEY_ACTION, Data.ACTION_EDIT_RULE).append(Data.KEY_RULE_IDX, String.valueOf(i)));
            bind(events, CustomUIEventBindingType.Activating, "#RuleDel" + i,
                withTrigForm(EventData.of(Data.KEY_ACTION, Data.ACTION_DELETE_RULE).append(Data.KEY_RULE_IDX, String.valueOf(i))));
        }
        bind(events, CustomUIEventBindingType.Activating, "#NewRuleBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_NEW_RULE));
        bind(events, CustomUIEventBindingType.Activating, "#SaveTriggerBtn",
            withTrigForm(EventData.of(Data.KEY_ACTION, Data.ACTION_SAVE_TRIGGER)));
    }

    @Nonnull
    private static EventData withTrigForm(@Nonnull EventData base) {
        return base.append(Data.KEY_TRIG_NAME, "#TrigName.Value")
                   .append(Data.KEY_PROX_RANGE, "#TrigRange.Value")
                   .append(Data.KEY_PROX_COOLDOWN, "#TrigCooldown.Value")
                   .append(Data.KEY_LOOP_INTERVAL, "#TrigInterval.Value");
    }

    /** Built-in condition tiles for the add-rule modal: type, label, border color, wool item icon, description. */
    private static final String[][] RULE_TILES = {
        { "variable",   "Variable",   "#5BD5D5", "Cloth_Block_Wool_Cyan",   "Check a scoped variable: is set, equals, greater than, and so on." },
        { "item",       "Item",       "#5BD580", "Cloth_Block_Wool_Green",  "Require the player to hold at least N of an item." },
        { "permission", "Permission", "#A86BE0", "Cloth_Block_Wool_Purple", "Require the player to have a permission node." },
        { "chance",     "Chance",     "#E0D56B", "Cloth_Block_Wool_Yellow", "Pass a set percentage of the time (randomly)." } };

    @Nullable
    private static String[] ruleBuiltinTile(@Nonnull String type) {
        for (String[] r : RULE_TILES) if (r[0].equals(type)) return r;
        return null;
    }

    /** Tile metadata {type,label,color,icon,description} for a condition type: built-in tile, else a registered condition's own. */
    @Nullable
    private static String[] ruleTileMeta(@Nonnull String type) {
        String[] b = ruleBuiltinTile(type);
        if (b != null) return b;
        ConditionModule c = ConditionRegistry.get(type);
        if (c != null) return new String[]{ c.id(), c.label(), c.color(), c.icon(), c.description() };
        return null;
    }

    private static boolean isBuiltinRuleType(@Nonnull String type) {
        return ruleBuiltinTile(type) != null;
    }

    @Nonnull
    private static String ruleTypeLabel(@Nonnull String type) {
        String[] m = ruleTileMeta(type);
        return m != null ? m[1] : cap(type);
    }

    @Nonnull
    private static String ruleTypeDescription(@Nonnull String type) {
        String[] m = ruleTileMeta(type);
        return m != null ? m[4] : "Custom condition added by a plugin.";
    }

    @Nonnull
    private static String ruleTypeIcon(@Nonnull String type) {
        String[] m = ruleTileMeta(type);
        return m != null ? m[3] : "Cloth_Block_Wool_Gray";
    }

    @Nonnull
    private static List<String> pluginRuleTypes() {
        List<String> out = new ArrayList<>();
        for (ConditionModule c : ConditionRegistry.all()) out.add(c.id());
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    private static boolean ruleMatch(@Nonnull String type, @Nonnull String q) {
        return type.toLowerCase().contains(q) || ruleTypeLabel(type).toLowerCase().contains(q);
    }

    private void buildRuleModal(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        ui.set("#RuleSearch.Value", ruleModalSearch);
        bind(events, CustomUIEventBindingType.ValueChanged, "#RuleSearch",
            EventData.of(Data.KEY_ACTION, Data.ACTION_RULE_SEARCH).append(Data.KEY_RA_SEARCH, "#RuleSearch.Value"));
        bind(events, CustomUIEventBindingType.Activating, "#RuleBackdrop", EventData.of(Data.KEY_ACTION, Data.ACTION_CLOSE_MODAL));
        bind(events, CustomUIEventBindingType.Activating, "#RuleTabBuiltin", EventData.of(Data.KEY_ACTION, Data.ACTION_RULE_TAB).append(Data.KEY_RA_TAB, "builtin"));
        bind(events, CustomUIEventBindingType.Activating, "#RuleTabPlugin", EventData.of(Data.KEY_ACTION, Data.ACTION_RULE_TAB).append(Data.KEY_RA_TAB, "plugin"));
        renderRuleAddDynamic(ui, events);
    }

    private void renderRuleAddDynamic(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        setCatLabel(ui, "#RuleTabBuiltinLabel", "Built-in", "builtin".equals(ruleModalTab));
        setCatLabel(ui, "#RuleTabPluginLabel", "Plugins", "plugin".equals(ruleModalTab));

        ui.set("#RuleDetailTitle.Text", ruleModalType.isEmpty() ? "-" : ruleTypeLabel(ruleModalType));
        ui.clear("#RuleDetailDesc");
        for (String line : wrapText(ruleTypeDescription(ruleModalType), 40)) {
            ui.appendInline("#RuleDetailDesc",
                "Label { Anchor: (Height: 16, Bottom: 2); Style: (FontSize: 12, TextColor: #96A9BE); Text: \"" + esc(line) + "\"; }");
        }
        ui.set("#RuleDetailIcon.Slots", new ItemGridSlot[]{ new ItemGridSlot(new ItemStack(ruleTypeIcon(ruleModalType), 1)) });

        ui.clear("#RuleGrid");
        String q = ruleModalSearch.trim().toLowerCase();
        List<String> builtin = new ArrayList<>();
        for (String[] r : RULE_TILES) builtin.add(r[0]);
        List<String> plugin = pluginRuleTypes();
        int shown;
        if (!q.isEmpty()) {
            List<String> all = new ArrayList<>();
            for (String t : builtin) if (ruleMatch(t, q)) all.add(t);
            for (String t : plugin) if (ruleMatch(t, q)) all.add(t);
            for (int i = 0; i < all.size(); i++) appendRuleRow(ui, events, i, all.get(i));
            shown = all.size();
        } else if ("plugin".equals(ruleModalTab)) {
            for (int i = 0; i < plugin.size(); i++) appendRuleRow(ui, events, i, plugin.get(i));
            shown = plugin.size();
        } else {
            appendRuleGrid(ui, events, builtin);
            shown = builtin.size();
        }
        ui.set("#RuleGridEmpty.Visible", shown == 0);
        ui.set("#RuleGridEmpty.Text", "plugin".equals(ruleModalTab) && q.isEmpty() ? "No plugin conditions are registered yet." : "No matching conditions.");

        renderRuleForm(ui, events);
    }

    private void renderRuleForm(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        boolean var = "variable".equals(ruleModalType);
        boolean item = "item".equals(ruleModalType);
        boolean perm = "permission".equals(ruleModalType);
        boolean chance = "chance".equals(ruleModalType);
        boolean plugin = !var && !item && !perm && !chance;
        ui.set("#RuleFormVar.Visible", var);
        ui.set("#RuleFormItem.Visible", item);
        ui.set("#RuleFormPerm.Visible", perm);
        ui.set("#RuleFormChance.Visible", chance);
        ui.set("#RuleFormPlugin.Visible", plugin);

        List<DropdownEntryInfo> scopes = new ArrayList<>();
        for (String[] s : FLAG_SCOPES) scopes.add(new DropdownEntryInfo(LocalizableString.fromString(s[1]), s[0]));
        ui.set("#RuleScope.Entries", scopes);
        ui.set("#RuleScope.Value", rmScope.isEmpty() ? "player" : rmScope);
        List<DropdownEntryInfo> ops = new ArrayList<>();
        for (String[] o : RULE_OPS) ops.add(new DropdownEntryInfo(LocalizableString.fromString(o[1]), o[0]));
        ui.set("#RuleOp.Entries", ops);
        ui.set("#RuleOp.Value", rmOp.isEmpty() ? "set" : rmOp);
        ui.set("#RuleName.Value", rmName);
        ui.set("#RuleCompare.Value", rmCompare);
        ui.set("#RuleItemId.Value", rmItem);
        ui.set("#RuleItemCount.Value", rmCount);
        ui.set("#RulePerm.Value", rmPerm);
        ui.set("#RuleChance.Value", rmChance);

        if (plugin) {
            ConditionModule c = ConditionRegistry.get(ruleModalType);
            ui.set("#RulePluginVal1Label.Text", c != null ? c.valueLabel() : "Value");
            ui.set("#RulePluginVal1.Value", rmVal1);
            boolean hasV2 = c != null && !c.value2Label().isBlank();
            ui.set("#RulePluginVal2Label.Visible", hasV2);
            ui.set("#RulePluginVal2.Visible", hasV2);
            if (hasV2) {
                ui.set("#RulePluginVal2Label.Text", c.value2Label());
                ui.set("#RulePluginVal2.Value", rmVal2);
            }
        }

        bind(events, CustomUIEventBindingType.Activating, "#RuleCommit",
            EventData.of(Data.KEY_ACTION, Data.ACTION_COMMIT_RULE)
                .append(Data.KEY_R_SCOPE, "#RuleScope.Value").append(Data.KEY_R_NAME, "#RuleName.Value")
                .append(Data.KEY_R_OP, "#RuleOp.Value").append(Data.KEY_R_COMPARE, "#RuleCompare.Value")
                .append(Data.KEY_R_ITEM, "#RuleItemId.Value").append(Data.KEY_R_COUNT, "#RuleItemCount.Value")
                .append(Data.KEY_R_PERM, "#RulePerm.Value").append(Data.KEY_R_CHANCE, "#RuleChance.Value")
                .append(Data.KEY_RULE_VAL1, "#RulePluginVal1.Value").append(Data.KEY_RULE_VAL2, "#RulePluginVal2.Value")
                .append(Data.KEY_TRIG_NAME, "#TrigName.Value")
                .append(Data.KEY_PROX_RANGE, "#TrigRange.Value").append(Data.KEY_PROX_COOLDOWN, "#TrigCooldown.Value")
                .append(Data.KEY_LOOP_INTERVAL, "#TrigInterval.Value"));
    }

    private void appendRuleGrid(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events, @Nonnull List<String> types) {
        int per = 3;
        for (int i = 0; i < types.size(); i += per) {
            int end = Math.min(i + per, types.size());
            StringBuilder row = new StringBuilder("Group { Anchor: (Height: 96, Bottom: 8); LayoutMode: Left; ");
            for (int j = i; j < end; j++) {
                String t = types.get(j);
                String[] m = ruleTileMeta(t);
                boolean sel = t.equals(ruleModalType);
                row.append("Group { FlexWeight: 1; Anchor: (Height: 96, Right: 8); Background: #1A2333; OutlineColor: ")
                   .append(sel ? "#FFFFFF" : m[2]).append("; OutlineSize: ").append(sel ? 4 : 2).append("; ")
                   .append("Group { Anchor: (Full: 0); LayoutMode: Top; Padding: (Top: 10, Horizontal: 4); ")
                   .append("Group { Anchor: (Height: 44, Bottom: 4); LayoutMode: CenterMiddle; ")
                   .append("ItemGrid #RRIcon").append(j).append(" { Anchor: (Width: 44, Height: 44); SlotsPerRow: 1; Style: ( SlotSize: 44, SlotIconSize: 40, SlotSpacing: 0 ); } } ")
                   .append("Label { Anchor: (Height: 16); Style: (FontSize: 12, RenderBold: true, TextColor: #FFFFFF, HorizontalAlignment: Center, VerticalAlignment: Center); Text: \"")
                   .append(esc(m[1])).append("\"; } } ")
                   .append("Button #RRType").append(j).append(" { Anchor: (Full: 0); Style: ( Default: (Background: #00000000), Hovered: (Background: #FFFFFF(0.08)), Pressed: (Background: #000000(0.12)) ); } } ");
            }
            for (int s = end - i; s < per; s++) row.append("Group { FlexWeight: 1; } ");
            row.append("}");
            ui.appendInline("#RuleGrid", row.toString());
            for (int j = i; j < end; j++) {
                ui.set("#RRIcon" + j + ".Slots", new ItemGridSlot[]{ new ItemGridSlot(new ItemStack(ruleTileMeta(types.get(j))[3], 1)) });
                bind(events, CustomUIEventBindingType.Activating, "#RRType" + j,
                    EventData.of(Data.KEY_ACTION, Data.ACTION_RULE_SELECT).append(Data.KEY_RA_TYPE, types.get(j)));
            }
        }
    }

    private void appendRuleRow(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events, int idx, @Nonnull String type) {
        boolean sel = type.equals(ruleModalType);
        String tag = isBuiltinRuleType(type) ? "built-in" : "plugin";
        ui.appendInline("#RuleGrid",
            "Group { Anchor: (Height: 34, Bottom: 6); LayoutMode: Left; Background: #1A2333(0.6); Padding: (Horizontal: 10, Vertical: 5); "
                + "Button #RRRow" + idx + " { FlexWeight: 1; Style: ( Default: (Background: " + (sel ? "#26334A" : "#00000000") + "), Hovered: (Background: #26334A), Pressed: (Background: #141C29) ); "
                + "Label { Anchor: (Full: 0); Padding: (Left: 4); Style: (FontSize: 13, TextColor: " + (sel ? "#FFFFFF" : "#C8D4E6") + ", VerticalAlignment: Center); Text: \"" + esc(ruleTypeLabel(type)) + "   (" + tag + ")\"; } } }");
        bind(events, CustomUIEventBindingType.Activating, "#RRRow" + idx,
            EventData.of(Data.KEY_ACTION, Data.ACTION_RULE_SELECT).append(Data.KEY_RA_TYPE, type));
    }

    private void refreshRuleAddModal() {
        UICommandBuilder ui = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        renderRuleAddDynamic(ui, events);
        sendUpdate(ui, events, false);
    }

    private static void setCatLabel(@Nonnull UICommandBuilder ui, @Nonnull String selector, @Nonnull String text, boolean active) {
        ui.set(selector + ".TextSpans", Message.raw(text).color(active ? new Color(0xD4AF37) : new Color(0x8898B5)));
    }

    @Nonnull
    private static String ruleSummary(@Nonnull RuleSpec r) {
        String v = r.value == null ? "" : r.value;
        String w = r.value2 == null ? "" : r.value2;
        return switch (r.condition) {
            case "var_set" -> v + " is set";
            case "var_unset" -> v + " is NOT set";
            case "var_eq" -> v + " == " + w;
            case "var_ne" -> v + " != " + w;
            case "var_gt" -> v + " > " + w;
            case "var_lt" -> v + " < " + w;
            case "var_gte" -> v + " >= " + w;
            case "var_lte" -> v + " <= " + w;
            case "flag" -> "flag '" + v + "' is set";
            case "not_flag" -> "flag '" + v + "' is NOT set";
            case "has_item" -> "has " + (w.isEmpty() ? "1" : w) + "x " + v;
            case "permission" -> "permission '" + v + "'";
            case "chance" -> v + "% chance";
            default -> {
                ConditionModule c = ConditionRegistry.get(r.condition);
                if (c == null) yield r.condition;
                String s = c.label();
                if (!v.isEmpty()) s += ": " + v;
                if (!w.isEmpty()) s += " / " + w;
                yield s;
            }
        };
    }

    private void resetRuleDraft() {
        rmScope = "player"; rmName = ""; rmOp = "set"; rmCompare = "";
        rmItem = ""; rmCount = ""; rmPerm = ""; rmChance = "";
        rmVal1 = ""; rmVal2 = "";
    }

    private void loadRuleIntoDraft(@Nonnull RuleSpec r) {
        resetRuleDraft();
        String c = r.condition;
        String v = r.value == null ? "" : r.value;
        String w = r.value2 == null ? "" : r.value2;
        if (ConditionRegistry.get(c) != null) {
            ruleModalTab = "plugin";
            ruleModalType = c; rmVal1 = v; rmVal2 = w;
            return;
        }
        ruleModalTab = "builtin";
        if (c.startsWith("var_")) {
            ruleModalType = "variable";
            rmOp = c.substring(4);
            int i = v.indexOf(':');
            if (i > 0 && (v.startsWith("player:") || v.startsWith("character:") || v.startsWith("global:"))) {
                rmScope = v.substring(0, i);
                rmName = v.substring(i + 1);
            } else {
                rmScope = "player";
                rmName = v;
            }
            rmCompare = w;
        } else if (c.equals("flag")) {
            ruleModalType = "variable"; rmOp = "set"; rmScope = "player"; rmName = v;
        } else if (c.equals("not_flag")) {
            ruleModalType = "variable"; rmOp = "unset"; rmScope = "player"; rmName = v;
        } else if (c.equals("has_item")) {
            ruleModalType = "item"; rmItem = v; rmCount = w;
        } else if (c.equals("permission")) {
            ruleModalType = "permission"; rmPerm = v;
        } else if (c.equals("chance")) {
            ruleModalType = "chance"; rmChance = v;
        } else {
            ruleModalType = "variable";
        }
    }

    @Nonnull
    private RuleSpec composeRule(@Nonnull Data d) {
        if (!isBuiltinRuleType(ruleModalType)) {
            ConditionModule c = ConditionRegistry.get(ruleModalType);
            String v2 = (c != null && !c.value2Label().isBlank()) ? trim(d.ruleVal2) : "";
            return new RuleSpec(ruleModalType, trim(d.ruleVal1), v2);
        }
        switch (ruleModalType) {
            case "item" -> {
                String count = trim(d.rCount).isEmpty() ? "1" : trim(d.rCount);
                return new RuleSpec("has_item", trim(d.rItem), count);
            }
            case "permission" -> { return new RuleSpec("permission", trim(d.rPerm), ""); }
            case "chance" -> { return new RuleSpec("chance", trim(d.rChance), ""); }
            default -> {
                String op = trim(d.rOp).isEmpty() ? "set" : trim(d.rOp);
                String scope = trim(d.rScope).isEmpty() ? "player" : trim(d.rScope);
                String ref = scope + ":" + trim(d.rName);
                boolean cmp = op.equals("eq") || op.equals("ne") || op.equals("gt") || op.equals("lt") || op.equals("gte") || op.equals("lte");
                return new RuleSpec("var_" + op, ref, cmp ? trim(d.rCompare) : "");
            }
        }
    }

    private void applyTriggerForm(@Nonnull List<TriggerDef> list, @Nonnull Data d) {
        for (TriggerDef t : list) {
            if (!t.id.equals(interactionView)) continue;
            String nm = trim(d.trigName);
            if (!nm.isEmpty()) t.name = nm;
            if (t.isProximity()) {
                t.range = Math.max(0f, Math.min(64f, parseFloatOr(d.proxRange, t.range)));
                t.cooldown = Math.max(0f, parseFloatOr(d.proxCooldown, t.cooldown));
            } else if (t.isLoop()) {
                t.interval = Math.max(0.2f, Math.min(3600f, parseFloatOr(d.loopInterval, t.interval)));
            }
            break;
        }
    }

    private void commitRule(@Nonnull Data d) {
        if ("variable".equals(ruleModalType) && trim(d.rName).isEmpty()) {
            note(playerRef, Message.raw("Enter a variable name for this rule."), NotificationStyle.Warning);
            return;
        }
        RuleSpec rule = composeRule(d);
        List<TriggerDef> list = manifestTriggers();
        applyTriggerForm(list, d);
        for (TriggerDef t : list) {
            if (!t.id.equals(interactionView)) continue;
            if (ruleEditIndex >= 0 && ruleEditIndex < t.rules.size()) t.rules.set(ruleEditIndex, rule);
            else t.rules.add(rule);
            break;
        }
        saveManifest(list);
        modal = "none";
        ruleEditIndex = -1;
    }

    private void deleteRule(@Nonnull Data d) {
        int idx = parseIntOr(d.ruleIdx, -1);
        List<TriggerDef> list = manifestTriggers();
        applyTriggerForm(list, d);
        for (TriggerDef t : list) {
            if (!t.id.equals(interactionView)) continue;
            if (idx >= 0 && idx < t.rules.size()) t.rules.remove(idx);
            break;
        }
        saveManifest(list);
    }


    @Nullable
    private static String[] builtinTile(@Nonnull String type) {
        for (String[] r : NODE_TILES) if (r[0].equals(type)) return r;
        return null;
    }

    @Nullable
    private static String[] tileMeta(@Nonnull String type) {
        String[] b = builtinTile(type);
        if (b != null) return b;
        NodeModule m = ModuleRegistry.get(type);
        if (m != null) return new String[]{ m.type(), m.label(), m.color(), m.icon(), m.description() };
        return null;
    }

    @Nonnull
    private static List<String> pluginNodeTypes() {
        List<String> out = new ArrayList<>();
        for (NodeModule m : ModuleRegistry.all()) {
            if (builtinTile(m.type()) == null) out.add(m.type());
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    @Nonnull
    private static String typeLabel(@Nonnull String type) {
        String[] m = tileMeta(type);
        return m != null ? m[1] : cap(type);
    }

    @Nonnull
    private static String typeDescription(@Nonnull String type) {
        String[] m = tileMeta(type);
        return m != null ? m[4] : "Custom node added by a plugin.";
    }

    @Nonnull
    private static List<String> wrapText(@Nonnull String text, int maxChars) {
        List<String> lines = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String w : text.split(" ")) {
            if (cur.length() > 0 && cur.length() + 1 + w.length() > maxChars) {
                lines.add(cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) cur.append(' ');
            cur.append(w);
        }
        if (cur.length() > 0) lines.add(cur.toString());
        return lines;
    }

    private void buildNodeAddModal(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        ui.set("#NodeAddSearch.Value", nodeModalSearch);
        bind(events, CustomUIEventBindingType.ValueChanged, "#NodeAddSearch",
            EventData.of(Data.KEY_ACTION, Data.ACTION_NODE_ADD_SEARCH).append(Data.KEY_NA_SEARCH, "#NodeAddSearch.Value"));
        ui.set("#NodeAddName.Value", nodeModalName);
        bind(events, CustomUIEventBindingType.Activating, "#NodeAddBackdrop", EventData.of(Data.KEY_ACTION, Data.ACTION_CLOSE_MODAL));
        bind(events, CustomUIEventBindingType.Activating, "#NodeTabBuiltin", EventData.of(Data.KEY_ACTION, Data.ACTION_NODE_ADD_TAB).append(Data.KEY_NA_TAB, "builtin"));
        bind(events, CustomUIEventBindingType.Activating, "#NodeTabPlugin", EventData.of(Data.KEY_ACTION, Data.ACTION_NODE_ADD_TAB).append(Data.KEY_NA_TAB, "plugin"));
        bind(events, CustomUIEventBindingType.Activating, "#NodeAddBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_NODE_ADD_CREATE).append(Data.KEY_NA_NAME, "#NodeAddName.Value"));
        renderNodeAddDynamic(ui, events);
    }

    private void renderNodeAddDynamic(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        setCatLabel(ui, "#NodeTabBuiltinLabel", "Built-in", "builtin".equals(nodeModalTab));
        setCatLabel(ui, "#NodeTabPluginLabel", "Plugins", "plugin".equals(nodeModalTab));

        ui.set("#NodeDetailTitle.Text", nodeModalType.isEmpty() ? "-" : typeLabel(nodeModalType));
        ui.clear("#NodeDetailDesc");
        for (String line : wrapText(typeDescription(nodeModalType), 44)) {
            ui.appendInline("#NodeDetailDesc",
                "Label { Anchor: (Height: 17, Bottom: 2); Style: (FontSize: 12, TextColor: #96A9BE); Text: \"" + esc(line) + "\"; }");
        }
        String[] dm = tileMeta(nodeModalType);
        ui.set("#NodeDetailIcon.Slots", dm != null
            ? new ItemGridSlot[]{ new ItemGridSlot(new ItemStack(dm[3], 1)) }
            : new ItemGridSlot[]{ new ItemGridSlot() });

        ui.clear("#NodeAddGrid");
        boolean proximity = "proximity".equals(currentTriggerType());
        String q = nodeModalSearch.trim().toLowerCase();
        List<String> builtin = new ArrayList<>();
        for (String[] r : NODE_TILES) {
            if (proximity && "dialogue".equals(r[0])) continue;
            builtin.add(r[0]);
        }
        List<String> plugin = pluginNodeTypes();

        int shown;
        if (!q.isEmpty()) {
            List<String> all = new ArrayList<>();
            for (String t : builtin) if (matchType(t, q)) all.add(t);
            for (String t : plugin) if (matchType(t, q)) all.add(t);
            for (int i = 0; i < all.size(); i++) appendNodeAddRow(ui, events, i, all.get(i));
            shown = all.size();
        } else if ("plugin".equals(nodeModalTab)) {
            for (int i = 0; i < plugin.size(); i++) appendNodeAddRow(ui, events, i, plugin.get(i));
            shown = plugin.size();
        } else {
            appendBuiltinGrid(ui, events, builtin);
            shown = builtin.size();
        }
        ui.set("#NodeAddEmpty.Visible", shown == 0);
    }

    private static boolean matchType(@Nonnull String type, @Nonnull String q) {
        return type.toLowerCase().contains(q) || typeLabel(type).toLowerCase().contains(q);
    }

    private void appendBuiltinGrid(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events, @Nonnull List<String> types) {
        int per = 3;
        for (int i = 0; i < types.size(); i += per) {
            int end = Math.min(i + per, types.size());
            StringBuilder row = new StringBuilder("Group { Anchor: (Height: 96, Bottom: 8); LayoutMode: Left; ");
            for (int j = i; j < end; j++) {
                String t = types.get(j);
                String[] m = tileMeta(t);
                boolean sel = t.equals(nodeModalType);
                row.append("Group { FlexWeight: 1; Anchor: (Height: 96, Right: 8); Background: #1A2333; OutlineColor: ")
                   .append(sel ? "#FFFFFF" : m[2]).append("; OutlineSize: ").append(sel ? 4 : 2).append("; ")
                   .append("Group { Anchor: (Full: 0); LayoutMode: Top; Padding: (Top: 10, Horizontal: 4); ")
                   .append("Group { Anchor: (Height: 44, Bottom: 4); LayoutMode: CenterMiddle; ")
                   .append("ItemGrid #NAIcon").append(j).append(" { Anchor: (Width: 44, Height: 44); SlotsPerRow: 1; Style: ( SlotSize: 44, SlotIconSize: 40, SlotSpacing: 0 ); } } ")
                   .append("Label { Anchor: (Height: 16); Style: (FontSize: 12, RenderBold: true, TextColor: #FFFFFF, HorizontalAlignment: Center, VerticalAlignment: Center); Text: \"")
                   .append(esc(m[1])).append("\"; } } ")
                   .append("Button #NAType").append(j).append(" { Anchor: (Full: 0); Style: ( Default: (Background: #00000000), Hovered: (Background: #FFFFFF(0.08)), Pressed: (Background: #000000(0.12)) ); } } ");
            }
            for (int s = end - i; s < per; s++) row.append("Group { FlexWeight: 1; } ");
            row.append("}");
            ui.appendInline("#NodeAddGrid", row.toString());
            for (int j = i; j < end; j++) {
                ui.set("#NAIcon" + j + ".Slots", new ItemGridSlot[]{ new ItemGridSlot(new ItemStack(tileMeta(types.get(j))[3], 1)) });
                bind(events, CustomUIEventBindingType.Activating, "#NAType" + j,
                    EventData.of(Data.KEY_ACTION, Data.ACTION_NODE_ADD_SELECT).append(Data.KEY_NA_TYPE, types.get(j)));
            }
        }
    }

    private void appendNodeAddRow(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events, int idx, @Nonnull String type) {
        boolean sel = type.equals(nodeModalType);
        String tag = (builtinTile(type) != null) ? "built-in" : "plugin";
        ui.appendInline("#NodeAddGrid",
            "Group { Anchor: (Height: 34, Bottom: 6); LayoutMode: Left; Background: #1A2333(0.6); Padding: (Horizontal: 10, Vertical: 5); "
                + "Button #NARow" + idx + " { FlexWeight: 1; Style: ( Default: (Background: " + (sel ? "#26334A" : "#00000000") + "), Hovered: (Background: #26334A), Pressed: (Background: #141C29) ); "
                + "Label { Anchor: (Full: 0); Padding: (Left: 4); Style: (FontSize: 13, TextColor: " + (sel ? "#FFFFFF" : "#C8D4E6") + ", VerticalAlignment: Center); Text: \"" + esc(typeLabel(type)) + "   (" + tag + ")\"; } } }");
        bind(events, CustomUIEventBindingType.Activating, "#NARow" + idx,
            EventData.of(Data.KEY_ACTION, Data.ACTION_NODE_ADD_SELECT).append(Data.KEY_NA_TYPE, type));
    }

    private void refreshNodeAddModal() {
        UICommandBuilder ui = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        renderNodeAddDynamic(ui, events);
        sendUpdate(ui, events, false);
    }


    private void buildTriggerAddModal(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        ui.set("#TrigAddSearch.Value", trigModalSearch);
        bind(events, CustomUIEventBindingType.ValueChanged, "#TrigAddSearch",
            EventData.of(Data.KEY_ACTION, Data.ACTION_TRIG_ADD_SEARCH).append(Data.KEY_TA_SEARCH, "#TrigAddSearch.Value"));
        ui.set("#TrigAddName.Value", trigModalName);
        bind(events, CustomUIEventBindingType.Activating, "#TrigAddBackdrop", EventData.of(Data.KEY_ACTION, Data.ACTION_CLOSE_MODAL));
        bind(events, CustomUIEventBindingType.Activating, "#TrigTabBuiltin", EventData.of(Data.KEY_ACTION, Data.ACTION_TRIG_ADD_TAB).append(Data.KEY_TA_TAB, "builtin"));
        bind(events, CustomUIEventBindingType.Activating, "#TrigTabPlugin", EventData.of(Data.KEY_ACTION, Data.ACTION_TRIG_ADD_TAB).append(Data.KEY_TA_TAB, "plugin"));
        bind(events, CustomUIEventBindingType.Activating, "#TrigAddBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_TRIG_ADD_CREATE).append(Data.KEY_TA_NAME, "#TrigAddName.Value"));
        renderTriggerAddDynamic(ui, events);
    }

    private void renderTriggerAddDynamic(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        setCatLabel(ui, "#TrigTabBuiltinLabel", "Built-in", "builtin".equals(trigModalTab));
        setCatLabel(ui, "#TrigTabPluginLabel", "Plugins", "plugin".equals(trigModalTab));

        ui.set("#TrigDetailTitle.Text", trigModalType.isEmpty() ? "-" : trigTypeLabel(trigModalType));
        ui.clear("#TrigDetailDesc");
        for (String line : wrapText(trigTypeDescription(trigModalType), 44)) {
            ui.appendInline("#TrigDetailDesc",
                "Label { Anchor: (Height: 17, Bottom: 2); Style: (FontSize: 12, TextColor: #96A9BE); Text: \"" + esc(line) + "\"; }");
        }
        String[] dm = trigTileMeta(trigModalType);
        ui.set("#TrigDetailIcon.Slots", dm != null
            ? new ItemGridSlot[]{ new ItemGridSlot(new ItemStack(dm[3], 1)) }
            : new ItemGridSlot[]{ new ItemGridSlot() });

        ui.clear("#TrigAddGrid");
        String q = trigModalSearch.trim().toLowerCase();
        List<String> builtin = new ArrayList<>();
        for (String[] r : TRIGGER_TILES) builtin.add(r[0]);
        List<String> plugin = trigPluginTypes();

        int shown;
        if (!q.isEmpty()) {
            List<String> all = new ArrayList<>();
            for (String t : builtin) if (matchTrig(t, q)) all.add(t);
            for (String t : plugin) if (matchTrig(t, q)) all.add(t);
            for (int i = 0; i < all.size(); i++) appendTrigRow(ui, events, i, all.get(i));
            shown = all.size();
        } else if ("plugin".equals(trigModalTab)) {
            for (int i = 0; i < plugin.size(); i++) appendTrigRow(ui, events, i, plugin.get(i));
            shown = plugin.size();
        } else {
            appendTrigGrid(ui, events, builtin);
            shown = builtin.size();
        }
        ui.set("#TrigAddEmpty.Visible", shown == 0);
    }

    private static boolean matchTrig(@Nonnull String type, @Nonnull String q) {
        return type.toLowerCase().contains(q) || trigTypeLabel(type).toLowerCase().contains(q);
    }

    private void appendTrigGrid(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events, @Nonnull List<String> types) {
        int per = 3;
        for (int i = 0; i < types.size(); i += per) {
            int end = Math.min(i + per, types.size());
            StringBuilder row = new StringBuilder("Group { Anchor: (Height: 96, Bottom: 8); LayoutMode: Left; ");
            for (int j = i; j < end; j++) {
                String t = types.get(j);
                String[] m = trigTileMeta(t);
                boolean sel = t.equals(trigModalType);
                row.append("Group { FlexWeight: 1; Anchor: (Height: 96, Right: 8); Background: #1A2333; OutlineColor: ")
                   .append(sel ? "#FFFFFF" : m[2]).append("; OutlineSize: ").append(sel ? 4 : 2).append("; ")
                   .append("Group { Anchor: (Full: 0); LayoutMode: Top; Padding: (Top: 10, Horizontal: 4); ")
                   .append("Group { Anchor: (Height: 44, Bottom: 4); LayoutMode: CenterMiddle; ")
                   .append("ItemGrid #TAIcon").append(j).append(" { Anchor: (Width: 44, Height: 44); SlotsPerRow: 1; Style: ( SlotSize: 44, SlotIconSize: 40, SlotSpacing: 0 ); } } ")
                   .append("Label { Anchor: (Height: 16); Style: (FontSize: 12, RenderBold: true, TextColor: #FFFFFF, HorizontalAlignment: Center, VerticalAlignment: Center); Text: \"")
                   .append(esc(m[1])).append("\"; } } ")
                   .append("Button #TAType").append(j).append(" { Anchor: (Full: 0); Style: ( Default: (Background: #00000000), Hovered: (Background: #FFFFFF(0.08)), Pressed: (Background: #000000(0.12)) ); } } ");
            }
            for (int s = end - i; s < per; s++) row.append("Group { FlexWeight: 1; } ");
            row.append("}");
            ui.appendInline("#TrigAddGrid", row.toString());
            for (int j = i; j < end; j++) {
                ui.set("#TAIcon" + j + ".Slots", new ItemGridSlot[]{ new ItemGridSlot(new ItemStack(trigTileMeta(types.get(j))[3], 1)) });
                bind(events, CustomUIEventBindingType.Activating, "#TAType" + j,
                    EventData.of(Data.KEY_ACTION, Data.ACTION_TRIG_ADD_SELECT).append(Data.KEY_TA_TYPE, types.get(j)));
            }
        }
    }

    private void appendTrigRow(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events, int idx, @Nonnull String type) {
        boolean sel = type.equals(trigModalType);
        String tag = TriggerRegistry.has(type) ? "plugin" : "built-in";
        ui.appendInline("#TrigAddGrid",
            "Group { Anchor: (Height: 34, Bottom: 6); LayoutMode: Left; Background: #1A2333(0.6); Padding: (Horizontal: 10, Vertical: 5); "
                + "Button #TARow" + idx + " { FlexWeight: 1; Style: ( Default: (Background: " + (sel ? "#26334A" : "#00000000") + "), Hovered: (Background: #26334A), Pressed: (Background: #141C29) ); "
                + "Label { Anchor: (Full: 0); Padding: (Left: 4); Style: (FontSize: 13, TextColor: " + (sel ? "#FFFFFF" : "#C8D4E6") + ", VerticalAlignment: Center); Text: \"" + esc(trigTypeLabel(type)) + "   (" + tag + ")\"; } } }");
        bind(events, CustomUIEventBindingType.Activating, "#TARow" + idx,
            EventData.of(Data.KEY_ACTION, Data.ACTION_TRIG_ADD_SELECT).append(Data.KEY_TA_TYPE, type));
    }

    private void refreshTriggerAddModal() {
        UICommandBuilder ui = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        renderTriggerAddDynamic(ui, events);
        sendUpdate(ui, events, false);
    }

    @Nullable
    private static String[] trigTileMeta(@Nonnull String type) {
        for (String[] r : TRIGGER_TILES) if (r[0].equals(type)) return r;
        TriggerModule t = TriggerRegistry.get(type);
        if (t != null) return new String[]{ t.type(), t.label(), t.color(), t.icon(), t.description() };
        return null;
    }

    @Nonnull
    private static String trigTypeLabel(@Nonnull String type) {
        String[] m = trigTileMeta(type);
        return m != null ? m[1] : cap(type);
    }

    @Nonnull
    private static String trigTypeDescription(@Nonnull String type) {
        String[] m = trigTileMeta(type);
        return m != null ? m[4] : "Custom trigger type added by a plugin.";
    }

    @Nonnull
    private static List<String> trigPluginTypes() {
        List<String> out = new ArrayList<>();
        for (TriggerModule t : TriggerRegistry.all()) out.add(t.type());
        return out;
    }

    private void saveManifest(@Nonnull List<TriggerDef> list) {
        try {
            InteractiveCharactersPlugin.getInstance().data().saveTriggers(inspection.entityId, list);
        } catch (java.io.IOException e) {
            note(playerRef, Message.raw("Could not save triggers: " + e.getMessage()), NotificationStyle.Danger);
        }
    }

    private void addTrigger(@Nonnull Store<EntityStore> store, @Nullable String name, @Nullable String type) {
        ensureManifest(store);
        List<TriggerDef> list = manifestTriggers();
        String id = freshTriggerId(list);
        String ty = (type == null || type.isBlank()) ? "use" : type.trim();
        String nm = (name == null || name.isBlank()) ? trigTypeLabel(ty) : name.trim();
        TriggerDef t = new TriggerDef(id, nm, ty);
        if ("proximity".equals(ty)) t.range = 5f;
        list.add(t);
        saveManifest(list);
        ensureManaged(store);
        interactionView = id;
        selectedNodeId = null;
        nodeFilter = "";
        modal = "none";
    }

    private void deleteTrigger(@Nonnull Store<EntityStore> store, @Nullable String id) {
        if (id == null) return;
        List<TriggerDef> list = manifestTriggers();
        list.removeIf(t -> t.id.equals(id));
        saveManifest(list);
        InteractiveCharactersPlugin.getInstance().data().deleteNodes(inspection.entityId, id);
        if (id.equals(interactionView)) interactionView = "home";
    }

    private void saveTriggerSettings(@Nonnull Data d) {
        List<TriggerDef> list = manifestTriggers();
        applyTriggerForm(list, d);
        saveManifest(list);
        note(playerRef, Message.raw("Trigger saved."), NotificationStyle.Success);
    }

    private void buildInteractions(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events, @Nonnull Store<EntityStore> store) {
        ensureManifest(store);
        boolean home = "home".equals(interactionView);
        ui.set("#IntHome.Visible", home);
        ui.set("#IntEditor.Visible", !home);
        if (home) {
            buildInteractionHome(ui, events, store);
            return;
        }
        TriggerDef trigger = currentTrigger();
        if (trigger == null) {
            interactionView = "home";
            ui.set("#IntHome.Visible", true);
            ui.set("#IntEditor.Visible", false);
            buildInteractionHome(ui, events, store);
            return;
        }
        ui.set("#IntEditorTitle.Text", trigger.name + "   (" + (trigger.isProximity() ? "Proximity" : "Use F") + ")");
        bind(events, CustomUIEventBindingType.Activating, "#IntBackBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_INT_HOME));
        bind(events, CustomUIEventBindingType.Activating, "#IntSettingsBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_TRIG_SETTINGS));

        List<Node> nodes = loadNodes();

        java.util.Set<String> ids = new java.util.HashSet<>();
        for (Node n : nodes) ids.add(n.id);
        Node selected = null;
        for (Node n : nodes) if (n.id.equals(selectedNodeId)) { selected = n; break; }

        ui.set("#NodeSearch.Value", nodeFilter);
        bind(events, CustomUIEventBindingType.ValueChanged, "#NodeSearch",
            EventData.of(Data.KEY_ACTION, Data.ACTION_NODE_SEARCH).append(Data.KEY_NODE_SEARCH, "#NodeSearch.Value"));
        renderNodeList(ui, events, nodes, ids);

        bind(events, CustomUIEventBindingType.Activating, "#OpenNodeAddBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_NODE_ADD_OPEN));
        ui.set("#NewGroupField.Value", "");
        bind(events, CustomUIEventBindingType.Activating, "#AddGroupBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_ADD_GROUP).append(Data.KEY_NEW_GROUP, "#NewGroupField.Value"));

        bind(events, CustomUIEventBindingType.Activating, "#ExportBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_OPEN_EXPORT));
        bind(events, CustomUIEventBindingType.Activating, "#ImportBtn",
            EventData.of(Data.KEY_ACTION, Data.ACTION_OPEN_IMPORT));

        boolean has = selected != null;
        ui.set("#NodeHeading.Text", has ? (selected.id + "   ·   " + typeLabel(selected.type)) : "Trigger settings");
        ui.set("#NodeHint.Visible", false);
        ui.set("#TriggerSettings.Visible", !has);
        ui.set("#TriggerActions.Visible", !has);
        ui.set("#NodeBody.Visible", has);
        ui.set("#NodeActions.Visible", has);
        ui.set("#MNextBox.Visible", false);
        ui.set("#MBranchBox.Visible", false);
        if (!has) {
            buildTriggerSettings(ui, events, trigger);
            return;
        }

        List<DropdownEntryInfo> targets = nodeTargets(nodes);

        NodeModule mod = ModuleRegistry.get(selected.type);
        boolean useModule = mod != null;
        boolean dlg = "dialogue".equals(selected.type);
        boolean unknown = !useModule && !dlg;
        ui.set("#NodeModuleRow.Visible", useModule);
        ui.set("#NodeDlgRow.Visible", dlg);
        ui.set("#NodeCustomRow.Visible", unknown);
        if (useModule) {
            renderModuleNode(ui, events, mod, selected, nodes, targets, store);
            return;
        }

        if (dlg) {
            ui.set("#NodeSpeaker.Value", selected.str("speaker"));
            ui.set("#NodeText.Value", selected.str("text"));
            List<Map<String, Object>> choices = selected.rows("choices");
            for (int c = 0; c < MAX_CHOICES; c++) {
                Map<String, Object> ch = c < choices.size() ? choices.get(c) : null;
                ui.set("#ChoiceLabel" + c + ".Value", ch == null ? "" : String.valueOf(ch.getOrDefault("label", "")));
                setDropdown(ui, "#ChoiceNext" + c, targets, ch == null ? "" : String.valueOf(ch.getOrDefault("next", "")));
            }
            ui.set("#MNextBox.Visible", true);
            searchableTarget(ui, events, "mnext", "#MNext", nodes, selected.str("next"));
        } else {
            ui.set("#CustNote.Visible", true);
            ui.set("#CustNote.Text", "Unknown node type '" + selected.type + "' - no module is registered for it.");
            setDropdown(ui, "#CustNext", targets, selected.str("next"));
        }

        EventData save = EventData.of(Data.KEY_ACTION, Data.ACTION_SAVE_NODE)
            .append(Data.KEY_NODE_SPEAKER, "#NodeSpeaker.Value")
            .append(Data.KEY_NODE_TEXT, "#NodeText.Value")
            .append(Data.KEY_DLG_NEXT, "#MNext.Value")
            .append(Data.KEY_CUST_NEXT, "#CustNext.Value");
        for (int c = 0; c < MAX_CHOICES; c++) {
            save = save.append(Data.KEY_CHOICE_LABEL + c, "#ChoiceLabel" + c + ".Value")
                       .append(Data.KEY_CHOICE_NEXT + c, "#ChoiceNext" + c + ".Value");
        }
        bind(events, CustomUIEventBindingType.Activating, "#SaveNodeBtn", save);
    }

    @Nonnull
    private List<String[]> dynamicOptions(@Nullable String providerId, @Nonnull Store<EntityStore> store) {
        List<String[]> out = new ArrayList<>();
        if (providerId == null) return out;
        switch (providerId) {
            case "hotbar" -> {
                ItemContainer hot = sectionContainer(store, InventoryComponent.HOTBAR_SECTION_ID);
                if (hot != null) {
                    short cap = hot.getCapacity();
                    for (short s = 0; s < cap; s++) {
                        ItemStack st = hot.getItemStack(s);
                        String name = (st != null && !st.isEmpty()) ? st.getItemId() : "(empty)";
                        out.add(new String[]{String.valueOf(s), s + ":  " + name});
                    }
                }
            }
            case "components" -> {
                for (String[] ct : ComponentFields.allTypes()) out.add(new String[]{ct[0], ct[1]});
            }
            case "animations" -> {
                for (String a : animationsFor(inspection.modelId)) out.add(new String[]{a, a});
            }
            case "sounds" -> {
                for (String s : allSounds()) out.add(new String[]{s, s});
            }
            case "templates" -> {
                for (String t : InteractiveCharactersPlugin.getInstance().data().templateModels()) out.add(new String[]{t, t});
            }
            default -> { }
        }
        return out;
    }

    private void renderModuleNode(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events,
                                  @Nonnull NodeModule mod, @Nonnull Node selected,
                                  @Nonnull List<Node> nodes, @Nonnull List<DropdownEntryInfo> targets,
                                  @Nonnull Store<EntityStore> store) {
        EventData save = EventData.of(Data.KEY_ACTION, Data.ACTION_SAVE_NODE);

        int slot = 0;
        ModuleField rowsField = null;
        ModuleField pickerField = null;
        for (ModuleField f : mod.fields()) {
            if (f.type == ModuleField.Type.ROWS) { rowsField = f; continue; }
            if (f.type == ModuleField.Type.PICKER) { pickerField = f; continue; }
            if (slot >= 8) break;
            ui.set("#MFldRow" + slot + ".Visible", true);
            ui.set("#MFldLabel" + slot + ".Text", f.label);
            String wireKey = Data.modWireKey(mod.type(), f.key);
            String cur = selected.str(f.key);
            if (f.type == ModuleField.Type.DROPDOWN || f.type == ModuleField.Type.DYNAMIC) {
                ui.set("#MFldText" + slot + ".Visible", false);
                ui.set("#MFldDrop" + slot + ".Visible", true);
                List<String[]> opts = f.type == ModuleField.Type.DYNAMIC
                    ? dynamicOptions(f.providerId, store) : f.options;
                List<DropdownEntryInfo> entries = new ArrayList<>();
                String first = "";
                boolean hasCur = false;
                if (opts != null) {
                    for (String[] o : opts) {
                        if (first.isEmpty()) first = o[0];
                        if (o[0].equals(cur)) hasCur = true;
                        entries.add(new DropdownEntryInfo(LocalizableString.fromString(o[1]), o[0]));
                    }
                }
                if (!cur.isEmpty() && !hasCur) {
                    entries.add(new DropdownEntryInfo(LocalizableString.fromString(cur), cur));
                }
                ui.set("#MFldDrop" + slot + ".Entries", entries);
                ui.set("#MFldDrop" + slot + ".Value", cur.isEmpty() ? first : cur);
                save = save.append(wireKey, "#MFldDrop" + slot + ".Value");
            } else {
                ui.set("#MFldDrop" + slot + ".Visible", false);
                ui.set("#MFldText" + slot + ".Visible", true);
                ui.set("#MFldText" + slot + ".Value", cur);
                save = save.append(wireKey, "#MFldText" + slot + ".Value");
            }
            slot++;
        }
        for (int i = slot; i < 8; i++) ui.set("#MFldRow" + i + ".Visible", false);

        ui.set("#MRowsBox.Visible", rowsField != null);
        if (rowsField != null) {
            ui.set("#MRowsLabel.Text", rowsField.label.toUpperCase());
            List<Map<String, Object>> rows = selected.rows(rowsField.key);
            List<ModuleField> cols = rowsField.subFields;
            for (int i = 0; i < MAX_ITEMS; i++) {
                Map<String, Object> row = i < rows.size() ? rows.get(i) : null;
                String item = (row == null || cols == null || cols.isEmpty()) ? "" : String.valueOf(row.getOrDefault(cols.get(0).key, ""));
                String count = (row == null || cols == null || cols.size() < 2) ? "" : String.valueOf(row.getOrDefault(cols.get(1).key, ""));
                ui.set("#MRItem" + i + ".Value", item);
                ui.set("#MRCount" + i + ".Value", count);
                save = save.append("@MRItem" + i, "#MRItem" + i + ".Value")
                           .append("@MRCount" + i, "#MRCount" + i + ".Value");
            }
        }

        modPickerProvider = null;
        ui.set("#MPickBox.Visible", pickerField != null);
        if (pickerField != null) {
            ModuleField pf = pickerField;
            String cur = selected.str(pf.key);
            List<String[]> opts = (pf.providerId != null) ? dynamicOptions(pf.providerId, store)
                : (pf.options != null ? pf.options : new ArrayList<>());
            String filter = pf.searchable ? ddSearch.getOrDefault("modpick", "").trim().toLowerCase() : "";
            String first = "";
            boolean known = false;
            List<DropdownEntryInfo> entries = new ArrayList<>();
            for (String[] o : opts) {
                boolean isCur = o[0].equals(cur);
                if (isCur) known = true;
                if (!filter.isEmpty() && !isCur
                        && !o[1].toLowerCase().contains(filter) && !o[0].toLowerCase().contains(filter)) continue;
                if (first.isEmpty()) first = o[0];
                entries.add(new DropdownEntryInfo(LocalizableString.fromString(o[1]), o[0]));
            }
            entries.add(new DropdownEntryInfo(LocalizableString.fromString(OTHER_LABEL), OTHER_VALUE));
            boolean isCustom = !cur.isEmpty() && !known;
            String pickValue = isCustom ? OTHER_VALUE : (cur.isEmpty() ? (first.isEmpty() ? OTHER_VALUE : first) : cur);
            ui.set("#MPickLabel.Text", pf.label);
            ui.set("#MPickDrop.Entries", entries);
            ui.set("#MPickDrop.Value", pickValue);
            ui.set("#MPickCustom.Visible", OTHER_VALUE.equals(pickValue));
            ui.set("#MPickCustom.Value", isCustom ? cur : "");
            ui.set("#MPickSearch.Visible", pf.searchable);
            bind(events, CustomUIEventBindingType.ValueChanged, "#MPickDrop",
                EventData.of(Data.KEY_ACTION, Data.ACTION_MOD_PICK).append(Data.KEY_MOD_PICK, "#MPickDrop.Value"));
            if (pf.searchable) {
                modPickerProvider = pf.providerId;
                ui.set("#MPickSearch.Value", ddSearch.getOrDefault("modpick", ""));
                bind(events, CustomUIEventBindingType.ValueChanged, "#MPickSearch",
                    EventData.of(Data.KEY_ACTION, Data.ACTION_MOD_SEARCH).append(Data.KEY_DD_SEARCH, "#MPickSearch.Value"));
            }
            save = save.append(Data.modWireKey(mod.type(), pf.key), "#MPickDrop.Value")
                       .append(Data.modWireKey(mod.type(), pf.key) + "C", "#MPickCustom.Value");
        }

        NodeModule.PointerKind pk = mod.pointers();
        boolean branch = pk == NodeModule.PointerKind.BRANCH;
        boolean combo = pk == NodeModule.PointerKind.COMBO;
        boolean linear = pk == NodeModule.PointerKind.LINEAR || combo;
        ui.set("#MBranchBox.Visible", branch);
        ui.set("#MComboBox.Visible", combo);
        ui.set("#MNextBox.Visible", linear);
        if (branch) {
            searchableTarget(ui, events, "mift", "#MIfTrue", nodes, selected.str("ifTrue"));
            searchableTarget(ui, events, "miff", "#MIfFalse", nodes, selected.str("ifFalse"));
            save = save.append("@MIfT", "#MIfTrue.Value").append("@MIfF", "#MIfFalse.Value");
        }
        if (combo) {
            List<DropdownEntryInfo> memberOpts = comboMemberOptions(nodes, selected.id);
            List<String> members = new ArrayList<>();
            if (selected.data.get("members") instanceof List<?> list) {
                for (Object o : list) members.add(String.valueOf(o));
            }
            for (int i = 0; i < MAX_COMBO; i++) {
                setDropdown(ui, "#MMember" + i, memberOpts, i < members.size() ? members.get(i) : "");
                save = save.append("@MMem" + i, "#MMember" + i + ".Value");
            }
        }
        if (linear) {
            searchableTarget(ui, events, "mnext", "#MNext", nodes, selected.str("next"));
            save = save.append("@MNxt", "#MNext.Value");
        }

        bind(events, CustomUIEventBindingType.Activating, "#SaveNodeBtn", save);
    }

    private static boolean hasDangling(@Nonnull Node n, @Nonnull java.util.Set<String> ids) {
        for (String t : targetsOf(n)) {
            if (!t.isEmpty() && !ids.contains(t)) return true;
        }
        return false;
    }

    @Nonnull
    private static String edgeLabel(@Nonnull Node n, @Nonnull List<Node> nodes) {
        switch (n.type) {
            case "conditional":
                return "T:" + tgtOrEnd(n.str("ifTrue")) + "  F:" + tgtOrEnd(n.str("ifFalse"));
            case "dialogue": {
                int nc = n.rows("choices").size();
                if (nc > 0) return "-> " + nc + (nc == 1 ? " choice" : " choices");
                return nextOrCombo(n, nodes);
            }
            case "combo": {
                int m = 0;
                if (n.data.get("members") instanceof List<?> list)
                    for (Object o : list) if (!String.valueOf(o).isEmpty()) m++;
                return "-> " + tgtOrEnd(n.str("next")) + (m > 0 ? "  (+" + m + ")" : "");
            }
            case "stop":
                return "(stops)";
            default:
                return nextOrCombo(n, nodes);
        }
    }

    @Nonnull
    private static String nextOrCombo(@Nonnull Node n, @Nonnull List<Node> nodes) {
        String next = n.str("next");
        if (next.isEmpty()) {
            String combo = comboUsing(nodes, n.id);
            if (combo != null) return "used in " + combo;
        }
        return "-> " + tgtOrEnd(next);
    }

    @Nullable
    private static String comboUsing(@Nonnull List<Node> nodes, @Nonnull String nodeId) {
        for (Node c : nodes) {
            if (!"combo".equals(c.type)) continue;
            if (c.data.get("members") instanceof List<?> list)
                for (Object o : list) if (nodeId.equals(String.valueOf(o))) return c.id;
        }
        return null;
    }

    @Nonnull
    private static String tgtOrEnd(@Nullable String s) {
        return (s == null || s.isEmpty()) ? "end" : s;
    }

    @Nonnull
    private static String typeIcon(@Nonnull String type) {
        String[] m = tileMeta(type);
        return m != null ? m[3] : "Cloth_Block_Wool_Gray";
    }

    @Nonnull
    private static List<String> targetsOf(@Nonnull Node n) {
        List<String> out = new ArrayList<>();
        switch (n.type) {
            case "conditional" -> {
                out.add(n.str("ifTrue"));
                out.add(n.str("ifFalse"));
            }
            case "dialogue" -> {
                out.add(n.str("next"));
                for (Map<String, Object> ch : n.rows("choices")) {
                    out.add(String.valueOf(ch.getOrDefault("next", "")));
                }
            }
            case "combo" -> {
                out.add(n.str("next"));
                if (n.data.get("members") instanceof List<?> list) {
                    for (Object o : list) out.add(String.valueOf(o));
                }
            }
            default -> out.add(n.str("next"));
        }
        return out;
    }

    private static final java.util.Set<String> COMBO_EXCLUDED = java.util.Set.of("conditional", "combo", "wait");

    @Nonnull
    private static List<DropdownEntryInfo> comboMemberOptions(@Nonnull List<Node> nodes, @Nonnull String selfId) {
        List<DropdownEntryInfo> out = new ArrayList<>();
        out.add(new DropdownEntryInfo(LocalizableString.fromString("(none)"), ""));
        for (Node n : nodes) {
            if (n.id.equals(selfId) || COMBO_EXCLUDED.contains(n.type)) continue;
            out.add(new DropdownEntryInfo(LocalizableString.fromString(n.id + "  (" + n.type + ")"), n.id));
        }
        return out;
    }

    @Nonnull
    private static List<DropdownEntryInfo> nodeTargets(@Nonnull List<Node> nodes) {
        List<DropdownEntryInfo> out = new ArrayList<>();
        out.add(new DropdownEntryInfo(LocalizableString.fromString("(end / stop)"), ""));
        for (Node n : nodes) out.add(new DropdownEntryInfo(LocalizableString.fromString(n.id), n.id));
        return out;
    }

    private static List<DropdownEntryInfo> nodeTargetsFiltered(@Nonnull List<Node> nodes, @Nullable String filter) {
        String f = filter == null ? "" : filter.trim().toLowerCase();
        if (f.isEmpty()) return nodeTargets(nodes);
        List<DropdownEntryInfo> out = new ArrayList<>();
        out.add(new DropdownEntryInfo(LocalizableString.fromString("(end / stop)"), ""));
        for (Node n : nodes) if (n.id.toLowerCase().contains(f)) out.add(new DropdownEntryInfo(LocalizableString.fromString(n.id), n.id));
        return out;
    }

    private void searchableTarget(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events,
                                  @Nonnull String ddId, @Nonnull String selector,
                                  @Nonnull List<Node> nodes, @Nullable String value) {
        setDropdown(ui, selector, nodeTargetsFiltered(nodes, ddSearch.get(ddId)), value);
        ui.set(selector + "Search.Value", ddSearch.getOrDefault(ddId, ""));
        bind(events, CustomUIEventBindingType.ValueChanged, selector + "Search",
            EventData.of(Data.KEY_ACTION, Data.ACTION_DD_SEARCH)
                .append(Data.KEY_DD_ID, ddId)
                .append(Data.KEY_DD_SEARCH, selector + "Search.Value"));
    }

    private static void setDropdown(@Nonnull UICommandBuilder ui, @Nonnull String selector,
                                    @Nonnull List<DropdownEntryInfo> entries, @Nullable String value) {
        ui.set(selector + ".Entries", entries);
        ui.set(selector + ".Value", value == null ? "" : value);
    }

    private void refreshSearchableDropdown(@Nonnull String ddId) {
        UICommandBuilder ui = new UICommandBuilder();
        if ("mnext".equals(ddId) || "mift".equals(ddId) || "miff".equals(ddId)) {
            String sel = "mnext".equals(ddId) ? "#MNext" : "mift".equals(ddId) ? "#MIfTrue" : "#MIfFalse";
            ui.set(sel + ".Entries", nodeTargetsFiltered(loadNodes(), ddSearch.getOrDefault(ddId, "")));
        } else if ("addcomp".equals(ddId)) {
            Store<EntityStore> store = npcRef.getStore();
            if (store == null) return;
            String f = ddSearch.getOrDefault("addcomp", "").trim().toLowerCase();
            List<DropdownEntryInfo> options = new ArrayList<>();
            for (String[] c : ComponentFields.addable(store, npcRef)) {
                if (f.isEmpty() || c[1].toLowerCase().contains(f) || c[0].toLowerCase().contains(f))
                    options.add(new DropdownEntryInfo(LocalizableString.fromString(c[1]), c[0]));
            }
            ui.set("#AddCompDropdown.Entries", options);
        } else {
            return;
        }
        sendUpdate(ui, false);
    }

    private void renderNodeList(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events,
                               @Nonnull List<Node> nodes, @Nonnull java.util.Set<String> ids) {
        ui.clear("#NodeList");
        String nf = nodeFilter.trim().toLowerCase();
        if (!nf.isEmpty()) {
            boolean any = false;
            for (int i = 0; i < nodes.size(); i++) {
                Node n = nodes.get(i);
                if (n.id.toLowerCase().contains(nf) || n.type.toLowerCase().contains(nf)) {
                    renderNodeButton(ui, events, i, n, ids, nodes, false);
                    any = true;
                }
            }
            ui.set("#NodeEmpty.Visible", !any);
            return;
        }
        ui.set("#NodeEmpty.Visible", nodes.isEmpty());
        for (int i = 0; i < nodes.size(); i++) {
            if (nodes.get(i).folder.isEmpty()) renderNodeButton(ui, events, i, nodes.get(i), ids, nodes, false);
        }
        int fi = 0;
        for (String folder : groupsUnion(nodes)) {
            boolean collapsed = collapsedFolders.contains(folder);
            renderFolderHeader(ui, events, fi++, folder, collapsed);
            if (!collapsed) {
                for (int i = 0; i < nodes.size(); i++) {
                    if (folder.equals(nodes.get(i).folder)) renderNodeButton(ui, events, i, nodes.get(i), ids, nodes, true);
                }
            }
        }
    }

    private void refreshNodeList() {
        UICommandBuilder ui = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        List<Node> nodes = loadNodes();
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (Node n : nodes) ids.add(n.id);
        renderNodeList(ui, events, nodes, ids);
        sendUpdate(ui, events, false);
    }

    private void renderNodeButton(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events,
                                  int i, @Nonnull Node n, @Nonnull java.util.Set<String> ids,
                                  @Nonnull List<Node> nodes, boolean indent) {
        String bg = n.id.equals(selectedNodeId) ? "#26334A" : "#00000000";
        String tag = (i == 0) ? "   start" : "";
        boolean broken = hasDangling(n, ids);
        String tcol = broken ? "#E0726B" : "#C8D4E6";
        String warn = broken ? "   [!]" : "";
        int padLeft = indent ? 24 : 8;
        ui.appendInline("#NodeList",
            "Group #NodeRow" + i + " { Anchor: (Height: 46, Bottom: 4); Background: " + bg + "; LayoutMode: Left; Padding: (Left: " + padLeft + "); "
                + "Group { Anchor: (Width: 42); LayoutMode: CenterMiddle; "
                + "ItemGrid #NodeIcon" + i + " { Anchor: (Width: 34, Height: 34); SlotsPerRow: 1; Style: ( SlotSize: 34, SlotIconSize: 30, SlotSpacing: 0 ); } } "
                + "Group { FlexWeight: 1; "
                + "Group { Anchor: (Full: 0); LayoutMode: Top; Padding: (Top: 6, Right: 8); "
                + "Label { Anchor: (Height: 18, Bottom: 2); Style: (FontSize: 12, RenderBold: true, TextColor: " + tcol + ", VerticalAlignment: Center); Text: \"" + n.id + tag + warn + "\"; } "
                + "Label { Anchor: (Height: 15); Style: (FontSize: 11, TextColor: #8898B5, VerticalAlignment: Center); Text: \"" + edgeLabel(n, nodes) + "\"; } } "
                + "Button #Node" + i + " { Anchor: (Full: 0); Style: ( Default: (Background: #00000000), Hovered: (Background: #FFFFFF(0.06)), Pressed: (Background: #000000(0.12)) ); } } "
                + "Button #NodeMenu" + i + " { Anchor: (Width: 30); "
                + "Style: ( Default: (Background: #00000000), Hovered: (Background: #FFFFFF18), Pressed: (Background: #FFFFFF28) ); "
                + "Group { Anchor: (Full: 0); LayoutMode: CenterMiddle; "
                + "Group { Anchor: (Width: 4, Height: 16); LayoutMode: Top; "
                + "Group { Anchor: (Width: 4, Height: 4, Bottom: 2); Background: #B7C4D6; } "
                + "Group { Anchor: (Width: 4, Height: 4, Bottom: 2); Background: #B7C4D6; } "
                + "Group { Anchor: (Width: 4, Height: 4); Background: #B7C4D6; } } } } }");
        ui.set("#NodeIcon" + i + ".Slots", new ItemGridSlot[]{ new ItemGridSlot(new ItemStack(typeIcon(n.type), 1)) });
        bind(events, CustomUIEventBindingType.Activating, "#Node" + i, EventData.of(Data.KEY_NODE_SEL, n.id));
        bind(events, CustomUIEventBindingType.Activating, "#NodeMenu" + i,
            EventData.of(Data.KEY_ACTION, Data.ACTION_NODE_MENU).append(Data.KEY_MENU_NODE, n.id));
        bind(events, CustomUIEventBindingType.RightClicking, "#Node" + i,
            EventData.of(Data.KEY_ACTION, Data.ACTION_NODE_MENU).append(Data.KEY_MENU_NODE, n.id));
    }

    private void renderFolderHeader(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events,
                                    int fi, @Nonnull String folder, boolean collapsed) {
        String arrow = collapsed ? "[+]" : "[-]";
        ui.appendInline("#NodeList",
            "Button #Folder" + fi + " { Anchor: (Height: 26, Bottom: 3); "
                + "Style: ( Default: (Background: #1A2333), Hovered: (Background: #26334A), Pressed: (Background: #141C29) ); "
                + "Label { Anchor: (Full: 0); Padding: (Horizontal: 8); "
                + "Style: (FontSize: 12, RenderBold: true, TextColor: #AFC2C3, VerticalAlignment: Center); Text: \"" + arrow + "  " + esc(folder) + "\"; } }");
        bind(events, CustomUIEventBindingType.Activating, "#Folder" + fi,
            EventData.of(Data.KEY_ACTION, Data.ACTION_TOGGLE_FOLDER).append(Data.KEY_FOLDER, folder));
        bind(events, CustomUIEventBindingType.RightClicking, "#Folder" + fi,
            EventData.of(Data.KEY_ACTION, Data.ACTION_GROUP_MENU).append(Data.KEY_GROUP_NAME, folder));
    }

    @Nonnull
    private static String cap(@Nonnull String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    @Nonnull
    private static String esc(@Nonnull String s) {
        return s.replace("\\", "").replace("\"", "'").replace("\n", " ").replace("\r", " ");
    }

    @Nonnull
    private String graphType() {
        return interactionView;
    }

    @Nonnull
    private List<TriggerDef> manifestTriggers() {
        return InteractiveCharactersPlugin.getInstance().data().triggers(inspection.entityId);
    }

    @Nullable
    private TriggerDef currentTrigger() {
        for (TriggerDef t : manifestTriggers()) if (t.id.equals(interactionView)) return t;
        return null;
    }

    @Nonnull
    private String currentTriggerType() {
        TriggerDef t = currentTrigger();
        return t != null ? t.type : "use";
    }

    private void ensureManifest(@Nonnull Store<EntityStore> store) {
        YamlStore data = InteractiveCharactersPlugin.getInstance().data();
        if (data.hasManifest(inspection.entityId)) return;
        List<TriggerDef> list = new ArrayList<>();
        list.add(new TriggerDef("use", "On Use (F)", "use"));

        CharacterMarkerComponent m = npcRef.isValid()
            ? store.getComponent(npcRef, CharacterMarkerComponent.getComponentType()) : null;
        float range = (m != null) ? m.getProximityRange() : 0f;
        boolean hasProxNodes = !data.nodes(inspection.entityId, "proximity").isEmpty();
        if (range > 0f || hasProxNodes) {
            TriggerDef p = new TriggerDef("proximity", "On Proximity", "proximity");
            p.range = range > 0f ? range : 5f;
            p.cooldown = (m != null) ? m.getProximityCooldown() : 0f;
            list.add(p);
        }
        try {
            data.saveTriggers(inspection.entityId, list);
        } catch (java.io.IOException e) {
            note(playerRef, Message.raw("Could not create trigger manifest: " + e.getMessage()), NotificationStyle.Danger);
        }
    }

    @Nonnull
    private static String freshTriggerId(@Nonnull List<TriggerDef> existing) {
        java.util.Set<String> used = new java.util.HashSet<>();
        for (TriggerDef t : existing) used.add(t.id);
        for (int i = 1; ; i++) {
            String id = "t" + i;
            if (!used.contains(id)) return id;
        }
    }

    @Nonnull
    private List<Node> loadNodes() {
        return InteractiveCharactersPlugin.getInstance().data().nodes(inspection.entityId, graphType());
    }

    private void persistNodes(@Nonnull List<Node> nodes) {
        try {
            InteractiveCharactersPlugin.getInstance().data().saveNodes(inspection.entityId, graphType(), nodes);
        } catch (java.io.IOException e) {
            note(playerRef, Message.raw("Could not save nodes: " + e.getMessage()), NotificationStyle.Danger);
        }
    }

    private void addNode(@Nonnull Store<EntityStore> store, @Nullable String rawId, @Nullable String type) {
        if (rawId == null || rawId.isBlank()) {
            note(playerRef, Message.raw("Enter a name for the node."), NotificationStyle.Warning);
            return;
        }
        String id = slug(rawId);
        if (id.isEmpty()) return;
        List<Node> nodes = loadNodes();
        for (Node n : nodes) {
            if (n.id.equals(id)) {
                note(playerRef, Message.raw("A node named '" + id + "' already exists."), NotificationStyle.Warning);
                return;
            }
        }
        String t = (type == null || type.isBlank()) ? "dialogue" : type;
        if ("proximity".equals(currentTriggerType()) && "dialogue".equals(t)) t = "command";
        nodes.add(new Node(id, t));
        persistNodes(nodes);
        selectedNodeId = id;
        ensureManaged(store);
        modal = "none";
    }

    private static float parseFloatOr(@Nullable String s, float def) {
        if (s == null || s.isBlank()) return def;
        try {
            return Float.parseFloat(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private void markNpcDirty(@Nonnull Store<EntityStore> store) {
        if (!npcRef.isValid()) return;
        ComponentType<EntityStore, NPCEntity> type = NPCEntity.getComponentType();
        NPCEntity npc = (type == null) ? null : store.getComponent(npcRef, type);
        if (npc != null) npc.markNeedsSave();
    }

    private void ensureManaged(@Nonnull Store<EntityStore> store) {
        if (!npcRef.isValid()) return;
        if (store.getComponent(npcRef, CharacterMarkerComponent.getComponentType()) != null) return;
        this.npcRef = CharacterMarkerComponent.assign(store, npcRef, "", null);
        refreshInspection(store);
    }

    private void setNodeType(@Nullable String type) {
        if (type == null || selectedNodeId == null) return;
        List<Node> nodes = loadNodes();
        for (Node n : nodes) {
            if (n.id.equals(selectedNodeId) && !n.type.equals(type)) {
                n.type = type;
                n.data.clear();
            }
        }
        persistNodes(nodes);
    }

    private void saveNode(@Nonnull Data data) {
        if (selectedNodeId == null) return;
        List<Node> nodes = loadNodes();
        for (Node n : nodes) {
            if (!n.id.equals(selectedNodeId)) continue;
            n.data.clear();
            NodeModule mod = ModuleRegistry.get(n.type);
            if (mod != null) {
                saveModuleNode(n, mod, data);
                continue;
            }
            switch (n.type) {
                case "dialogue" -> {
                    n.data.put("speaker", trim(data.nodeSpeaker));
                    n.data.put("text", data.nodeText == null ? "" : data.nodeText);
                    List<Map<String, Object>> choices = new ArrayList<>();
                    for (int c = 0; c < MAX_CHOICES; c++) {
                        String label = trim(data.choiceLabel[c]);
                        if (label.isEmpty()) continue;
                        Map<String, Object> ch = new LinkedHashMap<>();
                        ch.put("label", label);
                        ch.put("next", trim(data.choiceNext[c]));
                        choices.add(ch);
                    }
                    if (!choices.isEmpty()) n.data.put("choices", choices);
                    putNext(n, data.dlgNext);
                }
                default -> putNext(n, data.customNext);
            }
        }
        persistNodes(nodes);
        note(playerRef, Message.raw("Saved node " + selectedNodeId + "."), NotificationStyle.Success);
    }

    private void saveModuleNode(@Nonnull Node n, @Nonnull NodeModule mod, @Nonnull Data data) {
        for (ModuleField f : mod.fields()) {
            if (f.type == ModuleField.Type.ROWS) {
                List<Map<String, Object>> rows = new ArrayList<>();
                List<ModuleField> cols = f.subFields;
                for (int i = 0; i < MAX_ITEMS; i++) {
                    String c0 = trim(data.modRowItem[i]);
                    if (c0.isEmpty()) continue;
                    Map<String, Object> row = new LinkedHashMap<>();
                    if (cols != null && !cols.isEmpty()) row.put(cols.get(0).key, c0);
                    if (cols != null && cols.size() > 1) row.put(cols.get(1).key, trim(data.modRowCount[i]));
                    rows.add(row);
                }
                if (!rows.isEmpty()) n.data.put(f.key, rows);
            } else if (f.type == ModuleField.Type.PICKER) {
                String pick = trim(data.modFields.get(mod.type() + "." + f.key));
                String custom = trim(data.modFields.get(mod.type() + "." + f.key + ".custom"));
                n.data.put(f.key, OTHER_VALUE.equals(pick) ? custom : pick);
            } else {
                String v = data.modFields.get(mod.type() + "." + f.key);
                n.data.put(f.key, v == null ? "" : trim(v));
            }
        }
        switch (mod.pointers()) {
            case LINEAR -> putNext(n, data.modNext);
            case BRANCH -> { putPointer(n, "ifTrue", data.modIfTrue); putPointer(n, "ifFalse", data.modIfFalse); }
            case COMBO -> {
                List<Object> members = new ArrayList<>();
                for (int i = 0; i < MAX_COMBO; i++) {
                    String mid = trim(data.modMember[i]);
                    if (!mid.isEmpty() && !members.contains(mid)) members.add(mid);
                }
                if (!members.isEmpty()) n.data.put("members", members);
                putNext(n, data.modNext);
            }
            case NONE -> { }
        }
    }

    private static void putPointer(@Nonnull Node n, @Nonnull String key, @Nullable String val) {
        String t = trim(val);
        if (!t.isEmpty()) n.data.put(key, t);
    }

    private void deleteNode() {
        if (selectedNodeId == null) return;
        List<Node> nodes = loadNodes();
        nodes.removeIf(n -> n.id.equals(selectedNodeId));
        persistNodes(nodes);
        selectedNodeId = null;
    }

    private void duplicateNode() {
        if (selectedNodeId == null) return;
        List<Node> nodes = loadNodes();
        int idx = -1;
        Node src = null;
        for (int i = 0; i < nodes.size(); i++) {
            if (nodes.get(i).id.equals(selectedNodeId)) { idx = i; src = nodes.get(i); break; }
        }
        if (src == null) return;
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (Node n : nodes) ids.add(n.id);
        String base = src.id + "_copy";
        String newId = base;
        for (int k = 2; ids.contains(newId); k++) newId = base + "_" + k;
        Node copy = new Node(newId, src.type, new LinkedHashMap<>(src.data));
        nodes.add(idx + 1, copy);
        persistNodes(nodes);
        selectedNodeId = newId;
        note(playerRef, Message.raw("Duplicated as '" + newId + "'."), NotificationStyle.Success);
    }

    private void renameNode(@Nullable String oldId, @Nullable String rawNew) {
        if (oldId == null || rawNew == null) return;
        String newId = slug(rawNew);
        if (newId.isEmpty()) {
            note(playerRef, Message.raw("Invalid node id."), NotificationStyle.Warning);
            return;
        }
        if (newId.equals(oldId)) return;
        List<Node> nodes = loadNodes();
        for (Node n : nodes) {
            if (n.id.equals(newId)) {
                note(playerRef, Message.raw("A node named '" + newId + "' already exists."), NotificationStyle.Warning);
                return;
            }
        }
        boolean found = false;
        for (Node n : nodes) {
            if (n.id.equals(oldId)) { n.id = newId; found = true; }
            rewriteRefs(n, oldId, newId);
        }
        if (!found) return;
        persistNodes(nodes);
        selectedNodeId = newId;
        note(playerRef, Message.raw("Renamed '" + oldId + "' to '" + newId + "'."), NotificationStyle.Success);
    }

    private void moveNodeToFolder(@Nullable String id, @Nullable String rawFolder) {
        if (id == null) return;
        String folder = folderSafe(rawFolder);
        List<Node> nodes = loadNodes();
        for (Node n : nodes) if (n.id.equals(id)) n.folder = folder;
        persistNodes(nodes);
        if (!folder.isEmpty()) collapsedFolders.remove(folder);
    }

    @Nonnull
    private List<String> groupsUnion(@Nonnull List<Node> nodes) {
        java.util.TreeSet<String> set = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        TriggerDef t = currentTrigger();
        if (t != null) set.addAll(t.groups);
        for (Node n : nodes) if (!n.folder.isEmpty()) set.add(n.folder);
        return new ArrayList<>(set);
    }

    private void addGroup(@Nullable String rawName) {
        String name = folderSafe(rawName);
        if (name.isEmpty()) return;
        List<TriggerDef> list = manifestTriggers();
        for (TriggerDef t : list) {
            if (!t.id.equals(interactionView)) continue;
            boolean exists = false;
            for (String g : t.groups) if (g.equalsIgnoreCase(name)) { exists = true; break; }
            if (!exists) t.groups.add(name);
            break;
        }
        saveManifest(list);
        collapsedFolders.remove(name);
    }

    @Nonnull
    private static String folderSafe(@Nullable String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (char c : s.trim().toCharArray()) {
            if (Character.isLetterOrDigit(c) || c == ' ' || c == '_' || c == '-') b.append(c);
        }
        return b.toString().trim();
    }

    private static void rewriteRefs(@Nonnull Node n, @Nonnull String oldId, @Nonnull String newId) {
        for (String key : new String[]{"next", "ifTrue", "ifFalse"}) {
            if (oldId.equals(n.str(key))) n.data.put(key, newId);
        }
        List<Map<String, Object>> choices = n.rows("choices");
        if (!choices.isEmpty()) {
            boolean changed = false;
            for (Map<String, Object> c : choices) {
                if (oldId.equals(String.valueOf(c.get("next")))) { c.put("next", newId); changed = true; }
            }
            if (changed) n.data.put("choices", new ArrayList<Object>(choices));
        }
        if (n.data.get("members") instanceof List<?> list) {
            List<Object> members = new ArrayList<>();
            boolean changed = false;
            for (Object o : list) {
                if (oldId.equals(String.valueOf(o))) { members.add(newId); changed = true; } else members.add(o);
            }
            if (changed) n.data.put("members", members);
        }
    }

    private void setAsStart() {
        if (selectedNodeId == null) return;
        List<Node> nodes = loadNodes();
        int idx = -1;
        for (int i = 0; i < nodes.size(); i++) {
            if (nodes.get(i).id.equals(selectedNodeId)) { idx = i; break; }
        }
        if (idx <= 0) return;
        nodes.add(0, nodes.remove(idx));
        persistNodes(nodes);
        note(playerRef, Message.raw("'" + selectedNodeId + "' is now the start node."), NotificationStyle.Success);
    }

    private void exportTemplate(@Nullable String rawName) {
        String name = trim(rawName);
        if (name.isEmpty()) name = inspection.modelId;
        if (name == null || name.isBlank() || name.startsWith("(")) {
            note(playerRef, Message.raw("Give the template a name (this NPC has no model id to default to)."), NotificationStyle.Warning);
            return;
        }
        List<Node> nodes = loadNodes();
        if (nodes.isEmpty()) {
            note(playerRef, Message.raw("There are no nodes to export."), NotificationStyle.Warning);
            return;
        }
        try {
            InteractiveCharactersPlugin.getInstance().data().saveTemplate(name, nodes);
            note(playerRef, Message.raw("Exported " + nodes.size() + " node(s) as template '" + name + "'."), NotificationStyle.Success);
        } catch (java.io.IOException e) {
            note(playerRef, Message.raw("Export failed: " + e.getMessage()), NotificationStyle.Danger);
        }
    }

    private void importTemplate(@Nonnull Store<EntityStore> store, @Nullable String model, boolean merge) {
        if (model == null || model.isBlank()) return;
        List<Node> incoming = InteractiveCharactersPlugin.getInstance().data().template(model);
        if (incoming.isEmpty()) {
            note(playerRef, Message.raw("Template '" + model + "' has no nodes."), NotificationStyle.Warning);
            return;
        }
        if (merge) {
            List<Node> current = loadNodes();
            java.util.Set<String> have = new java.util.HashSet<>();
            for (Node n : current) have.add(n.id);
            int added = 0, skipped = 0;
            for (Node n : incoming) {
                if (have.add(n.id)) { current.add(n); added++; }
                else skipped++;
            }
            persistNodes(current);
            note(playerRef, Message.raw("Merged template '" + model + "': +" + added + " node(s), "
                + skipped + " kept existing."), NotificationStyle.Success);
        } else {
            persistNodes(incoming);
            note(playerRef, Message.raw("Imported " + incoming.size() + " node(s) from '" + model
                + "' (replaced existing)."), NotificationStyle.Success);
        }
        selectedNodeId = null;
        ensureManaged(store);
    }

    private static void putNext(@Nonnull Node n, @Nullable String next) {
        String v = trim(next);
        if (!v.isEmpty()) n.data.put("next", v);
    }

    @Nonnull
    private static String trim(@Nullable String s) {
        return s == null ? "" : s.trim();
    }

    private static int parseIntOr(@Nullable String s, int def) {
        if (s == null || s.isBlank()) return def;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private void buildIdentity(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        ui.set("#ModelSearch.Value", modelFilter);
        bind(events,CustomUIEventBindingType.ValueChanged, "#ModelSearch",
            EventData.of(Data.KEY_ACTION, Data.ACTION_MODEL_SEARCH).append(Data.KEY_MODEL_SEARCH, "#ModelSearch.Value"));
        appendModelRows(ui, events);

        ui.set("#NameplateToggle.Value", nameplateOn);
        bind(events,CustomUIEventBindingType.ValueChanged, "#NameplateToggle",
            EventData.of(Data.KEY_ACTION, Data.ACTION_NAMEPLATE_TOGGLE).append(Data.KEY_NAME_ON, "#NameplateToggle.Value"));

        ui.set("#Nameplate.Value", inspection.name.startsWith("(") ? "" : inspection.name);
        ui.set("#InteractableToggle.Value", interactableOn);
        ui.set("#InvulnerableToggle.Value", invulnerableOn);
        ui.set("#SelectedModel.Text", selectedModel == null ? "(none selected)" : selectedModel);

        ui.set("#ScaleSlider.Value", clampScale(identScale));
        bind(events,CustomUIEventBindingType.ValueChanged, "#ScaleSlider",
            EventData.of(Data.KEY_ACTION, Data.ACTION_SCALE_SLIDER).append(Data.KEY_SCALE_F, "#ScaleSlider.Value"));
        ui.set("#ScaleField.Value", formatScale(identScale));
        bind(events,CustomUIEventBindingType.ValueChanged, "#ScaleField",
            EventData.of(Data.KEY_ACTION, Data.ACTION_SCALE_INPUT).append(Data.KEY_SCALE, "#ScaleField.Value"));

        String modelForAnims = (selectedModel != null && !selectedModel.isBlank()) ? selectedModel : inspection.modelId;
        List<String> animations = animationsFor(modelForAnims);
        List<DropdownEntryInfo> animEntries = new ArrayList<>();
        animEntries.add(new DropdownEntryInfo(LocalizableString.fromString("(none)"), ""));
        for (String a : animations) animEntries.add(new DropdownEntryInfo(LocalizableString.fromString(a), a));
        ui.set("#DefaultAnim.Entries", animEntries);
        ui.set("#DefaultAnim.Value", inspection.defaultAnimation == null ? "" : inspection.defaultAnimation);
        ui.set("#DefaultAnimEmpty.Visible", animations.isEmpty());

        EventData save = EventData.of(Data.KEY_ACTION, Data.ACTION_SAVE_IDENTITY)
            .append(Data.KEY_NAMEPLATE, "#Nameplate.Value")
            .append(Data.KEY_SCALE, "#ScaleField.Value")
            .append(Data.KEY_NAME_ON, "#NameplateToggle.Value")
            .append(Data.KEY_INTERACTABLE, "#InteractableToggle.Value")
            .append(Data.KEY_INVULNERABLE, "#InvulnerableToggle.Value")
            .append(Data.KEY_DEFAULT_ANIM, "#DefaultAnim.Value")
            .append(Data.KEY_MOVE_MODE, "#MoveMode.Value");
        bind(events,CustomUIEventBindingType.Activating, "#SaveIdentityBtn", save);

        List<DropdownEntryInfo> moveModes = new ArrayList<>();
        moveModes.add(new DropdownEntryInfo(LocalizableString.fromString("Original (entity AI)"), "original"));
        moveModes.add(new DropdownEntryInfo(LocalizableString.fromString("Controllable (forced nav)"), "controllable"));
        moveModes.add(new DropdownEntryInfo(LocalizableString.fromString("Wander (auto-roam)"), "wander"));
        ui.set("#MoveMode.Entries", moveModes);
        String role = inspection.roleName == null ? "" : inspection.roleName;
        ui.set("#MoveMode.Value", CONTROLLABLE_ROLE.equals(role) ? "controllable"
            : (WANDER_ROLE.equals(role) ? "wander" : "original"));
        ui.set("#MovementStatus.Text", movementStatusText());
    }

    @Nonnull
    private String movementStatusText() {
        String role = inspection.roleName == null ? "" : inspection.roleName;
        if (CONTROLLABLE_ROLE.equals(role)) return "Controllable - Navigate nodes drive this NPC.";
        if (WANDER_ROLE.equals(role)) return "Wander - roaming on its own (no nodes needed).";
        return (role.isBlank() ? "No role." : "Role: " + role) + "  (its own AI)";
    }

    private void applyMovementMode(@Nonnull Store<EntityStore> store, @Nonnull String mode) {
        if (!npcRef.isValid()) return;
        NPCEntity npc = store.getComponent(npcRef, NPCEntity.getComponentType());
        if (npc == null) {
            note(playerRef, Message.raw("This entity isn't an NPC - can't change its movement."), NotificationStyle.Danger);
            return;
        }
        CharacterMarkerComponent marker = store.getComponent(npcRef, CharacterMarkerComponent.getComponentType());
        String current = npc.getRoleName() == null ? "" : npc.getRoleName();
        boolean ours = CONTROLLABLE_ROLE.equals(current) || WANDER_ROLE.equals(current);

        if (mode.isBlank()) return;
        String target;
        switch (mode) {
            case "controllable" -> target = CONTROLLABLE_ROLE;
            case "wander" -> target = WANDER_ROLE;
            default -> {
                target = (marker != null) ? marker.getSavedRole() : "";
                if (target.isBlank()) {
                    if (ours) note(playerRef, Message.raw("No original role was saved - can't revert this NPC."), NotificationStyle.Warning);
                    return;
                }
            }
        }
        if (target.equals(current)) return;
        int idx = NPCPlugin.get().getIndex(target);
        if (idx < 0) {
            note(playerRef, Message.raw("Role '" + target + "' isn't loaded."), NotificationStyle.Danger);
            return;
        }
        UUIDComponent uc = store.getComponent(npcRef, UUIDComponent.getComponentType());
        UUID uuid = (uc == null) ? null : uc.getUuid();
        try {
            if (!"original".equals(mode) && !ours && marker != null) {
                marker.setSavedRole(current);
                npc.markNeedsSave();
            }
            Role role = npc.getRole();
            if (role != null) {
                RoleChangeSystem.requestRoleChange(npcRef, role, idx, false, store);
            } else {
                npc.setRoleName(target);
                npc.setRoleIndex(idx);
            }
            note(playerRef, Message.raw("Movement mode -> " + mode + "."), NotificationStyle.Default);
            scheduleRebind(store, uuid);
        } catch (RuntimeException e) {
            note(playerRef, Message.raw("Role change failed: " + e.getMessage()), NotificationStyle.Danger);
        }
    }

    private void scheduleRebind(@Nonnull Store<EntityStore> store, @Nullable UUID uuid) {
        if (uuid == null) return;
        World world;
        try {
            world = ((EntityStore) store.getExternalData()).getWorld();
        } catch (Exception e) {
            return;
        }
        if (world == null) return;
        HytaleServer.SCHEDULED_EXECUTOR.schedule(() -> world.execute(() -> {
            try {
                Ref<EntityStore> newRef = ((EntityStore) store.getExternalData()).getRefFromUUID(uuid);
                if (newRef != null && newRef.isValid()) {
                    this.npcRef = newRef;
                    NPCEntity rebuilt = store.getComponent(newRef, NPCEntity.getComponentType());
                    if (rebuilt != null) rebuilt.markNeedsSave();
                    refreshInspection(store);
                    rebuild();
                }
            } catch (RuntimeException ignored) {
            }
        }), 400, TimeUnit.MILLISECONDS);
    }

    @Nonnull
    private static List<String> animationsFor(@Nullable String modelId) {
        List<String> out = new ArrayList<>();
        if (modelId == null || modelId.isBlank() || modelId.startsWith("(")) return out;
        try {
            ModelAsset asset = ModelAsset.getAssetMap().getAssetMap().get(modelId);
            if (asset != null) out.addAll(asset.getAnimationSetMap().keySet());
        } catch (Exception ignored) {
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    @Nonnull
    private static List<String> allSounds() {
        List<String> out = new ArrayList<>();
        try {
            out.addAll(SoundEvent.getAssetMap().getAssetMap().keySet());
        } catch (Exception ignored) {
        }
        out.remove("EMPTY");
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    @Nonnull
    private static List<String> allModels() {
        List<String> out = new ArrayList<>();
        try {
            out.addAll(ModelAsset.getAssetMap().getAssetMap().keySet());
        } catch (Exception ignored) {
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    private void appendModelRows(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events) {
        String filter = modelFilter.trim().toLowerCase();
        List<String> models = allModels();
        int shown = 0;
        for (int i = 0; i < models.size() && shown < 200; i++) {
            String id = models.get(i);
            if (!filter.isEmpty() && !id.toLowerCase().contains(filter)) continue;
            String bg = id.equals(selectedModel) ? "#26334A" : "#00000000";
            ui.appendInline("#ModelList",
                "Button #Model" + i + " { Anchor: (Height: 24, Bottom: 2); "
                    + "Style: ( Default: (Background: " + bg + "), Hovered: (Background: #26334A), Pressed: (Background: #1A2333) ); "
                    + "Label { Anchor: (Full: 0); Padding: (Horizontal: 8); "
                    + "Style: (FontSize: 12, TextColor: #C8D4E6, VerticalAlignment: Center); Text: \"" + id + "\"; } }");
            bind(events,CustomUIEventBindingType.Activating, "#Model" + i,
                EventData.of(Data.KEY_MODEL, id));
            shown++;
        }
    }

    private void refreshModelList() {
        UICommandBuilder ui = new UICommandBuilder();
        UIEventBuilder events = new UIEventBuilder();
        ui.clear("#ModelList");
        appendModelRows(ui, events);
        ui.set("#SelectedModel.Text", selectedModel == null ? "(none selected)" : selectedModel);
        sendUpdate(ui, events, false);
    }

    private static float clampScale(float f) {
        return Math.max(0.5f, Math.min(5.0f, f));
    }

    @Nonnull
    private static String formatScale(float f) {
        return String.format(Locale.ROOT, "%.2f", f);
    }

    @Nullable
    private static Float parseScale(@Nullable String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Float.parseFloat(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int parseSection(@Nullable String s) {
        if (s == null || s.isBlank()) return -1;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }


    private void buildInventory(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events, @Nonnull Store<EntityStore> store) {
        boolean any = false;
        for (int i = 0; i < SECTION_IDS.length; i++) {
            ItemContainer c = sectionContainer(store, SECTION_IDS[i]);
            boolean has = c != null && c.getCapacity() > 0;
            ui.set(SECTION_SEC[i] + ".Visible", has);
            if (has) {
                ui.set(SECTION_GRID[i] + ".Slots", slotsOf(c));
                bind(events, CustomUIEventBindingType.Activating, SECTION_EDIT[i],
                    EventData.of(Data.KEY_ACTION, Data.ACTION_OPEN_INV).append(Data.KEY_SECTION, String.valueOf(SECTION_IDS[i])));
                any = true;
            }
        }
        ui.set("#InvEmpty.Visible", !any);

        ItemContainer hot = sectionContainer(store, InventoryComponent.HOTBAR_SECTION_ID);
        boolean hasHotbar = hot != null && hot.getCapacity() > 0;
        ui.set("#HeldRow.Visible", hasHotbar);
        if (hasHotbar) {
            List<DropdownEntryInfo> entries = new ArrayList<>();
            short cap = hot.getCapacity();
            for (short s = 0; s < cap; s++) {
                ItemStack st = hot.getItemStack(s);
                String name = (st != null && !st.isEmpty()) ? st.getItemId() : "(empty)";
                entries.add(new DropdownEntryInfo(LocalizableString.fromString(name), String.valueOf(s)));
            }
            ui.set("#HeldSlot.Entries", entries);
            InventoryComponent.Hotbar hotbar = npcRef.isValid()
                ? store.getComponent(npcRef, InventoryComponent.Hotbar.getComponentType()) : null;
            ui.set("#HeldSlot.Value", String.valueOf(hotbar != null ? hotbar.getActiveSlot() : 0));
            bind(events, CustomUIEventBindingType.ValueChanged, "#HeldSlot",
                EventData.of(Data.KEY_ACTION, Data.ACTION_SET_HELD).append(Data.KEY_HELD_SLOT, "#HeldSlot.Value"));
        }
    }

    private void setActiveHotbar(@Nonnull Store<EntityStore> store, @Nullable String slotStr) {
        if (!npcRef.isValid()) return;
        int slot = parseSection(slotStr);
        if (slot < 0) return;
        InventoryComponent.Hotbar hotbar = store.getComponent(npcRef, InventoryComponent.Hotbar.getComponentType());
        if (hotbar == null) return;
        hotbar.setActiveSlot((byte) slot, npcRef, store);
        ComponentType<EntityStore, NPCEntity> npcType = NPCEntity.getComponentType();
        NPCEntity npc = (npcType == null) ? null : store.getComponent(npcRef, npcType);
        if (npc != null) npc.markNeedsSave();
        note(playerRef, Message.raw("Held slot set to " + slot + "."), NotificationStyle.Success);
    }

    private void buildInvFlyout(@Nonnull UICommandBuilder ui, @Nonnull UIEventBuilder events,
                                @Nonnull Store<EntityStore> store) {
        ui.clear("#InvFlyoutSlot");
        List<Integer> present = new ArrayList<>();
        for (int i = 0; i < SECTION_IDS.length; i++) {
            ItemContainer c = sectionContainer(store, SECTION_IDS[i]);
            if (c != null && c.getCapacity() > 0) present.add(i);
        }
        if (present.isEmpty()) {
            ui.appendInline("#InvFlyoutSlot",
                menuOpen(38) + "Label { Anchor: (Height: 24); Style: (FontSize: 12, TextColor: #6E7C92, HorizontalAlignment: Center, VerticalAlignment: Center); Text: \"No inventory\"; } } }");
            bind(events, CustomUIEventBindingType.MouseExited, "#InvFlyoutMenu",
                EventData.of(Data.KEY_ACTION, Data.ACTION_FLYOUT_HIDE));
            return;
        }
        int count = present.size() + 1;
        int height = count * 30 + 12;
        StringBuilder sb = new StringBuilder(menuOpen(height));
        int idx = 0;
        for (int si : present) sb.append(menuItem("InvOpt" + (idx++), SECTION_NAME[si]));
        sb.append(menuItem("InvOpt" + idx, "Everything"));
        sb.append("} }");
        ui.appendInline("#InvFlyoutSlot", sb.toString());

        idx = 0;
        for (int si : present) {
            bind(events, CustomUIEventBindingType.Activating, "#InvOpt" + (idx++),
                EventData.of(Data.KEY_ACTION, Data.ACTION_OPEN_INV).append(Data.KEY_SECTION, String.valueOf(SECTION_IDS[si])));
        }
        bind(events, CustomUIEventBindingType.Activating, "#InvOpt" + idx,
            EventData.of(Data.KEY_ACTION, Data.ACTION_OPEN_INV).append(Data.KEY_SECTION, "all"));
        bind(events, CustomUIEventBindingType.MouseExited, "#InvFlyoutMenu",
            EventData.of(Data.KEY_ACTION, Data.ACTION_FLYOUT_HIDE));
    }

    @Nonnull
    private static String menuOpen(int height) {
        return "Button #InvFlyoutMenu { Anchor: (Height: " + height + "); "
            + "Style: ( Default: (Background: #00000000), Hovered: (Background: #00000000), Pressed: (Background: #00000000) ); "
            + "Group { Anchor: (Full: 0); Background: #16212F(0.98); OutlineColor: #2A3A55; OutlineSize: 1; LayoutMode: Top; Padding: (Vertical: 6); ";
    }

    @Nonnull
    private static String menuItem(@Nonnull String id, @Nonnull String text) {
        return "Button #" + id + " { Anchor: (Height: 28); "
            + "Style: ( Default: (Background: #00000000), Hovered: (Background: #26334A), Pressed: (Background: #1A2333) ); "
            + "Label { Anchor: (Full: 0); Padding: (Horizontal: 14); "
            + "Style: (FontSize: 13, TextColor: #C8D4E6, VerticalAlignment: Center); Text: \"" + text + "\"; } } ";
    }

    private void setFlyout(boolean visible) {
        UICommandBuilder ui = new UICommandBuilder();
        ui.set("#InvFlyout.Visible", visible);
        sendUpdate(ui, false);
    }

    private void openInventoryWindow(@Nonnull Ref<EntityStore> ref, @Nonnull Store<EntityStore> store,
                                     @Nullable String selection) {
        if (!npcRef.isValid()) return;
        Player player = store.getComponent(ref, Player.getComponentType());
        if (player == null) return;
        try {
            ItemContainer container = "all".equals(selection)
                ? InventoryComponent.getCombined(store, npcRef, InventoryComponent.EVERYTHING)
                : sectionContainer(store, parseSection(selection));
            if (container == null) {
                note(playerRef, Message.raw("That section isn't available."), NotificationStyle.Warning);
                return;
            }
            player.getPageManager().setPageWithWindows(ref, store, Page.Bench, true, new NpcInventoryWindow(container, npcRef));
        } catch (Exception e) {
            note(playerRef, Message.raw("Couldn't open inventory: " + e.getMessage()), NotificationStyle.Warning);
        }
    }

    private static final class NpcInventoryWindow extends ContainerWindow {
        private final Ref<EntityStore> npcRef;

        NpcInventoryWindow(@Nonnull ItemContainer container, @Nonnull Ref<EntityStore> npcRef) {
            super(container);
            this.npcRef = npcRef;
        }

        @Override
        public void onClose0(@Nonnull Ref<EntityStore> ref, @Nonnull ComponentAccessor<EntityStore> accessor) {
            super.onClose0(ref, accessor);
            ComponentType<EntityStore, NPCEntity> type = NPCEntity.getComponentType();
            if (type != null && npcRef.isValid()) {
                NPCEntity npc = accessor.getComponent(npcRef, type);
                if (npc != null) npc.markNeedsSave();
            }
        }
    }

    @Nullable
    private ItemContainer sectionContainer(@Nonnull Store<EntityStore> store, int sectionId) {
        try {
            return InventoryUtils.getSectionById(npcRef, sectionId, store);
        } catch (Exception e) {
            return null;
        }
    }

    @Nonnull
    private static ItemGridSlot[] slotsOf(@Nonnull ItemContainer container) {
        short cap = container.getCapacity();
        ItemGridSlot[] slots = new ItemGridSlot[cap];
        for (short s = 0; s < cap; s++) {
            ItemStack stack = container.getItemStack(s);
            slots[s] = (stack != null && !stack.isEmpty()) ? new ItemGridSlot(stack) : new ItemGridSlot();
        }
        return slots;
    }


    @Override
    public void handleDataEvent(@Nonnull Ref<EntityStore> ref,
                                @Nonnull Store<EntityStore> store,
                                @Nonnull Data data) {
        super.handleDataEvent(ref, store, data);

        if (data.comp != null && !data.comp.isBlank()) {
            selectedComp = data.comp;
            rebuild();
            return;
        }
        if (data.assign != null && !data.assign.isBlank()) {
            assignProfile(store, data.assign);
            refreshInspection(store);
            rebuild();
            return;
        }
        if (data.model != null && !data.model.isBlank()) {
            selectedModel = data.model.trim();
            refreshModelList();
            return;
        }
        if (data.nodeSel != null && !data.nodeSel.isBlank()) {
            selectedNodeId = data.nodeSel;
            menuNodeId = null;
            rebuild();
            return;
        }

        String action = data.action == null ? "" : data.action;
        switch (action) {
            case Data.ACTION_TAB -> {
                if (data.tab != null) tab = data.tab;
                menuNodeId = null;
            }
            case Data.ACTION_SEARCH -> {
                compFilter = data.search == null ? "" : data.search;
                refreshCompList();
                return;
            }
            case Data.ACTION_NODE_SEARCH -> {
                nodeFilter = data.nodeSearch == null ? "" : data.nodeSearch;
                refreshNodeList();
                return;
            }
            case Data.ACTION_MOD_PICK -> {
                UICommandBuilder ui = new UICommandBuilder();
                ui.set("#MPickCustom.Visible", OTHER_VALUE.equals(trim(data.modPickVal)));
                sendUpdate(ui, false);
                return;
            }
            case Data.ACTION_MOD_SEARCH -> {
                ddSearch.put("modpick", data.ddSearch == null ? "" : data.ddSearch);
                if (modPickerProvider != null) {
                    String filter = ddSearch.getOrDefault("modpick", "").trim().toLowerCase();
                    List<DropdownEntryInfo> entries = new ArrayList<>();
                    for (String[] o : dynamicOptions(modPickerProvider, store)) {
                        if (!filter.isEmpty()
                                && !o[1].toLowerCase().contains(filter) && !o[0].toLowerCase().contains(filter)) continue;
                        entries.add(new DropdownEntryInfo(LocalizableString.fromString(o[1]), o[0]));
                    }
                    entries.add(new DropdownEntryInfo(LocalizableString.fromString(OTHER_LABEL), OTHER_VALUE));
                    UICommandBuilder ui = new UICommandBuilder();
                    ui.set("#MPickDrop.Entries", entries);
                    sendUpdate(ui, false);
                }
                return;
            }
            case Data.ACTION_DD_SEARCH -> {
                if (data.ddId != null) {
                    ddSearch.put(data.ddId, data.ddSearch == null ? "" : data.ddSearch);
                    refreshSearchableDropdown(data.ddId);
                }
                return;
            }
            case Data.ACTION_MODEL_SEARCH -> {
                modelFilter = data.modelSearch == null ? "" : data.modelSearch;
                refreshModelList();
                return;
            }
            case Data.ACTION_OPEN_INV -> {
                openInventoryWindow(ref, store, data.section);
                return;
            }
            case Data.ACTION_SET_HELD -> {
                setActiveHotbar(store, data.heldSlot);
                return;
            }
            case Data.ACTION_FLYOUT_SHOW -> { setFlyout(true); return; }
            case Data.ACTION_FLYOUT_HIDE -> { setFlyout(false); return; }
            case Data.ACTION_SCALE_SLIDER -> {
                identScale = clampScale(data.scaleF);
                UICommandBuilder ui = new UICommandBuilder();
                ui.set("#ScaleField.Value", formatScale(identScale));
                sendUpdate(ui, false);
                return;
            }
            case Data.ACTION_SCALE_INPUT -> {
                Float f = parseScale(data.scale);
                if (f != null) {
                    identScale = f;
                    UICommandBuilder ui = new UICommandBuilder();
                    ui.set("#ScaleSlider.Value", clampScale(f));
                    sendUpdate(ui, false);
                }
                return;
            }
            case Data.ACTION_NAMEPLATE_TOGGLE -> {
                nameplateOn = data.nameOn;
                return;
            }
            case Data.ACTION_SAVE_COMP -> saveComponent(store, data);
            case Data.ACTION_ADD_COMP -> {
                if (data.addComp != null && !data.addComp.isBlank()) {
                    String err = ComponentFields.add(store, npcRef, data.addComp.trim());
                    note(playerRef, err == null ? Message.raw("Added component.") : Message.raw("Add failed: " + err), err == null ? NotificationStyle.Success : NotificationStyle.Warning);
                    refreshInspection(store);
                }
            }
            case Data.ACTION_REMOVE_COMP -> {
                if (selectedComp != null) removeComponent(store, selectedComp);
            }
            case Data.ACTION_INT_EDIT -> {
                interactionView = (data.intType == null || data.intType.isBlank()) ? "home" : data.intType;
                selectedNodeId = null;
                menuNodeId = null;
                nodeFilter = "";
            }
            case Data.ACTION_INT_HOME -> {
                interactionView = "home";
                selectedNodeId = null;
                menuNodeId = null;
            }
            case Data.ACTION_ADD_TRIGGER -> { addTrigger(store, data.newTrigName, data.newTrigType); menuNodeId = null; }
            case Data.ACTION_TRIG_ADD_OPEN -> {
                trigModalTab = "builtin";
                trigModalSearch = "";
                trigModalName = "";
                trigModalType = "use";
                modal = "trigger";
            }
            case Data.ACTION_TRIG_ADD_TAB -> {
                if (data.taTab != null && !data.taTab.isBlank()) trigModalTab = data.taTab;
                refreshTriggerAddModal();
                return;
            }
            case Data.ACTION_TRIG_ADD_SELECT -> {
                if (data.taType != null && !data.taType.isBlank()) trigModalType = data.taType;
                refreshTriggerAddModal();
                return;
            }
            case Data.ACTION_TRIG_ADD_SEARCH -> {
                trigModalSearch = data.taSearch == null ? "" : data.taSearch;
                refreshTriggerAddModal();
                return;
            }
            case Data.ACTION_TRIG_ADD_CREATE -> {
                trigModalName = data.taName == null ? "" : data.taName;
                addTrigger(store, data.taName, trigModalType);
                menuNodeId = null;
            }
            case Data.ACTION_DELETE_TRIGGER -> deleteTrigger(store, data.intType);
            case Data.ACTION_SAVE_TRIGGER -> saveTriggerSettings(data);
            case Data.ACTION_TRIG_SETTINGS -> { selectedNodeId = null; menuNodeId = null; }
            case Data.ACTION_NEW_RULE -> { ruleEditIndex = -1; ruleModalTab = "builtin"; ruleModalType = "variable"; ruleModalSearch = ""; resetRuleDraft(); modal = "rule"; }
            case Data.ACTION_EDIT_RULE -> {
                TriggerDef t = currentTrigger();
                int idx = parseIntOr(data.ruleIdx, -1);
                if (t != null && idx >= 0 && idx < t.rules.size()) {
                    ruleEditIndex = idx;
                    loadRuleIntoDraft(t.rules.get(idx));
                    modal = "rule";
                }
            }
            case Data.ACTION_RULE_TAB -> {
                if (data.raTab != null && !data.raTab.isBlank()) ruleModalTab = data.raTab;
                refreshRuleAddModal();
                return;
            }
            case Data.ACTION_RULE_SELECT -> {
                if (data.raType != null && !data.raType.isBlank() && !data.raType.equals(ruleModalType)) {
                    ruleModalType = data.raType;
                    resetRuleDraft();
                }
                refreshRuleAddModal();
                return;
            }
            case Data.ACTION_RULE_SEARCH -> {
                if (data.raSearch != null) ruleModalSearch = data.raSearch;
                refreshRuleAddModal();
                return;
            }
            case Data.ACTION_COMMIT_RULE -> commitRule(data);
            case Data.ACTION_DELETE_RULE -> deleteRule(data);
            case Data.ACTION_NODE_ADD_OPEN -> {
                nodeModalTab = "builtin";
                nodeModalSearch = "";
                nodeModalName = "";
                nodeModalType = "proximity".equals(currentTriggerType()) ? "command" : "dialogue";
                modal = "node";
            }
            case Data.ACTION_NODE_ADD_TAB -> {
                if (data.naTab != null && !data.naTab.isBlank()) nodeModalTab = data.naTab;
                refreshNodeAddModal();
                return;
            }
            case Data.ACTION_NODE_ADD_SELECT -> {
                if (data.naType != null && !data.naType.isBlank()) nodeModalType = data.naType;
                refreshNodeAddModal();
                return;
            }
            case Data.ACTION_NODE_ADD_SEARCH -> {
                nodeModalSearch = data.naSearch == null ? "" : data.naSearch;
                refreshNodeAddModal();
                return;
            }
            case Data.ACTION_NODE_ADD_CREATE -> {
                nodeModalName = data.naName == null ? "" : data.naName;
                addNode(store, data.naName, nodeModalType);
            }
            case Data.ACTION_NODE_TYPE -> setNodeType(data.nodeType);
            case Data.ACTION_SAVE_NODE -> saveNode(data);
            case Data.ACTION_DELETE_NODE -> { deleteNode(); menuNodeId = null; }
            case Data.ACTION_SET_START -> { setAsStart(); menuNodeId = null; }
            case Data.ACTION_DUP_NODE -> { duplicateNode(); menuNodeId = null; }
            case Data.ACTION_NODE_MENU -> {
                if (data.menuNode != null && !data.menuNode.isBlank()) {
                    selectedNodeId = data.menuNode;
                    menuNodeId = data.menuNode;
                    menuGroup = null;
                }
            }
            case Data.ACTION_GROUP_MENU -> {
                if (data.groupName != null && !data.groupName.isBlank()) {
                    menuGroup = data.groupName;
                    menuNodeId = null;
                }
            }
            case Data.ACTION_RENAME_GROUP -> { renameGroup(menuGroup, data.groupRename); menuGroup = null; }
            case Data.ACTION_DELETE_GROUP -> { deleteGroup(menuGroup); menuGroup = null; }
            case Data.ACTION_MENU_CLOSE -> { menuNodeId = null; menuGroup = null; }
            case Data.ACTION_RENAME_NODE -> { renameNode(selectedNodeId, data.rename); menuNodeId = null; }
            case Data.ACTION_MOVE_FOLDER -> { moveNodeToFolder(selectedNodeId, data.menuFolder); menuNodeId = null; }
            case Data.ACTION_ADD_GROUP -> addGroup(data.newGroup);
            case Data.ACTION_TOGGLE_FOLDER -> {
                if (data.folder != null && !data.folder.isBlank()) {
                    if (!collapsedFolders.remove(data.folder)) collapsedFolders.add(data.folder);
                }
            }
            case Data.ACTION_OPEN_EXPORT -> modal = "export";
            case Data.ACTION_OPEN_IMPORT -> modal = "import";
            case Data.ACTION_CLOSE_MODAL -> { if (pendingQuickstart) { pendingQuickstart = false; modal = "quickstart"; } else modal = "none"; }
            case Data.ACTION_EXPORT -> {
                exportTemplate(data.exportName);
                modal = "none";
            }
            case Data.ACTION_IMPORT -> {
                importTemplate(store, data.importModel, data.merge);
                modal = "none";
            }
            case Data.ACTION_UNASSIGN -> {
                clearProfile(store);
                refreshInspection(store);
            }
            case Data.ACTION_SAVE_IDENTITY -> {
                saveIdentity(store, data);
                applyMovementMode(store, trim(data.moveMode));
                refreshInspection(store);
            }
            case Data.ACTION_QUICKSTART_SAVE -> {
                ensureManaged(store);
                if (data.importModel != null && !data.importModel.isBlank()) importTemplate(store, data.importModel, false);
                applyQuickstart(store, data);
                markConfigured(store);
                applyMovementMode(store, trim(data.moveMode));
                refreshInspection(store);
                modal = "none";
            }
            case Data.ACTION_QUICKSTART_SKIP -> {
                ensureManaged(store);
                markConfigured(store);
                refreshInspection(store);
                modal = "none";
            }
            case Data.ACTION_CLOSE -> {
                Player player = store.getComponent(ref, Player.getComponentType());
                if (player != null) {
                    player.getPageManager().setPage(ref, store, Page.None);
                    return;
                }
            }
            default -> { }
        }
        rebuild();
    }


    private void saveComponent(@Nonnull Store<EntityStore> store, @Nonnull Data data) {
        if (selectedComp == null) return;
        ComponentType<EntityStore, ?> type = typeOf(store, selectedComp);
        if (type == null) return;
        String err = ComponentFields.applyRaw(store, npcRef, type, data.raw == null ? "" : data.raw);
        note(playerRef, err == null ? Message.raw("Updated " + selectedComp + ".") : Message.raw("Could not update " + selectedComp + ": " + err), err == null ? NotificationStyle.Success : NotificationStyle.Danger);
        refreshInspection(store);
    }

    private static final java.util.Set<String> PROTECTED_COMPONENTS = java.util.Set.of(
        "NPCEntity", "ModelComponent", "TransformComponent", "UUIDComponent", "NetworkId");

    private void removeComponent(@Nonnull Store<EntityStore> store, @Nonnull String name) {
        if (PROTECTED_COMPONENTS.contains(name)) {
            note(playerRef, Message.raw(name + " is required and can't be removed."), NotificationStyle.Warning);
            return;
        }
        ComponentType<EntityStore, ?> type = typeOf(store, name);
        if (type == null) return;
        String err = ComponentFields.remove(store, npcRef, type);
        if (err == null) {
            selectedComp = null;
            note(playerRef, Message.raw("Removed " + name + "."), NotificationStyle.Warning);
        } else {
            note(playerRef, Message.raw("Could not remove " + name + ": " + err), NotificationStyle.Danger);
        }
        refreshInspection(store);
    }

    @Nullable
    private ComponentType<EntityStore, ?> typeOf(@Nonnull Store<EntityStore> store, @Nonnull String name) {
        if (!npcRef.isValid()) return null;
        Archetype<EntityStore> arch = store.getArchetype(npcRef);
        for (int i = arch.getMinIndex(); i < arch.length(); i++) {
            ComponentType<EntityStore, ?> ct = arch.get(i);
            if (ct != null && ct.getTypeClass().getSimpleName().equals(name)) return ct;
        }
        return null;
    }


    private void assignProfile(@Nonnull Store<EntityStore> store, @Nonnull String profileId) {
        if (!npcRef.isValid()) return;
        InteractionProfile profile = InteractiveCharactersPlugin.getInstance().data().profile(profileId);
        this.npcRef = CharacterMarkerComponent.assign(store, npcRef, profileId,
            profile != null ? profile.nameplate() : null);
        note(playerRef, Message.raw("Assigned profile '" + profileId + "'."), NotificationStyle.Default);
    }

    private void clearProfile(@Nonnull Store<EntityStore> store) {
        if (!npcRef.isValid()) return;
        CharacterMarkerComponent.clear(store, npcRef);
        note(playerRef, Message.raw("Cleared this NPC's interaction."), NotificationStyle.Default);
    }


    private void saveIdentity(@Nonnull Store<EntityStore> store, @Nonnull Data data) {
        if (!npcRef.isValid()) return;
        String defaultAnim = (data.defaultAnim == null) ? "" : data.defaultAnim.trim();
        if (!defaultAnim.isEmpty()) {
            ensureManaged(store);
            if (!npcRef.isValid()) return;
        }
        ComponentType<EntityStore, NPCEntity> npcType = NPCEntity.getComponentType();
        NPCEntity npc = (npcType == null) ? null : store.getComponent(npcRef, npcType);

        nameplateOn = data.nameOn;
        Float typed = parseScale(data.scale);
        if (typed != null) identScale = typed;

        EntityScaleComponent scaleComp = store.getComponent(npcRef, EntityScaleComponent.getComponentType());
        if (scaleComp != null) {
            scaleComp.setScale(identScale);
        } else {
            store.putComponent(npcRef, EntityScaleComponent.getComponentType(), new EntityScaleComponent(identScale));
        }

        if (selectedModel != null && !selectedModel.isBlank() && !selectedModel.startsWith("(")) {
            try {
                NPCEntity.setAppearance(npcRef, selectedModel, store);
            } catch (Exception e) {
                note(playerRef, Message.raw("Model '" + selectedModel + "' not found."), NotificationStyle.Warning);
            }
        }

        String nameplate = (data.nameplate == null) ? "" : data.nameplate.trim();
        if (nameplateOn) {
            store.ensureAndGetComponent(npcRef, Nameplate.getComponentType()).setText(nameplate);
        } else {
            store.removeComponentIfExists(npcRef, Nameplate.getComponentType());
        }
        CharacterMarkerComponent marker = store.getComponent(npcRef, CharacterMarkerComponent.getComponentType());
        if (marker != null) {
            marker.setNamePlate(nameplateOn ? nameplate : "");
            String prevDefault = marker.getDefaultAnimation();
            marker.setDefaultAnimation(defaultAnim);
            if (!defaultAnim.equals(prevDefault)) {
                new IcContext(playerRef, npcRef, store,
                    InteractiveCharactersPlugin.getInstance().flags(),
                    InteractiveCharactersPlugin.getInstance().data()).clearAnimation("Status");
            }
        }

        interactableOn = data.interactable;
        if (interactableOn) store.ensureAndGetComponent(npcRef, Interactable.getComponentType());
        else store.removeComponentIfExists(npcRef, Interactable.getComponentType());
        invulnerableOn = data.invulnerable;
        if (invulnerableOn) store.ensureAndGetComponent(npcRef, Invulnerable.getComponentType());
        else store.removeComponentIfExists(npcRef, Invulnerable.getComponentType());

        if (npc != null) npc.markNeedsSave();
        note(playerRef, Message.raw("Identity updated."), NotificationStyle.Success);
    }

    private void applyQuickstart(@Nonnull Store<EntityStore> store, @Nonnull Data data) {
        if (!npcRef.isValid()) return;
        String nameplate = trim(data.nameplate);
        if (!nameplate.isEmpty()) {
            store.ensureAndGetComponent(npcRef, Nameplate.getComponentType()).setText(nameplate);
            nameplateOn = true;
        }
        CharacterMarkerComponent marker = store.getComponent(npcRef, CharacterMarkerComponent.getComponentType());
        if (marker != null) marker.setNamePlate(nameplate);
        interactableOn = data.interactable;
        if (interactableOn) store.ensureAndGetComponent(npcRef, Interactable.getComponentType());
        else store.removeComponentIfExists(npcRef, Interactable.getComponentType());
        invulnerableOn = data.invulnerable;
        if (invulnerableOn) store.ensureAndGetComponent(npcRef, Invulnerable.getComponentType());
        else store.removeComponentIfExists(npcRef, Invulnerable.getComponentType());
        NPCEntity npc = store.getComponent(npcRef, NPCEntity.getComponentType());
        if (npc != null) npc.markNeedsSave();
    }

    private void markConfigured(@Nonnull Store<EntityStore> store) {
        if (!npcRef.isValid()) return;
        CharacterMarkerComponent marker = store.getComponent(npcRef, CharacterMarkerComponent.getComponentType());
        if (marker != null) {
            marker.setConfigured(true);
            NPCEntity npc = store.getComponent(npcRef, NPCEntity.getComponentType());
            if (npc != null) npc.markNeedsSave();
        }
    }


    private void refreshInspection(@Nonnull Store<EntityStore> store) {
        if (npcRef.isValid()) this.inspection = NpcInspection.of(store, npcRef);
    }

    @Nonnull
    private static String shorten(@Nonnull String id) {
        return id.length() > 13 ? id.substring(0, 13) + "..." : id;
    }

    @Nonnull
    private static String slug(@Nonnull String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toLowerCase().toCharArray()) {
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) b.append(c);
            else if (b.length() > 0 && b.charAt(b.length() - 1) != '_') b.append('_');
        }
        while (b.length() > 0 && b.charAt(b.length() - 1) == '_') b.deleteCharAt(b.length() - 1);
        return b.toString();
    }

    public static final class Data {
        static final String KEY_ACTION = "Action";
        static final String KEY_TAB = "Tab";
        static final String KEY_COMP = "Comp";
        static final String KEY_ADD_COMP = "@AddComp";
        static final String KEY_RAW = "@Raw";
        static final String KEY_INT_TYPE = "IntType";
        static final String KEY_PROX_RANGE = "@ProxRange";
        static final String KEY_PROX_COOLDOWN = "@ProxCooldown";
        static final String KEY_LOOP_INTERVAL = "@LoopInterval";
        static final String KEY_NEW_TRIG_NAME = "@NewTrigName";
        static final String KEY_NEW_TRIG_TYPE = "@NewTrigType";
        static final String KEY_TRIG_NAME = "@TrigName";
        static final String KEY_RULE_IDX = "RuleIdx";
        static final String KEY_RA_TAB = "RaTab";
        static final String KEY_RA_TYPE = "RaType";
        static final String KEY_RA_SEARCH = "@RaSearch";
        static final String KEY_R_SCOPE = "@RScope";
        static final String KEY_R_NAME = "@RName";
        static final String KEY_R_OP = "@ROp";
        static final String KEY_R_COMPARE = "@RCompare";
        static final String KEY_R_ITEM = "@RItem";
        static final String KEY_R_COUNT = "@RCount";
        static final String KEY_R_PERM = "@RPerm";
        static final String KEY_R_CHANCE = "@RChance";
        static final String KEY_RULE_VAL1 = "@RVal1";
        static final String KEY_RULE_VAL2 = "@RVal2";
        static final String KEY_MOD_PICK = "@MPickSel";
        static final String KEY_NA_TAB = "NaTab";
        static final String KEY_NA_TYPE = "NaType";
        static final String KEY_NA_SEARCH = "@NaSearch";
        static final String KEY_NA_NAME = "@NaName";
        static final String KEY_TA_TAB = "TaTab";
        static final String KEY_TA_TYPE = "TaType";
        static final String KEY_TA_SEARCH = "@TaSearch";
        static final String KEY_TA_NAME = "@TaName";
        static final String KEY_NODE_SEL = "NodeSel";
        static final String KEY_MENU_NODE = "MenuNode";
        static final String KEY_GROUP_NAME = "GroupName";
        static final String KEY_GROUP_RENAME = "@GroupRename";
        static final String KEY_RENAME = "@Rename";
        static final String KEY_MENU_FOLDER = "@MenuFolder";
        static final String KEY_NEW_GROUP = "@NewGroup";
        static final String KEY_FOLDER = "Folder";
        static final String KEY_NEW_NODE = "@NewNode";
        static final String KEY_NODE_TYPE = "@NodeType";
        static final String KEY_NODE_SPEAKER = "@NodeSpeaker";
        static final String KEY_NODE_TEXT = "@NodeText";
        static final String KEY_DLG_NEXT = "@DlgNext";
        static final String KEY_CHOICE_LABEL = "@CL";
        static final String KEY_CHOICE_NEXT = "@CN";
        static final String KEY_CUST_NEXT = "@CustNext";
        static final String KEY_IMPORT_MODEL = "@ImportModel";
        static final String KEY_EXPORT_NAME = "@ExportName";
        static final String KEY_MERGE = "@Merge";
        static final String KEY_ASSIGN = "Assign";
        static final String KEY_SEARCH = "@Search";
        static final String KEY_NODE_SEARCH = "@NodeSearch";
        static final String KEY_DD_ID = "DdId";
        static final String KEY_DD_SEARCH = "@DdSearch";
        static final String KEY_NAMEPLATE = "@Nameplate";
        static final String KEY_MODEL = "Model";
        static final String KEY_MODEL_SEARCH = "@ModelSearch";
        static final String KEY_SCALE = "@Scale";
        static final String KEY_SCALE_F = "@ScaleF";
        static final String KEY_NAME_ON = "@NameOn";
        static final String KEY_DEFAULT_ANIM = "@DefaultAnim";
        static final String KEY_MOVE_MODE = "@MoveMode";
        static final String KEY_INTERACTABLE = "@Interactable";
        static final String KEY_INVULNERABLE = "@Invuln";
        static final String KEY_SECTION = "Section";
        static final String KEY_HELD_SLOT = "@HeldSlot";
        static final String ACTION_TAB = "tab";
        static final String ACTION_SEARCH = "search";
        static final String ACTION_NODE_SEARCH = "nodesearch";
        static final String ACTION_DD_SEARCH = "ddsearch";
        static final String ACTION_MOD_PICK = "modpick";
        static final String ACTION_MOD_SEARCH = "modsearch";
        static final String ACTION_MODEL_SEARCH = "modelsearch";
        static final String ACTION_OPEN_INV = "openinv";
        static final String ACTION_SET_HELD = "setheld";
        static final String ACTION_FLYOUT_SHOW = "flyoutshow";
        static final String ACTION_FLYOUT_HIDE = "flyouthide";
        static final String ACTION_SCALE_SLIDER = "scaleslider";
        static final String ACTION_SCALE_INPUT = "scaleinput";
        static final String ACTION_NAMEPLATE_TOGGLE = "nametoggle";
        static final String ACTION_APPLY_MOVE_MODE = "applymovemode";
        static final String ACTION_SAVE_COMP = "savecomp";
        static final String ACTION_ADD_COMP = "addcomp";
        static final String ACTION_REMOVE_COMP = "removecomp";
        static final String ACTION_INT_EDIT = "intedit";
        static final String ACTION_INT_HOME = "inthome";
        static final String ACTION_ADD_TRIGGER = "addtrigger";
        static final String ACTION_DELETE_TRIGGER = "deltrigger";
        static final String ACTION_SAVE_TRIGGER = "savetrigger";
        static final String ACTION_TRIG_SETTINGS = "trigsettings";
        static final String ACTION_NEW_RULE = "newrule";
        static final String ACTION_EDIT_RULE = "editrule";
        static final String ACTION_RULE_TAB = "ruletab";
        static final String ACTION_RULE_SELECT = "rulesel";
        static final String ACTION_RULE_SEARCH = "rulesearch";
        static final String ACTION_COMMIT_RULE = "commitrule";
        static final String ACTION_DELETE_RULE = "delrule";
        static final String ACTION_TRIG_ADD_OPEN = "taopen";
        static final String ACTION_TRIG_ADD_TAB = "tatab";
        static final String ACTION_TRIG_ADD_SELECT = "tasel";
        static final String ACTION_TRIG_ADD_SEARCH = "tasearch";
        static final String ACTION_TRIG_ADD_CREATE = "tacreate";
        static final String ACTION_NODE_ADD_OPEN = "naopen";
        static final String ACTION_NODE_ADD_TAB = "natab";
        static final String ACTION_NODE_ADD_SELECT = "nasel";
        static final String ACTION_NODE_ADD_SEARCH = "nasearch";
        static final String ACTION_NODE_ADD_CREATE = "nacreate";
        static final String ACTION_ADD_NODE = "addnode";
        static final String ACTION_NODE_TYPE = "nodetype";
        static final String ACTION_SAVE_NODE = "savenode";
        static final String ACTION_DELETE_NODE = "deletenode";
        static final String ACTION_SET_START = "setstart";
        static final String ACTION_DUP_NODE = "dupnode";
        static final String ACTION_NODE_MENU = "nodemenu";
        static final String ACTION_GROUP_MENU = "groupmenu";
        static final String ACTION_RENAME_GROUP = "renamegroup";
        static final String ACTION_DELETE_GROUP = "deletegroup";
        static final String ACTION_MENU_CLOSE = "menuclose";
        static final String ACTION_RENAME_NODE = "renamenode";
        static final String ACTION_MOVE_FOLDER = "movefolder";
        static final String ACTION_ADD_GROUP = "addgroup";
        static final String ACTION_TOGGLE_FOLDER = "togglefolder";
        static final String ACTION_OPEN_EXPORT = "openexport";
        static final String ACTION_OPEN_IMPORT = "openimport";
        static final String ACTION_CLOSE_MODAL = "closemodal";
        static final String ACTION_EXPORT = "exporttemplate";
        static final String ACTION_IMPORT = "importtemplate";
        static final String ACTION_SAVE_IDENTITY = "saveidentity";
        static final String ACTION_QUICKSTART_SAVE = "qssave";
        static final String ACTION_QUICKSTART_SKIP = "qsskip";
        static final String ACTION_UNASSIGN = "unassign";
        static final String ACTION_CLOSE = "close";

        public static final BuilderCodec<Data> CODEC = buildCodec();

        private static BuilderCodec<Data> buildCodec() {
            var b = BuilderCodec.<Data>builder(Data.class, Data::new)
            .append(new KeyedCodec<>(KEY_ACTION, Codec.STRING), (d, v) -> d.action = v, d -> d.action).add()
            .append(new KeyedCodec<>(KEY_TAB, Codec.STRING), (d, v) -> d.tab = v, d -> d.tab).add()
            .append(new KeyedCodec<>(KEY_COMP, Codec.STRING), (d, v) -> d.comp = v, d -> d.comp).add()
            .append(new KeyedCodec<>(KEY_ADD_COMP, Codec.STRING), (d, v) -> d.addComp = v, d -> d.addComp).add()
            .append(new KeyedCodec<>(KEY_RAW, Codec.STRING), (d, v) -> d.raw = v, d -> d.raw).add()
            .append(new KeyedCodec<>(KEY_INT_TYPE, Codec.STRING), (d, v) -> d.intType = v, d -> d.intType).add()
            .append(new KeyedCodec<>(KEY_PROX_RANGE, Codec.STRING), (d, v) -> d.proxRange = v, d -> d.proxRange).add()
            .append(new KeyedCodec<>(KEY_PROX_COOLDOWN, Codec.STRING), (d, v) -> d.proxCooldown = v, d -> d.proxCooldown).add()
            .append(new KeyedCodec<>(KEY_LOOP_INTERVAL, Codec.STRING), (d, v) -> d.loopInterval = v, d -> d.loopInterval).add()
            .append(new KeyedCodec<>(KEY_NEW_TRIG_NAME, Codec.STRING), (d, v) -> d.newTrigName = v, d -> d.newTrigName).add()
            .append(new KeyedCodec<>(KEY_NEW_TRIG_TYPE, Codec.STRING), (d, v) -> d.newTrigType = v, d -> d.newTrigType).add()
            .append(new KeyedCodec<>(KEY_TRIG_NAME, Codec.STRING), (d, v) -> d.trigName = v, d -> d.trigName).add()
            .append(new KeyedCodec<>(KEY_RULE_IDX, Codec.STRING), (d, v) -> d.ruleIdx = v, d -> d.ruleIdx).add()
            .append(new KeyedCodec<>(KEY_RA_TAB, Codec.STRING), (d, v) -> d.raTab = v, d -> d.raTab).add()
            .append(new KeyedCodec<>(KEY_RA_TYPE, Codec.STRING), (d, v) -> d.raType = v, d -> d.raType).add()
            .append(new KeyedCodec<>(KEY_RA_SEARCH, Codec.STRING), (d, v) -> d.raSearch = v, d -> d.raSearch).add()
            .append(new KeyedCodec<>(KEY_R_SCOPE, Codec.STRING), (d, v) -> d.rScope = v, d -> d.rScope).add()
            .append(new KeyedCodec<>(KEY_R_NAME, Codec.STRING), (d, v) -> d.rName = v, d -> d.rName).add()
            .append(new KeyedCodec<>(KEY_R_OP, Codec.STRING), (d, v) -> d.rOp = v, d -> d.rOp).add()
            .append(new KeyedCodec<>(KEY_R_COMPARE, Codec.STRING), (d, v) -> d.rCompare = v, d -> d.rCompare).add()
            .append(new KeyedCodec<>(KEY_R_ITEM, Codec.STRING), (d, v) -> d.rItem = v, d -> d.rItem).add()
            .append(new KeyedCodec<>(KEY_R_COUNT, Codec.STRING), (d, v) -> d.rCount = v, d -> d.rCount).add()
            .append(new KeyedCodec<>(KEY_R_PERM, Codec.STRING), (d, v) -> d.rPerm = v, d -> d.rPerm).add()
            .append(new KeyedCodec<>(KEY_R_CHANCE, Codec.STRING), (d, v) -> d.rChance = v, d -> d.rChance).add()
            .append(new KeyedCodec<>(KEY_RULE_VAL1, Codec.STRING), (d, v) -> d.ruleVal1 = v, d -> d.ruleVal1).add()
            .append(new KeyedCodec<>(KEY_RULE_VAL2, Codec.STRING), (d, v) -> d.ruleVal2 = v, d -> d.ruleVal2).add()
            .append(new KeyedCodec<>(KEY_NA_TAB, Codec.STRING), (d, v) -> d.naTab = v, d -> d.naTab).add()
            .append(new KeyedCodec<>(KEY_NA_TYPE, Codec.STRING), (d, v) -> d.naType = v, d -> d.naType).add()
            .append(new KeyedCodec<>(KEY_NA_SEARCH, Codec.STRING), (d, v) -> d.naSearch = v, d -> d.naSearch).add()
            .append(new KeyedCodec<>(KEY_NA_NAME, Codec.STRING), (d, v) -> d.naName = v, d -> d.naName).add()
            .append(new KeyedCodec<>(KEY_TA_TAB, Codec.STRING), (d, v) -> d.taTab = v, d -> d.taTab).add()
            .append(new KeyedCodec<>(KEY_TA_TYPE, Codec.STRING), (d, v) -> d.taType = v, d -> d.taType).add()
            .append(new KeyedCodec<>(KEY_TA_SEARCH, Codec.STRING), (d, v) -> d.taSearch = v, d -> d.taSearch).add()
            .append(new KeyedCodec<>(KEY_TA_NAME, Codec.STRING), (d, v) -> d.taName = v, d -> d.taName).add()
            .append(new KeyedCodec<>(KEY_NODE_SEL, Codec.STRING), (d, v) -> d.nodeSel = v, d -> d.nodeSel).add()
            .append(new KeyedCodec<>(KEY_MENU_NODE, Codec.STRING), (d, v) -> d.menuNode = v, d -> d.menuNode).add()
            .append(new KeyedCodec<>(KEY_RENAME, Codec.STRING), (d, v) -> d.rename = v, d -> d.rename).add()
            .append(new KeyedCodec<>(KEY_MENU_FOLDER, Codec.STRING), (d, v) -> d.menuFolder = v, d -> d.menuFolder).add()
            .append(new KeyedCodec<>(KEY_NEW_GROUP, Codec.STRING), (d, v) -> d.newGroup = v, d -> d.newGroup).add()
            .append(new KeyedCodec<>(KEY_GROUP_NAME, Codec.STRING), (d, v) -> d.groupName = v, d -> d.groupName).add()
            .append(new KeyedCodec<>(KEY_GROUP_RENAME, Codec.STRING), (d, v) -> d.groupRename = v, d -> d.groupRename).add()
            .append(new KeyedCodec<>(KEY_FOLDER, Codec.STRING), (d, v) -> d.folder = v, d -> d.folder).add()
            .append(new KeyedCodec<>(KEY_NEW_NODE, Codec.STRING), (d, v) -> d.newNode = v, d -> d.newNode).add()
            .append(new KeyedCodec<>(KEY_NODE_TYPE, Codec.STRING), (d, v) -> d.nodeType = v, d -> d.nodeType).add()
            .append(new KeyedCodec<>(KEY_NODE_SPEAKER, Codec.STRING), (d, v) -> d.nodeSpeaker = v, d -> d.nodeSpeaker).add()
            .append(new KeyedCodec<>(KEY_NODE_TEXT, Codec.STRING), (d, v) -> d.nodeText = v, d -> d.nodeText).add()
            .append(new KeyedCodec<>(KEY_DLG_NEXT, Codec.STRING), (d, v) -> d.dlgNext = v, d -> d.dlgNext).add()
            .append(new KeyedCodec<>(KEY_CHOICE_LABEL + "0", Codec.STRING), (d, v) -> d.choiceLabel[0] = v, d -> d.choiceLabel[0]).add()
            .append(new KeyedCodec<>(KEY_CHOICE_LABEL + "1", Codec.STRING), (d, v) -> d.choiceLabel[1] = v, d -> d.choiceLabel[1]).add()
            .append(new KeyedCodec<>(KEY_CHOICE_LABEL + "2", Codec.STRING), (d, v) -> d.choiceLabel[2] = v, d -> d.choiceLabel[2]).add()
            .append(new KeyedCodec<>(KEY_CHOICE_LABEL + "3", Codec.STRING), (d, v) -> d.choiceLabel[3] = v, d -> d.choiceLabel[3]).add()
            .append(new KeyedCodec<>(KEY_CHOICE_NEXT + "0", Codec.STRING), (d, v) -> d.choiceNext[0] = v, d -> d.choiceNext[0]).add()
            .append(new KeyedCodec<>(KEY_CHOICE_NEXT + "1", Codec.STRING), (d, v) -> d.choiceNext[1] = v, d -> d.choiceNext[1]).add()
            .append(new KeyedCodec<>(KEY_CHOICE_NEXT + "2", Codec.STRING), (d, v) -> d.choiceNext[2] = v, d -> d.choiceNext[2]).add()
            .append(new KeyedCodec<>(KEY_CHOICE_NEXT + "3", Codec.STRING), (d, v) -> d.choiceNext[3] = v, d -> d.choiceNext[3]).add()
            .append(new KeyedCodec<>(KEY_CUST_NEXT, Codec.STRING), (d, v) -> d.customNext = v, d -> d.customNext).add()
            .append(new KeyedCodec<>(KEY_IMPORT_MODEL, Codec.STRING), (d, v) -> d.importModel = v, d -> d.importModel).add()
            .append(new KeyedCodec<>(KEY_EXPORT_NAME, Codec.STRING), (d, v) -> d.exportName = v, d -> d.exportName).add()
            .append(new KeyedCodec<>(KEY_MERGE, Codec.BOOLEAN), (d, v) -> d.merge = v, d -> d.merge).add()
            .append(new KeyedCodec<>(KEY_ASSIGN, Codec.STRING), (d, v) -> d.assign = v, d -> d.assign).add()
            .append(new KeyedCodec<>(KEY_SEARCH, Codec.STRING), (d, v) -> d.search = v, d -> d.search).add()
            .append(new KeyedCodec<>(KEY_NODE_SEARCH, Codec.STRING), (d, v) -> d.nodeSearch = v, d -> d.nodeSearch).add()
            .append(new KeyedCodec<>(KEY_DD_ID, Codec.STRING), (d, v) -> d.ddId = v, d -> d.ddId).add()
            .append(new KeyedCodec<>(KEY_DD_SEARCH, Codec.STRING), (d, v) -> d.ddSearch = v, d -> d.ddSearch).add()
            .append(new KeyedCodec<>(KEY_NAMEPLATE, Codec.STRING), (d, v) -> d.nameplate = v, d -> d.nameplate).add()
            .append(new KeyedCodec<>(KEY_MODEL, Codec.STRING), (d, v) -> d.model = v, d -> d.model).add()
            .append(new KeyedCodec<>(KEY_MODEL_SEARCH, Codec.STRING), (d, v) -> d.modelSearch = v, d -> d.modelSearch).add()
            .append(new KeyedCodec<>(KEY_SCALE, Codec.STRING), (d, v) -> d.scale = v, d -> d.scale).add()
            .append(new KeyedCodec<>(KEY_SCALE_F, Codec.FLOAT), (d, v) -> d.scaleF = v, d -> d.scaleF).add()
            .append(new KeyedCodec<>(KEY_NAME_ON, Codec.BOOLEAN), (d, v) -> d.nameOn = v, d -> d.nameOn).add()
            .append(new KeyedCodec<>(KEY_DEFAULT_ANIM, Codec.STRING), (d, v) -> d.defaultAnim = v, d -> d.defaultAnim).add()
            .append(new KeyedCodec<>(KEY_MOVE_MODE, Codec.STRING), (d, v) -> d.moveMode = v, d -> d.moveMode).add()
            .append(new KeyedCodec<>(KEY_INTERACTABLE, Codec.BOOLEAN), (d, v) -> d.interactable = v, d -> d.interactable).add()
            .append(new KeyedCodec<>(KEY_INVULNERABLE, Codec.BOOLEAN), (d, v) -> d.invulnerable = v, d -> d.invulnerable).add()
            .append(new KeyedCodec<>(KEY_SECTION, Codec.STRING), (d, v) -> d.section = v, d -> d.section).add()
            .append(new KeyedCodec<>(KEY_HELD_SLOT, Codec.STRING), (d, v) -> d.heldSlot = v, d -> d.heldSlot).add();

            for (NodeModule m : ModuleRegistry.all()) {
                for (ModuleField f : m.fields()) {
                    if (f.type == ModuleField.Type.ROWS) continue;
                    String mapKey = m.type() + "." + f.key;
                    b = b.append(new KeyedCodec<>(modWireKey(m.type(), f.key), Codec.STRING),
                        (d, v) -> d.modFields.put(mapKey, v), d -> d.modFields.get(mapKey)).add();
                    if (f.type == ModuleField.Type.PICKER) {
                        String customKey = mapKey + ".custom";
                        b = b.append(new KeyedCodec<>(modWireKey(m.type(), f.key) + "C", Codec.STRING),
                            (d, v) -> d.modFields.put(customKey, v), d -> d.modFields.get(customKey)).add();
                    }
                }
            }
            for (int i = 0; i < MAX_ITEMS; i++) {
                final int idx = i;
                b = b.append(new KeyedCodec<>("@MRItem" + i, Codec.STRING), (d, v) -> d.modRowItem[idx] = v, d -> d.modRowItem[idx]).add();
                b = b.append(new KeyedCodec<>("@MRCount" + i, Codec.STRING), (d, v) -> d.modRowCount[idx] = v, d -> d.modRowCount[idx]).add();
            }
            b = b.append(new KeyedCodec<>("@MNxt", Codec.STRING), (d, v) -> d.modNext = v, d -> d.modNext).add();
            b = b.append(new KeyedCodec<>("@MIfT", Codec.STRING), (d, v) -> d.modIfTrue = v, d -> d.modIfTrue).add();
            b = b.append(new KeyedCodec<>("@MIfF", Codec.STRING), (d, v) -> d.modIfFalse = v, d -> d.modIfFalse).add();
            for (int i = 0; i < MAX_COMBO; i++) {
                final int idx = i;
                b = b.append(new KeyedCodec<>("@MMem" + i, Codec.STRING), (d, v) -> d.modMember[idx] = v, d -> d.modMember[idx]).add();
            }
            b = b.append(new KeyedCodec<>(KEY_MOD_PICK, Codec.STRING), (d, v) -> d.modPickVal = v, d -> d.modPickVal).add();
            return b.build();
        }

        static String modWireKey(@Nonnull String type, @Nonnull String field) {
            return "@MF" + cap(type) + cap(field);
        }

        public final Map<String, String> modFields = new LinkedHashMap<>();
        public final String[] modRowItem = new String[MAX_ITEMS];
        public final String[] modRowCount = new String[MAX_ITEMS];
        public String modNext;
        public String modIfTrue;
        public String modIfFalse;
        public final String[] modMember = new String[MAX_COMBO];
        public String modPickVal;

        public String action;
        public String tab;
        public String comp;
        public String addComp;
        public String raw;
        public String intType;
        public String proxRange;
        public String proxCooldown;
        public String loopInterval;
        public String newTrigName;
        public String newTrigType;
        public String trigName;
        public String ruleIdx;
        public String raTab;
        public String raType;
        public String raSearch;
        public String rScope;
        public String rName;
        public String rOp;
        public String rCompare;
        public String rItem;
        public String rCount;
        public String rPerm;
        public String rChance;
        public String ruleVal1;
        public String ruleVal2;
        public String naTab;
        public String naType;
        public String naSearch;
        public String naName;
        public String taTab;
        public String taType;
        public String taSearch;
        public String taName;
        public String nodeSel;
        public String menuNode;
        public String rename;
        public String menuFolder;
        public String newGroup;
        public String groupName;
        public String groupRename;
        public String folder;
        public String newNode;
        public String nodeType;
        public String nodeSpeaker;
        public String nodeText;
        public String dlgNext;
        public final String[] choiceLabel = new String[MAX_CHOICES];
        public final String[] choiceNext = new String[MAX_CHOICES];
        public String customNext;
        public String importModel;
        public String exportName;
        public boolean merge;
        public String assign;
        public String search;
        public String nodeSearch;
        public String ddId;
        public String ddSearch;
        public String nameplate;
        public String model;
        public String modelSearch;
        public String scale;
        public float scaleF;
        public boolean nameOn;
        public boolean interactable;
        public boolean invulnerable;
        public String defaultAnim;
        public String moveMode;
        public String section;
        public String heldSlot;
    }

    private void note(@Nonnull PlayerRef pr, @Nonnull Message msg, @Nonnull NotificationStyle style) {
        if (closed) return;
        queueToast(msg, style);
        UICommandBuilder ui = new UICommandBuilder();
        renderToasts(ui);
        sendUpdate(ui, false);
    }

    private void queueToast(@Nonnull Message msg, @Nonnull NotificationStyle style) {
        toasts.add(0, new Toast(msg, style, ++toastGen));
        while (toasts.size() > MAX_TOASTS) toasts.remove(toasts.size() - 1);
        int gen = toastGen;
        World w = this.pageWorld;
        if (w != null) {
            HytaleServer.SCHEDULED_EXECUTOR.schedule(() -> w.execute(() -> dismissToast(gen)), TOAST_MS, TimeUnit.MILLISECONDS);
        }
    }

    private void dismissToast(int gen) {
        if (!toasts.removeIf(t -> t.gen() == gen)) return;
        if (closed) return;
        try {
            UICommandBuilder ui = new UICommandBuilder();
            renderToasts(ui);
            sendUpdate(ui, false);
        } catch (RuntimeException ignored) {
        }
    }

    private void renderToasts(@Nonnull UICommandBuilder ui) {
        ui.set("#ToastLayer.Visible", !toasts.isEmpty());
        for (int i = 0; i < MAX_TOASTS; i++) {
            if (i < toasts.size()) {
                Toast t = toasts.get(i);
                ui.set("#Toast" + i + ".Visible", true);
                ui.set("#Toast" + i + "Text.TextSpans", t.msg().color(styleColor(t.style())));
            } else {
                ui.set("#Toast" + i + ".Visible", false);
            }
        }
    }

    private static Color styleColor(@Nonnull NotificationStyle style) {
        return switch (style) {
            case Success -> new Color(0x6FDC8C);
            case Warning -> new Color(0xF0C24B);
            case Danger -> new Color(0xFF6B6B);
            default -> new Color(0x9FD0FF);
        };
    }
}
