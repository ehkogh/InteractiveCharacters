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
import dev.ehko.interactivecharacters.model.Node;
import dev.ehko.interactivecharacters.model.NodeGraph;
import dev.ehko.interactivecharacters.runtime.FlagStore;
import dev.ehko.interactivecharacters.runtime.IcContext;
import dev.ehko.interactivecharacters.runtime.NodeRuntime;
import dev.ehko.interactivecharacters.store.YamlStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class NodeDialoguePage extends InteractiveCustomUIPage<NodeDialoguePage.Data> {

    private static final String UI = "InteractiveCharacters/Pages/DialoguePage.ui";
    private static final int SLOTS = 6;
    private static final int REVEAL_STEP = 2;
    private static final long REVEAL_DELAY_MS = 28;

    private final PlayerRef player;
    @Nullable private final Ref<EntityStore> npc;
    private final NodeGraph graph;
    private final FlagStore flags;
    private final YamlStore data;
    private final World world;
    private Store<EntityStore> store;

    private String currentNode;
    @Nullable private String overrideNext;
    private String fullText = "";
    private volatile int revealed;
    private volatile boolean typing;
    private volatile boolean closed;
    @Nullable private volatile ScheduledFuture<?> revealFuture;

    private NodeDialoguePage(@Nonnull PlayerRef player, @Nullable Ref<EntityStore> npc, @Nonnull NodeGraph graph,
                             @Nonnull String startNode, @Nullable String overrideNext,
                             @Nonnull FlagStore flags, @Nonnull YamlStore data, @Nonnull World world,
                             @Nonnull Store<EntityStore> store) {
        super(player, CustomPageLifetime.CanDismiss, Data.CODEC);
        this.player = player;
        this.npc = npc;
        this.graph = graph;
        this.flags = flags;
        this.data = data;
        this.world = world;
        this.store = store;
        this.currentNode = startNode;
        this.overrideNext = overrideNext;
        computeNodeText();
    }

    @Nonnull
    private String expand(@Nonnull String s) {
        if (s.indexOf('%') < 0) return s;
        return new IcContext(player, npc, store, flags, data).expand(s);
    }

    public static void open(@Nonnull IcContext ctx, @Nonnull NodeGraph graph, @Nonnull String startNode,
                            @Nullable String overrideNext) {
        PlayerRef playerRef = ctx.player();
        Ref<EntityStore> ref = playerRef.getReference();
        if (ref == null || !ref.isValid()) return;
        Store<EntityStore> store = ref.getStore();
        if (store == null) return;
        Player component = store.getComponent(ref, Player.getComponentType());
        if (component == null) return;
        World world = ((EntityStore) store.getExternalData()).getWorld();

        NodeDialoguePage page = new NodeDialoguePage(playerRef, ctx.npc(), graph, startNode, overrideNext,
            ctx.flags(), ctx.data(), world, store);
        component.getPageManager().openCustomPage(ref, store, page);
        page.scheduleRevealIfTyping();
    }

    @Override
    public void build(@Nonnull Ref<EntityStore> ref,
                      @Nonnull UICommandBuilder ui,
                      @Nonnull UIEventBuilder events,
                      @Nonnull Store<EntityStore> store) {
        ui.append(UI);
        this.store = store;
        Node node = graph.node(currentNode);

        ui.set("#Speaker.Text", node != null ? expand(node.str("speaker")) : "");
        ui.set("#Body.Text", shownText());
        ui.set("#Hint.Visible", typing);

        events.addEventBinding(CustomUIEventBindingType.Activating, "#Overlay",
            EventData.of(Data.KEY_ACTION, Data.ACTION_ADVANCE));

        int slot = 0;
        if (!typing && node != null && overrideNext == null) {
            List<Map<String, Object>> choices = node.rows("choices");
            for (int i = 0; i < choices.size() && slot < SLOTS; i++) {
                String label = String.valueOf(choices.get(i).getOrDefault("label", "")).trim();
                if (label.isEmpty()) continue;
                String sel = "#Choice" + slot;
                ui.set(sel + ".Visible", true);
                ui.set(sel + ".Text", expand(label));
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
            if (overrideNext != null) {
                advanceTo(store, overrideNext);
                return;
            }
            Node node = graph.node(currentNode);
            List<Map<String, Object>> choices = node == null ? List.of() : node.rows("choices");
            boolean hasChoice = choices.stream().anyMatch(c -> !String.valueOf(c.getOrDefault("label", "")).trim().isEmpty());
            if (hasChoice) {
                rebuild();
                return;
            }
            advanceTo(store, node == null ? "" : node.str("next"));
            return;
        }

        if (typing) {
            skipTyping();
            return;
        }
        if (overrideNext != null) {
            advanceTo(store, overrideNext);
            return;
        }
        Node node = graph.node(currentNode);
        int i = parseInt(data.choice, -1);
        List<Map<String, Object>> choices = node == null ? List.of() : node.rows("choices");
        if (i >= 0 && i < choices.size()) {
            advanceTo(store, String.valueOf(choices.get(i).getOrDefault("next", "")));
        } else {
            rebuild();
        }
    }

    private void advanceTo(@Nonnull Store<EntityStore> store, @Nullable String nextId) {
        IcContext ctx = new IcContext(player, npc, store, flags, data);
        NodeRuntime.Next next = NodeRuntime.resolveToDialogue(ctx, graph, nextId, true);
        if (next.dialogue() == null) {
            endAndClose();
            return;
        }
        currentNode = next.dialogue().id;
        overrideNext = next.afterDialogue();
        enterNode();
    }


    private void computeNodeText() {
        Node node = graph.node(currentNode);
        this.fullText = (node == null) ? "" : expand(node.str("text"));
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
