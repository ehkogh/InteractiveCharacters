package dev.ehko.interactivecharacters.ui;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

public final class IcGuidePage extends InteractiveCustomUIPage<IcGuidePage.Data> {

    private static final String UI = "InteractiveCharacters/Pages/IcGuide.ui";

    private static final String[][] TOPICS = {
        {"overview",  "Overview",      "GuideOverview.ui",  "0"},
        {"commands",  "Commands",      "GuideCommands.ui",  "0"},
        {"triggers",  "Triggers",      "GuideTriggers.ui",  "0"},
        {"nodes",     "Nodes",         "GuideNodes.ui",     "0"},
        {"assets",    "Assets",        "GuideAssets.ui",    "0"},
        {"variables", "Variables",     "GuideVariables.ui", "0"},
        {"movement",  "Movement",      "GuideMovement.ui",  "0"},
        {"appearance","Appearance",    "GuideAppearance.ui","0"},
        {"devapi",    "Developer API", "GuideDevApi.ui",    "4"},
    };

    private String selectedTopic = TOPICS[0][0];
    private final java.util.Set<Integer> expandedCode = new java.util.HashSet<>();

    public IcGuidePage(@Nonnull PlayerRef playerRef) {
        super(playerRef, CustomPageLifetime.CanDismiss, Data.buildCodec());
    }

    public static void open(@Nonnull PlayerRef player) {
        Ref<EntityStore> ref = player.getReference();
        if (ref == null || !ref.isValid()) return;
        Store<EntityStore> store = ref.getStore();
        if (store == null) return;
        Player component = store.getComponent(ref, Player.getComponentType());
        if (component == null) return;
        component.getPageManager().openCustomPage(ref, store, new IcGuidePage(player));
    }

    @Override
    public void build(@Nonnull Ref<EntityStore> ref,
                      @Nonnull UICommandBuilder ui,
                      @Nonnull UIEventBuilder events,
                      @Nonnull Store<EntityStore> store) {
        ui.append(UI);

        ui.clear("#TopicList");
        String selLabel = TOPICS[0][1];
        String selFile = TOPICS[0][2];
        int selCode = 0;
        for (int i = 0; i < TOPICS.length; i++) {
            String id = TOPICS[i][0];
            boolean sel = id.equals(selectedTopic);
            if (sel) { selLabel = TOPICS[i][1]; selFile = TOPICS[i][2]; selCode = parseCount(TOPICS[i][3]); }
            ui.appendInline("#TopicList",
                "Group { Anchor: (Height: 34, Bottom: 4); LayoutMode: Left; "
                    + "Button #Topic" + i + " { FlexWeight: 1; Style: ( Default: (Background: "
                    + (sel ? "#2C3E5C" : "#1A2536") + "), Hovered: (Background: #2C3E5C), Pressed: (Background: #141C29) ); "
                    + "Label { Anchor: (Full: 0); Style: (FontSize: 13, TextColor: " + (sel ? "#FFFFFF" : "#96A9BE")
                    + ", HorizontalAlignment: Center, VerticalAlignment: Center); Text: \"" + TOPICS[i][1] + "\"; } } }");
            bind(events, CustomUIEventBindingType.Activating, "#Topic" + i,
                EventData.of(Data.KEY_ACTION, Data.ACTION_SELECT).append(Data.KEY_TOPIC, id));
        }

        ui.set("#TopicTitle.Text", selLabel);
        ui.append("#TopicContent", "InteractiveCharacters/Pages/" + selFile);

        for (int i = 0; i < selCode; i++) {
            bind(events, CustomUIEventBindingType.Activating, "#TopicContent #Code" + i + " #ToggleCode",
                EventData.of(Data.KEY_ACTION, Data.ACTION_TOGGLE).append(Data.KEY_CODE, String.valueOf(i)));
            boolean open = expandedCode.contains(i);
            ui.set("#TopicContent #Code" + i + " #CodeContainer.Visible", open);
            ui.set("#TopicContent #Code" + i + " #ToggleCode.TextSpans", Message.raw(open ? "Hide code" : "Show code"));
        }
    }

    private static int parseCount(@Nonnull String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return 0; }
    }

    @Override
    public void handleDataEvent(@Nonnull Ref<EntityStore> ref,
                               @Nonnull Store<EntityStore> store,
                               @Nonnull Data data) {
        super.handleDataEvent(ref, store, data);
        if (Data.ACTION_SELECT.equals(data.action) && data.topic != null && !data.topic.isBlank()) {
            selectedTopic = data.topic;
            expandedCode.clear();
            rebuild();
        } else if (Data.ACTION_TOGGLE.equals(data.action) && data.code != null && !data.code.isBlank()) {
            toggleCode(data.code);
        }
    }

    private void toggleCode(@Nonnull String idxStr) {
        int idx;
        try { idx = Integer.parseInt(idxStr); } catch (NumberFormatException e) { return; }
        boolean open = !expandedCode.contains(idx);
        if (open) expandedCode.add(idx); else expandedCode.remove(idx);
        UICommandBuilder ui = new UICommandBuilder();
        ui.set("#TopicContent #Code" + idx + " #CodeContainer.Visible", open);
        ui.set("#TopicContent #Code" + idx + " #ToggleCode.TextSpans", Message.raw(open ? "Hide code" : "Show code"));
        sendUpdate(ui, false);
    }

    private static void bind(@Nonnull UIEventBuilder events, @Nonnull CustomUIEventBindingType type,
                             @Nonnull String selector, @Nonnull EventData data) {
        events.addEventBinding(type, selector, data, false);
    }

    public static final class Data {

        static final String KEY_ACTION = "Action";
        static final String KEY_TOPIC = "Topic";
        static final String KEY_CODE = "Code";
        static final String ACTION_SELECT = "select";
        static final String ACTION_TOGGLE = "toggle";

        public String action;
        public String topic;
        public String code;

        public Data() {
        }

        @Nonnull
        static BuilderCodec<Data> buildCodec() {
            return BuilderCodec.<Data>builder(Data.class, Data::new)
                .append(new KeyedCodec<>(KEY_ACTION, Codec.STRING), (d, v) -> d.action = v, d -> d.action).add()
                .append(new KeyedCodec<>(KEY_TOPIC, Codec.STRING), (d, v) -> d.topic = v, d -> d.topic).add()
                .append(new KeyedCodec<>(KEY_CODE, Codec.STRING), (d, v) -> d.code = v, d -> d.code).add()
                .build();
        }
    }
}
