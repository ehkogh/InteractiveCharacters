package dev.ehko.interactivecharacters.module;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/**
 * One field a {@link NodeModule} declares. The editor renders it generically (no bespoke .ui row) and
 * captures its value back through a registry-assembled codec. Two types for now: {@code TEXT} and
 * {@code DROPDOWN}; the renderer maps each onto a real widget via {@code appendInline} + {@code $Common}
 * templates. This is the API both first-party and (later) third-party node types share.
 */
public final class ModuleField {

    public enum Type { TEXT, DROPDOWN, ROWS, DYNAMIC, PICKER }

    @Nonnull public final String key;
    @Nonnull public final String label;
    @Nonnull public final Type type;
    @Nonnull public final String placeholder;
    /** For DROPDOWN / PICKER(static): {value, label} pairs. Null otherwise. */
    @Nullable public final List<String[]> options;
    /** For ROWS: the per-row columns (positional, e.g. item + count). Null otherwise. */
    @Nullable public final List<ModuleField> subFields;
    /** For DYNAMIC / PICKER(dynamic): an id the host resolves to live options ("hotbar", "animations", …). */
    @Nullable public final String providerId;
    /** For PICKER: show a search box that filters the (long) option list. */
    public final boolean searchable;

    private ModuleField(@Nonnull String key, @Nonnull String label, @Nonnull Type type,
                        @Nonnull String placeholder, @Nullable List<String[]> options,
                        @Nullable List<ModuleField> subFields, @Nullable String providerId, boolean searchable) {
        this.key = key;
        this.label = label;
        this.type = type;
        this.placeholder = placeholder;
        this.options = options;
        this.subFields = subFields;
        this.providerId = providerId;
        this.searchable = searchable;
    }

    @Nonnull
    public static ModuleField text(@Nonnull String key, @Nonnull String label, @Nonnull String placeholder) {
        return new ModuleField(key, label, Type.TEXT, placeholder, null, null, null, false);
    }

    @Nonnull
    public static ModuleField dropdown(@Nonnull String key, @Nonnull String label, @Nonnull List<String[]> options) {
        return new ModuleField(key, label, Type.DROPDOWN, "", options, null, null, false);
    }

    /** A repeating list of rows; {@code subFields} are the columns (e.g. item + count), positional. */
    @Nonnull
    public static ModuleField rows(@Nonnull String key, @Nonnull String label, @Nonnull List<ModuleField> subFields) {
        return new ModuleField(key, label, Type.ROWS, "", null, subFields, null, false);
    }

    /** A dropdown whose options are resolved live by the host from {@code providerId} (e.g. the NPC's hotbar). */
    @Nonnull
    public static ModuleField dynamic(@Nonnull String key, @Nonnull String label, @Nonnull String providerId) {
        return new ModuleField(key, label, Type.DYNAMIC, "", null, null, providerId, false);
    }

    /** A static dropdown with an auto "(Other)" entry that reveals a free-text field (e.g. role). */
    @Nonnull
    public static ModuleField other(@Nonnull String key, @Nonnull String label, @Nonnull List<String[]> options) {
        return new ModuleField(key, label, Type.PICKER, "", options, null, null, false);
    }

    /** A searchable picker over a dynamic {@code providerId} list, with an "(Other)" free-text escape. */
    @Nonnull
    public static ModuleField searchable(@Nonnull String key, @Nonnull String label, @Nonnull String providerId) {
        return new ModuleField(key, label, Type.PICKER, "", null, null, providerId, true);
    }
}
