package dev.ehko.interactivecharacters.module;

import dev.ehko.interactivecharacters.api.NodeContext;
import dev.ehko.interactivecharacters.api.NodeView;
import dev.ehko.interactivecharacters.runtime.FlagStore;
import dev.ehko.interactivecharacters.runtime.IcContext;
import org.joml.Vector3d;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The navigate node: walk forward, wander, or beeline to a position / the player / a trigger volume.
 * Requires the NPC to be running path-following legs (the Ic_Controllable / Ic_Wander role).
 */
public final class NavigateModule implements NodeModule {

    @Nonnull @Override public String type() { return "navigate"; }
    @Nonnull @Override public String label() { return "Navigate"; }
    @Nonnull @Override public String color() { return "#7FD88A"; }
    @Nonnull @Override public String icon() { return "Cloth_Block_Wool_Green_Light"; }
    @Nonnull @Override public String description() { return "Move the NPC: forward, wander, or to a position / the player / a trigger volume. Needs a path-following role."; }

    @Nonnull
    @Override
    public List<ModuleField> fields() {
        return List.of(
            ModuleField.dropdown("mode", "Mode", List.of(
                new String[]{"forward", "Forward"},
                new String[]{"wander", "Wander"},
                new String[]{"to_position", "To position (x y z)"},
                new String[]{"to_player", "To the player"},
                new String[]{"to_volume", "To trigger volume"})),
            ModuleField.dropdown("speed", "Speed", List.of(
                new String[]{"walk", "Walk"},
                new String[]{"run", "Run"},
                new String[]{"sprint", "Sprint"})),
            ModuleField.text("distance", "Distance (blocks)", "4"),
            ModuleField.text("steps", "Wander steps", "4"),
            ModuleField.dropdown("back", "Return to start", List.of(
                new String[]{"no", "No"},
                new String[]{"yes", "Yes"})),
            ModuleField.text("target", "Target (position or volume)", "e.g. 10 64 -20"));
    }

    @Nullable
    @Override
    public String run(@Nonnull NodeContext ctx, @Nonnull NodeView node) {
        if (!(ctx instanceof IcContext ic)) return node.next();
        ic.setMoveSpeed(node.str("speed"));
        switch (node.str("mode")) {
            case "to_position" -> ic.navigateTo(parsePos(ctx.expand(node.str("target"))));
            case "to_player" -> ic.navigateTo(ic.playerPos());
            case "to_volume" -> ic.navigateTo(ic.volumePos(ctx.expand(node.str("target")).trim()));
            case "forward" -> {
                double dist = navDist(ctx, node);
                List<double[]> hops = new ArrayList<>();
                hops.add(new double[]{0.0, dist});
                if ("yes".equals(node.str("back"))) hops.add(new double[]{Math.PI, dist});
                ic.navigate(hops, 1.0);
            }
            default -> {
                double dist = navDist(ctx, node);
                int steps = Math.max(1, Math.min(12, (int) FlagStore.parseNum(node.str("steps"), 4)));
                double minHop = Math.min(1.0, dist);
                double total = 0;
                List<double[]> hops = new ArrayList<>();
                for (int i = 0; i < steps; i++) {
                    double turn = ThreadLocalRandom.current().nextDouble(-2.0943951, 2.0943951);
                    double d = ThreadLocalRandom.current().nextDouble(minHop, Math.max(minHop + 0.5, dist));
                    hops.add(new double[]{turn, d});
                    total += d;
                }
                if ("yes".equals(node.str("back"))) hops.add(new double[]{Math.PI, total});
                ic.navigate(hops, 1.0);
            }
        }
        return node.next();
    }

    /** The navigate node's distance field (expanded), defaulting to 4 blocks. */
    private static double navDist(@Nonnull NodeContext ctx, @Nonnull NodeView n) {
        double dist = FlagStore.parseNum(ctx.expand(n.str("distance")), 4);
        return dist <= 0 ? 4 : dist;
    }

    /** Parse a "x y z" (space- or comma-separated) position, or null if it isn't three numbers. */
    @Nullable
    private static Vector3d parsePos(@Nonnull String s) {
        String[] p = s.trim().split("[ ,]+");
        if (p.length < 3) return null;
        try {
            return new Vector3d(Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
