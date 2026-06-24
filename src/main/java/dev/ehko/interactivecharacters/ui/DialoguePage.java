package dev.ehko.interactivecharacters.ui;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.HytaleServer;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import dev.ehko.interactivecharacters.model.DialogueChoice;
import dev.ehko.interactivecharacters.model.DialogueNode;
import dev.ehko.interactivecharacters.model.DialogueTree;
import dev.ehko.interactivecharacters.runtime.DialogueControl;
import dev.ehko.interactivecharacters.runtime.FlagStore;
import dev.ehko.interactivecharacters.runtime.IcContext;
import dev.ehko.interactivecharacters.store.YamlStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class DialoguePage extends InteractiveCustomUIPage<DialoguePage.Data> implements DialogueControl {

    private static final String UI = "InteractiveCharacters/Pages/DialoguePage.ui";
    private static final int SLOTS = 6;
    private static final int REVEAL_STEP = 2;
    private static final long REVEAL_DELAY_MS = 28;

    private final PlayerRef player;
    @Nullable private final Ref<EntityStore> npc;
    private final DialogueTree tree;
    private final FlagStore flags;
    private final YamlStore data;
    private final World world;

    private String currentNode;
    private String fullText = "";
    private volatile int revealed;
    private volatile boolean typing;
    private volatile boolean closed;
    private boolean navigated;
    @Nullable private volatile ScheduledFuture<?> revealFuture;

    public DialoguePage(@Nonnull PlayerRef player, @Nullable Ref<EntityStore> npc, @Nonnull DialogueTree tree,
                        @Nonnull FlagStore flags, @Nonnull YamlStore data, @Nonnull World world) {
        super(player, CustomPageLifetime.CanDismiss, Data.CODEC);
        this.player = player;
        this.npc = npc;
        this.tree = tree;
        this.flags = flags;
        this.data = data;
        this.world = world;
        this.currentNode = tree.start();
        computeNodeText();
    }

    public static void open(@Nonnull PlayerRef player, @Nullable Ref<EntityStore> npc, @Nonnull DialogueTree tree,
                            @Nonnull FlagStore flags, @Nonnull YamlStore data) {
        Ref<EntityStore> ref = player.getReference();
        if (ref == null || !ref.isValid()) return;
        Store<EntityStore> store = ref.getStore();
        if (store == null) return;
        Player component = store.getComponent(ref, Player.getComponentType());
        if (component == null) return;
        World world = ((EntityStore) store.getExternalData()).getWorld();

        DialoguePage page = new DialoguePage(player, npc, tree, flags, data, world);
        component.getPageManager().openCustomPage(ref, store, page);
        page.scheduleRevealIfTyping();
    }

    @Override
    public void build(@Nonnull Ref<EntityStore> ref,
                      @Nonnull UICommandBuilder ui,
                      @Nonnull UIEventBuilder events,
                      @Nonnull Store<EntityStore> store) {
        ui.append(UI);
        DialogueNode node = tree.node(currentNode);

        ui.set("#Speaker.Text", node != null ? node.speaker() : "");
        ui.set("#Body.Text", shownText());
        ui.set("#Hint.Visible", typing);

        events.addEventBinding(CustomUIEventBindingType.Activating, "#Overlay",
            EventData.of(Data.KEY_ACTION, Data.ACTION_ADVANCE));

        int slot = 0;
        if (!typing && node != null) {
            IcContext ctx = new IcContext(player, npc, store, flags, data);
            for (int i = 0; i < node.choices().size() && slot < SLOTS; i++) {
                DialogueChoice choice = node.choices().get(i);
                if (!choice.visible(ctx)) continue;
                String sel = "#Choice" + slot;
                ui.set(sel + ".Visible", true);
                ui.set(sel + ".Text", choice.text());
                events.addEventBinding(CustomUIEventBindingType.Activating, sel,
                    EventData.of(Data.KEY_CHOICE, String.valueOf(i)));
                slot++;
            }
        }
        for (; slot < SLOTS; slot++) {
            ui.set("#Choice" + slot + ".Visible", false);
        }
    }

    @Override
    public void handleDataEvent(@Nonnull Ref<EntityStore> ref,
                                @Nonnull Store<EntityStore> store,
                                @Nonnull Data data) {
        super.handleDataEvent(ref, store, data);

        if (Data.ACTION_ADVANCE.equals(data.action)) {
            if (typing) {
                skipTyping();
                return;
            }
            DialogueNode node = tree.node(currentNode);
            if (node == null || node.choices().isEmpty()) {
                endAndClose();
                return;
            }
            rebuild();
            return;
        }

        if (typing) {
            skipTyping();
            return;
        }
        DialogueNode node = tree.node(currentNode);
        int i = parseInt(data.choice, -1);
        if (node != null && i >= 0 && i < node.choices().size()) {
            IcContext ctx = new IcContext(player, npc, store, flags, this.data);
            ctx.setDialogue(this);
            for (var action : node.choices().get(i).actions()) {
                action.run(ctx);
            }
        }

        if (closed) {
            endAndClose();
        } else if (navigated) {
            navigated = false;
            enterNode();
        } else {
            rebuild();
        }
    }


    @Override
    public void goTo(@Nonnull String nodeId) {
        this.currentNode = nodeId;
        this.navigated = true;
    }

    @Override
    public void end() {
        this.closed = true;
    }


    private void computeNodeText() {
        DialogueNode node = tree.node(currentNode);
        this.fullText = (node == null) ? "" : String.join("\n\n", node.lines());
        this.revealed = 0;
        this.typing = !fullText.isEmpty();
    }

    private void scheduleRevealIfTyping() {
        cancelReveal();
        if (typing) {
            revealFuture = HytaleServer.SCHEDULED_EXECUTOR.scheduleWithFixedDelay(
                this::revealTick, REVEAL_DELAY_MS, REVEAL_DELAY_MS, TimeUnit.MILLISECONDS);
        }
    }

    private void revealTick() {
        if (closed || !typing) {
            cancelReveal();
            return;
        }
        revealed = Math.min(revealed + REVEAL_STEP, fullText.length());
        if (revealed >= fullText.length()) {
            cancelReveal();
            world.execute(this::completeTyping);
        } else {
            UICommandBuilder ui = new UICommandBuilder();
            ui.set("#Body.Text", shownText());
            sendUpdate(ui, false);
        }
    }

    private void completeTyping() {
        if (closed) return;
        typing = false;
        rebuild();
    }

    private void skipTyping() {
        cancelReveal();
        revealed = fullText.length();
        typing = false;
        rebuild();
    }

    private void enterNode() {
        computeNodeText();
        scheduleRevealIfTyping();
        rebuild();
    }

    private void endAndClose() {
        cancelReveal();
        closed = true;
        close();
    }

    private void cancelReveal() {
        ScheduledFuture<?> f = revealFuture;
        if (f != null) {
            f.cancel(false);
            revealFuture = null;
        }
    }

    @Override
    public void onDismiss(@Nonnull Ref<EntityStore> ref, @Nonnull Store<EntityStore> store) {
        closed = true;
        cancelReveal();
        super.onDismiss(ref, store);
    }

    @Nonnull
    private String shownText() {
        int n = Math.min(revealed, fullText.length());
        return fullText.substring(0, Math.max(0, n));
    }

    private static int parseInt(@Nullable String s, int def) {
        if (s == null) return def;
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static final class Data {
        static final String KEY_ACTION = "Action";
        static final String KEY_CHOICE = "Choice";
        static final String ACTION_ADVANCE = "advance";

        public static final BuilderCodec<Data> CODEC = BuilderCodec.<Data>builder(Data.class, Data::new)
            .append(new KeyedCodec<>(KEY_ACTION, Codec.STRING), (d, v) -> d.action = v, d -> d.action).add()
            .append(new KeyedCodec<>(KEY_CHOICE, Codec.STRING), (d, v) -> d.choice = v, d -> d.choice).add()
            .build();

        public String action;
        public String choice;
    }
}
