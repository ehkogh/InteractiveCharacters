package dev.ehko.interactivecharacters.condition;

import dev.ehko.interactivecharacters.api.NodeContext;

import javax.annotation.Nonnull;

/**
 * A custom condition for entry rules and branch (if) nodes - the condition counterpart to
 * {@code NodeModule} and {@code TriggerModule}. Register one in your plugin's {@code setup()} and it
 * appears in the editor's entry-rule picker (and the branch node) under the Plugins tab, and your
 * {@link #test} decides whether it passes whenever a trigger's entry rules or a branch node reach it.
 *
 * <p>A condition has up to two string inputs, {@code value} and {@code value2}. Label them via
 * {@link #valueLabel()} and {@link #value2Label()}; return {@code ""} from {@code value2Label()} to
 * hide the second input. The {@link #id()} is stored on the rule, so it must be unique and must not
 * clash with a built-in condition id.
 * <pre>{@code
 * public final class InRegion implements ConditionModule {
 *     public String id()         { return "in_region"; }
 *     public String label()      { return "In region"; }
 *     public String valueLabel() { return "Region id"; }
 *     public boolean test(NodeContext ctx, String value, String value2) {
 *         return MyRegions.contains(value, ctx.player());
 *     }
 * }
 * // ConditionRegistry.register(new InRegion());
 * }</pre>
 */
public interface ConditionModule {

    /** Unique condition id, stored on the rule. Must not be a reserved built-in id. */
    @Nonnull String id();

    /** Display name in the editor's condition picker. */
    @Nonnull String label();

    /** Tile border color in the editor's condition picker (hex, e.g. {@code "#6FA8DC"}). */
    @Nonnull default String color() {
        return "#6FA8DC";
    }

    /** Tile icon (an item id) in the editor's condition picker. */
    @Nonnull default String icon() {
        return "Cloth_Block_Wool_Gray";
    }

    /** Optional one-line help shown under the picker. */
    @Nonnull default String description() {
        return "";
    }

    /** Label for the first ({@code value}) input. */
    @Nonnull default String valueLabel() {
        return "Value";
    }

    /** Label for the second ({@code value2}) input; return {@code ""} to hide it. */
    @Nonnull default String value2Label() {
        return "";
    }

    /**
     * Whether this condition passes for the current interaction. {@code value} / {@code value2} are the
     * configured inputs (already the raw field text; call {@link NodeContext#expand} yourself if you want
     * placeholder substitution).
     */
    boolean test(@Nonnull NodeContext ctx, @Nonnull String value, @Nonnull String value2);
}
