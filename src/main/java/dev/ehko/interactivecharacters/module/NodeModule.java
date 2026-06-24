package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/**
 * A self-describing node type: its tile (label/color/icon/description), its {@link ModuleField fields},
 * and its runtime behaviour. The whole point of the module system: one class declares everything, and
 * the editor renders + persists it generically (no bespoke .ui row, codec entry, or save case per type).
 *
 * <p>This is the public extension point for custom interaction nodes - the same interface the built-in
 * node types implement. Register one during your plugin's {@code setup()} and it appears in the NPC
 * editor's add-node picker, renders its fields, saves, and runs - exactly like a built-in:
 * <pre>{@code
 * public final class HealModule implements NodeModule {
 *     public String type()        { return "heal"; }
 *     public String label()       { return "Heal player"; }
 *     public String color()       { return "#5BD580"; }
 *     public String icon()        { return "Cloth_Block_Wool_Green"; }
 *     public String description() { return "Heal the interacting player."; }
 *     public List<ModuleField> fields() {
 *         return List.of(ModuleField.text("amount", "Amount", "10"));
 *     }
 *     public String run(NodeContext ctx, NodeView node) {
 *         ctx.runCommand("heal " + ctx.expand("%player%") + " " + node.i("amount", 10), true);
 *         return node.next();   // continue to the configured next node
 *     }
 * }
 * // ModuleRegistry.register(new HealModule());
 * }</pre>
 *
 * <p>Pick a unique {@link #type()} id: built-in ids are already registered and cannot be overridden.
 */
public interface NodeModule {

    /**
     * How the editor renders this node's graph pointers (where it continues to):
     * <ul>
     *   <li>{@code LINEAR}: a single "next" dropdown (command, flag, …).</li>
     *   <li>{@code BRANCH}: "if true" + "if false" dropdowns, no next (conditional).</li>
     *   <li>{@code COMBO}: a members list + a "next" (combo).</li>
     *   <li>{@code NONE}: no pointers (terminal).</li>
     * </ul>
     * The editor injects these from its graph node list; modules don't declare pointer fields.
     */
    enum PointerKind { LINEAR, BRANCH, COMBO, NONE }

    @Nonnull String type();
    @Nonnull String label();
    @Nonnull String color();
    @Nonnull String icon();
    @Nonnull String description();

    @Nonnull List<ModuleField> fields();

    /** This node's graph-pointer shape. Default {@code LINEAR} (a single "next"). */
    @Nonnull default PointerKind pointers() { return PointerKind.LINEAR; }

    /** Run this node. Reads its fields off {@code node} (node.str(key)); returns the next node id, or null. */
    @Nullable String run(@Nonnull NodeContext ctx, @Nonnull NodeView node);
}
