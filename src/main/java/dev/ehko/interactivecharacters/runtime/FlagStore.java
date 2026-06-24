package dev.ehko.interactivecharacters.runtime;

import com.hypixel.hytale.logger.HytaleLogger;
import dev.ehko.interactivecharacters.store.YamlStore;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

public final class FlagStore {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    private final YamlStore data;
    private final Map<String, Map<String, String>> cache = new ConcurrentHashMap<>();
    private final java.util.Set<String> loaded = ConcurrentHashMap.newKeySet();

    public FlagStore(@Nonnull YamlStore data) {
        this.data = data;
    }


    @Nullable
    public String get(@Nonnull String scope, @Nonnull String key, @Nonnull String name) {
        if (name.isBlank()) return null;
        return ensureLoaded(scope, key).get(name);
    }

    public void set(@Nonnull String scope, @Nonnull String key, @Nonnull String name, @Nonnull String value) {
        if (name.isBlank()) return;
        Map<String, String> m = ensureLoaded(scope, key);
        synchronized (m) {
            if (!value.equals(m.put(name, value))) persist(scope, key, m);
        }
    }

    public void add(@Nonnull String scope, @Nonnull String key, @Nonnull String name, double delta) {
        if (name.isBlank()) return;
        Map<String, String> m = ensureLoaded(scope, key);
        synchronized (m) {
            double next = parseNum(m.get(name), 0) + delta;
            m.put(name, fmtNum(next));
            persist(scope, key, m);
        }
    }

    public void clear(@Nonnull String scope, @Nonnull String key, @Nonnull String name) {
        if (name.isBlank()) return;
        Map<String, String> m = ensureLoaded(scope, key);
        synchronized (m) {
            if (m.remove(name) != null) persist(scope, key, m);
        }
    }


    public boolean has(@Nonnull UUID player, @Nonnull String flag) {
        return truthy(get("player", player.toString(), flag));
    }

    public void set(@Nonnull UUID player, @Nonnull String flag) {
        set("player", player.toString(), flag, "1");
    }

    public void clear(@Nonnull UUID player, @Nonnull String flag) {
        clear("player", player.toString(), flag);
    }


    public static boolean truthy(@Nullable String value) {
        if (value == null) return false;
        String v = value.trim();
        return !v.isEmpty() && !v.equalsIgnoreCase("false") && !v.equals("0");
    }

    public static double parseNum(@Nullable String value, double def) {
        if (value == null) return def;
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    @Nonnull
    public static String fmtNum(double d) {
        if (d == Math.floor(d) && !Double.isInfinite(d)) return Long.toString((long) d);
        return Double.toString(d);
    }

    public static double applyOp(@Nonnull String op, double a, double b) {
        return switch (op) {
            case "add" -> a + b;
            case "subtract" -> a - b;
            case "multiply" -> a * b;
            case "divide" -> b == 0 ? 0 : a / b;
            case "modulo" -> b == 0 ? 0 : a % b;
            case "min" -> Math.min(a, b);
            case "max" -> Math.max(a, b);
            case "power" -> Math.pow(a, b);
            case "random" -> {
                double lo = Math.min(a, b), hi = Math.max(a, b);
                yield hi <= lo ? lo : lo + ThreadLocalRandom.current().nextDouble() * (hi - lo);
            }
            case "randomint" -> {
                long lo = (long) Math.floor(Math.min(a, b)), hi = (long) Math.floor(Math.max(a, b));
                yield hi <= lo ? lo : ThreadLocalRandom.current().nextLong(lo, hi + 1);
            }
            default -> a;
        };
    }


    @Nonnull
    private Map<String, String> ensureLoaded(@Nonnull String scope, @Nonnull String key) {
        String id = scope + "|" + key;
        Map<String, String> m = cache.computeIfAbsent(id, k -> new ConcurrentHashMap<>());
        if (loaded.add(id)) m.putAll(data.loadVars(scope, key));
        return m;
    }

    private void persist(@Nonnull String scope, @Nonnull String key, @Nonnull Map<String, String> m) {
        try {
            data.saveVars(scope, key, new LinkedHashMap<>(m));
        } catch (IOException e) {
            ((HytaleLogger.Api) LOGGER.at(Level.WARNING).withCause(e)).log("Could not persist %s vars for %s", scope, key);
        }
    }
}
