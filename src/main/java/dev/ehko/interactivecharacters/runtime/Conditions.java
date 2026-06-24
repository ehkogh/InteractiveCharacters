package dev.ehko.interactivecharacters.runtime;

import com.hypixel.hytale.logger.HytaleLogger;
import dev.ehko.interactivecharacters.model.Condition;
import dev.ehko.interactivecharacters.model.Params;

import javax.annotation.Nonnull;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

public final class Conditions {

    @FunctionalInterface
    public interface Factory {
        Condition build(@Nonnull Params params);
    }

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private static final Map<String, Factory> REGISTRY = new HashMap<>();

    static {
        register("always", p -> ctx -> true);

        register("flag", p -> {
            String flag = p.str("flag", "");
            return ctx -> ctx.flags().has(ctx.playerId(), flag);
        });
        register("not_flag", p -> {
            String flag = p.str("flag", "");
            return ctx -> !ctx.flags().has(ctx.playerId(), flag);
        });
        register("permission", p -> {
            String node = p.str("permission", p.str("node", ""));
            return ctx -> !node.isBlank() && ctx.player().hasPermission(node);
        });
        register("chance", p -> {
            double chance = p.d("chance", 1.0);
            return ctx -> ThreadLocalRandom.current().nextDouble() < chance;
        });
    }

    public static void register(@Nonnull String type, @Nonnull Factory factory) {
        REGISTRY.put(type, factory);
    }

    @Nonnull
    public static Condition build(@Nonnull Object spec) {
        Params p = new Params(spec);
        Factory f = REGISTRY.get(p.type());
        if (f == null) {
            LOGGER.at(Level.WARNING).log("Unknown condition type '%s' - treating as always-true", p.type());
            return ctx -> true;
        }
        return f.build(p);
    }

    private Conditions() {
    }
}
