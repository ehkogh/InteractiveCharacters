package dev.ehko.interactivecharacters.runtime;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandManager;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import dev.ehko.interactivecharacters.model.Action;
import dev.ehko.interactivecharacters.model.DialogueTree;
import dev.ehko.interactivecharacters.model.Params;
import dev.ehko.interactivecharacters.ui.DialoguePage;

import javax.annotation.Nonnull;
import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

public final class Actions {

    @FunctionalInterface
    public interface Factory {
        Action build(@Nonnull Params params);
    }

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private static final Map<String, Factory> REGISTRY = new HashMap<>();

    static {
        register("message", p -> {
            String text = p.str("text", "");
            return ctx -> ctx.player().sendMessage(Message.raw(text));
        });

        register("run_command", p -> {
            String raw = p.str("command", p.str("cmd", ""));
            String cmd = raw.startsWith("/") ? raw.substring(1) : raw;
            return ctx -> {
                if (!cmd.isBlank()) CommandManager.get().handleCommand(ctx.player(), cmd);
            };
        });

        register("give_item", p -> {
            String item = p.str("item", "");
            int count = Math.max(1, p.i("count", 1));
            return ctx -> giveItem(ctx, item, count);
        });

        register("set_flag", p -> {
            String flag = p.str("flag", "");
            return ctx -> {
                if (!flag.isBlank()) ctx.flags().set(ctx.playerId(), flag);
            };
        });
        register("clear_flag", p -> {
            String flag = p.str("flag", "");
            return ctx -> {
                if (!flag.isBlank()) ctx.flags().clear(ctx.playerId(), flag);
            };
        });

        register("dialogue", p -> {
            String tree = p.str("tree", "");
            return ctx -> openDialogue(ctx, tree);
        });
        register("goto", p -> {
            String node = p.str("node", "");
            return ctx -> {
                DialogueControl d = ctx.dialogue();
                if (d != null && !node.isBlank()) d.goTo(node);
            };
        });
        register("end", p -> ctx -> {
            DialogueControl d = ctx.dialogue();
            if (d != null) d.end();
        });
    }

    public static void register(@Nonnull String type, @Nonnull Factory factory) {
        REGISTRY.put(type, factory);
    }

    @Nonnull
    public static Action build(@Nonnull Object spec) {
        Params p = new Params(spec);
        Factory f = REGISTRY.get(p.type());
        if (f == null) {
            LOGGER.at(Level.WARNING).log("Unknown action type '%s' - ignoring", p.type());
            return ctx -> { };
        }
        return f.build(p);
    }

    private static void openDialogue(@Nonnull IcContext ctx, @Nonnull String treeId) {
        DialogueTree tree = ctx.data().dialogue(treeId);
        if (tree == null) {
            LOGGER.at(Level.WARNING).log("dialogue action references unknown tree '%s'", treeId);
            ctx.player().sendMessage(Message.raw("(missing dialogue: " + treeId + ")").color(Color.YELLOW));
            return;
        }
        DialoguePage.open(ctx.player(), ctx.npc(), tree, ctx.flags(), ctx.data());
    }

    @SuppressWarnings("removal")
    private static void giveItem(@Nonnull IcContext ctx, @Nonnull String item, int count) {
        if (item.isBlank()) return;
        Ref<EntityStore> ref = ctx.player().getReference();
        if (ref == null || !ref.isValid()) return;
        Store<EntityStore> store = ref.getStore();
        if (store == null) return;
        Player player = store.getComponent(ref, Player.getComponentType());
        if (player == null) return;
        player.getInventory().getHotbar().addItemStack(new ItemStack(item, count));
    }

    private Actions() {
    }
}
