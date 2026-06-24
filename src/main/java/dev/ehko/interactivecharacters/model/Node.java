package dev.ehko.interactivecharacters.model;

import dev.ehko.interactivecharacters.api.NodeView;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Node implements NodeView {

    @Nonnull public String id;
    @Nonnull public String type;
    @Nonnull public String folder = "";
    @Nonnull public final Map<String, Object> data;

    public Node(@Nonnull String id, @Nonnull String type, @Nonnull Map<String, Object> data) {
        this.id = id;
        this.type = type;
        this.data = data;
    }

    public Node(@Nonnull String id, @Nonnull String type) {
        this(id, type, new LinkedHashMap<>());
    }

    @Nonnull
    @Override
    public String id() {
        return id;
    }

    @Nonnull
    @Override
    public String type() {
        return type;
    }

    @Nonnull
    @Override
    public String next() {
        return str("next");
    }

    @Nonnull
    @Override
    public String str(@Nonnull String key) {
        Object v = data.get(key);
        return v == null ? "" : String.valueOf(v);
    }

    public int i(@Nonnull String key, int def) {
        Object v = data.get(key);
        if (v instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (RuntimeException e) {
            return def;
        }
    }

    @Nonnull
    public List<Map<String, Object>> rows(@Nonnull String key) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (data.get(key) instanceof List<?> list) {
            for (Object o : list) {
                if (!(o instanceof Map<?, ?> m)) continue;
                Map<String, Object> row = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : m.entrySet()) row.put(String.valueOf(e.getKey()), e.getValue());
                out.add(row);
            }
        }
        return out;
    }

    @Nonnull
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("type", type);
        if (!folder.isEmpty()) m.put("folder", folder);
        m.putAll(data);
        return m;
    }
}
