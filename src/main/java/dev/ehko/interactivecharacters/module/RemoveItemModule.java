package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

/** The remove-item node: take one or more items from the interacting player's inventory. */
public final class RemoveItemModule implements NodeModule {

    @Nonnull @Override public String type() { return "removeitem"; }
    @Nonnull @Override public String label() { return "Remove item"; }
    @Nonnull @Override public String color() { return "#D56B5B"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Red"; }
    @Nonnull @Override public String description() { return "Remove one or more items from the interacting player's inventory."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(ModuleField.rows("items", "Items to remove", List.of(
            ModuleField.text("item", "Item id", "e.g. Iron_Sword"),
            ModuleField.text("count", "Qty", "1"))));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        for (Map<String, Object> row : node.rows("items")) {
            String item = String.valueOf(row.getOrDefault("item", "")).trim();
            if (item.isEmpty()) continue;
            ctx.removeItem(item, Math.max(1, asInt(row.get("count"), 1)));
        }
        return node.next();
    }

    private static int asInt(@Nullable Object v, int def) {
        if (v instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (RuntimeException e) {
            return def;
        }
    }
}
