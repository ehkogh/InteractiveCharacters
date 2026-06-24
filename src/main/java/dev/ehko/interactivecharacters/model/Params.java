package dev.ehko.interactivecharacters.model;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class Params {

    private final Map<String, Object> map;

    @SuppressWarnings("unchecked")
    public Params(Object raw) {
        this.map = (raw instanceof Map) ? (Map<String, Object>) raw : Collections.emptyMap();
    }

    @Nonnull
    public String type() {
        return str("type", "");
    }

    @Nonnull
    public String str(@Nonnull String key, @Nonnull String def) {
        Object v = map.get(key);
        return (v == null) ? def : String.valueOf(v);
    }

    public int i(@Nonnull String key, int def) {
        Object v = map.get(key);
        return (v instanceof Number n) ? n.intValue() : def;
    }

    public double d(@Nonnull String key, double def) {
        Object v = map.get(key);
        return (v instanceof Number n) ? n.doubleValue() : def;
    }

    public boolean bool(@Nonnull String key, boolean def) {
        Object v = map.get(key);
        return (v instanceof Boolean b) ? b : def;
    }

    @Nonnull
    public List<String> strList(@Nonnull String key) {
        Object v = map.get(key);
        List<String> out = new ArrayList<>();
        if (v instanceof List<?> l) {
            for (Object o : l) out.add(String.valueOf(o));
        } else if (v != null) {
            out.add(String.valueOf(v));
        }
        return out;
    }

    @Nonnull
    public List<Object> list(@Nonnull String key) {
        Object v = map.get(key);
        if (v instanceof List<?> l) return new ArrayList<>(l);
        if (v != null) return List.of(v);
        return List.of();
    }
}
