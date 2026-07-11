package dev.ehko.interactivecharacters.runtime;

import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.HytaleServer;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import dev.ehko.interactivecharacters.InteractiveCharactersPlugin;
import dev.ehko.interactivecharacters.condition.ConditionModule;
import dev.ehko.interactivecharacters.condition.ConditionRegistry;
import dev.ehko.interactivecharacters.model.Node;
import dev.ehko.interactivecharacters.model.NodeGraph;
import dev.ehko.interactivecharacters.model.RuleSpec;
import dev.ehko.interactivecharacters.module.ModuleRegistry;
import dev.ehko.interactivecharacters.module.NodeModule;
import dev.ehko.interactivecharacters.ui.NodeDialoguePage;
import org.joml.Vector3d;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class NodeRuntime {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private static final int MAX_STEPS = 64;

    private static final Map<String, Integer> RUN_GEN = new ConcurrentHashMap<>();

    private static final int MAX_FN_DEPTH = 8;
    private static final ThreadLocal<Integer> FN_DEPTH = ThreadLocal.withInitial(() -> 0);

    private static int generationOf(@Nonnull String npcUuid) {
        return RUN_GEN.getOrDefault(npcUuid, 0);
    }

    public static void stopRoutines(@Nonnull String npcUuid) {
        if (!npcUuid.isBlank()) RUN_GEN.merge(npcUuid, 1, Integer::sum);
    }

    private NodeRuntime() {
    }

    public record Next(@Nullable Node dialogue, @Nullable String afterDialogue) {
        static final Next STOP = new Next(null, null);
    }

    public static void start(@Nonnull IcContext ctx, @Nonnull NodeGraph graph) {
        start(ctx, graph, true);
    }

    public static void start(@Nonnull IcContext ctx, @Nonnull NodeGraph graph, boolean allowDialogue) {
        Node first = graph.start();
        if (first == null) return;
        Next next = resolveToDialogue(ctx, graph, first.id, allowDialogue);
        if (next.dialogue() != null) {
            NodeDialoguePage.open(ctx, graph, next.dialogue().id, next.afterDialogue());
        }
    }

    @Nonnull
    public static Next resolveToDialogue(@Nonnull IcContext ctx, @Nonnull NodeGraph graph,
                                         @Nullable String startId, boolean allowDialogue) {
        String id = startId;
        for (int step = 0; step < MAX_STEPS; step++) {
            if (id == null || id.isBlank()) return Next.STOP;
            Node n = graph.node(id);
            if (n == null) return Next.STOP;
            switch (n.type) {
                case "dialogue" -> { return allowDialogue ? new Next(n, null) : Next.STOP; }
                case "conditional" -> id = evaluate(ctx, n) ? n.str("ifTrue") : n.str("ifFalse");
                case "combo" -> {
                    Node dialogue = runCombo(ctx, graph, n);
                    if (dialogue != null && allowDialogue) return new Next(dialogue, n.str("next"));
                    id = n.str("next");
                }
                case "wait" -> {
                    scheduleResume(ctx, graph, n.str("next"), waitMillis(n), allowDialogue);
                    return Next.STOP;
                }
                case "function" -> {
                    List<Node> fn = InteractiveCharactersPlugin.getInstance().data().template(n.str("function"));
                    int depth = FN_DEPTH.get();
                    if (!fn.isEmpty() && depth < MAX_FN_DEPTH) {
                        NodeGraph fnGraph = new NodeGraph(fn);
                        Node fnStart = fnGraph.start();
                        if (fnStart != null) {
                            FN_DEPTH.set(depth + 1);
                            try {
                                Next r = resolveToDialogue(ctx, fnGraph, fnStart.id, allowDialogue);
                                if (r.dialogue() != null && allowDialogue) return new Next(r.dialogue(), n.str("next"));
                            } finally {
                                FN_DEPTH.set(depth);
                            }
                        }
                    }
                    id = n.str("next");
                }
                case "command", "item", "removeitem", "flag", "math", "animation", "sound", "hotbar", "component", "navigate", "stop", "role" -> {
                    runInstant(ctx, n);
                    id = n.str("next");
                }
                default -> {
                    NodeModule mod = ModuleRegistry.get(n.type);
                    if (mod == null) return Next.STOP;
                    id = runCustom(ctx, mod, n);
                }
            }
        }
        LOGGER.at(Level.WARNING).log("Node graph exceeded %d steps from '%s' - stopping (cycle?)", MAX_STEPS, startId);
        return Next.STOP;
    }

    private static void runInstant(@Nonnull IcContext ctx, @Nonnull Node n) {
        switch (n.type) {
            case "command" -> ctx.runCommand(n.str("command"), "server".equals(n.str("runAs")));
            case "item" -> giveItems(ctx, n);
            case "removeitem" -> removeItems(ctx, n);
            case "flag" -> applyVarNode(ctx, n);
            case "math" -> applyMath(ctx, n);
            case "animation" -> {
                switch (n.str("mode")) {
                    case "stop" -> ctx.clearAnimation(n.str("slot"));
                    case "private" -> {
                        ctx.clearAnimationFor("Status");
                        ctx.playAnimationFor(n.str("animation"), n.str("slot"));
                    }
                    case "stop_private" -> {
                        ctx.clearAnimationFor(n.str("slot"));
                        ctx.restoreDefaultAnimationFor();
                    }
                    default -> ctx.playAnimation(n.str("animation"), n.str("slot"));
                }
            }
            case "sound" -> {
                if ("private".equals(n.str("mode"))) ctx.playSoundFor(n.str("sound"));
                else ctx.playSound(n.str("sound"));
            }
            case "hotbar" -> ctx.setHeldSlot(n.i("slot", 0));
            case "component" -> ctx.componentOp(n.str("mode"), n.str("component"), n.str("data"));
            case "navigate" -> applyNavigate(ctx, n);
            case "stop" -> applyStop(ctx, n);
            case "role" -> ctx.setRole(n.str("role"));
            default -> {
                NodeModule mod = ModuleRegistry.get(n.type);
                if (mod != null) runCustom(ctx, mod, n);
            }
        }
    }

    @Nullable
    private static String runCustom(@Nonnull IcContext ctx, @Nonnull NodeModule mod, @Nonnull Node n) {
        try {
            return mod.run(ctx, n);
        } catch (Throwable t) {
            ((HytaleLogger.Api) LOGGER.at(Level.WARNING).withCause(t)).log("Custom node '%s' threw", n.type);
            return null;
        }
    }

    @Nullable
    private static Node runCombo(@Nonnull IcContext ctx, @Nonnull NodeGraph graph, @Nonnull Node combo) {
        Node dialogue = null;
        if (combo.data.get("members") instanceof List<?> list) {
            for (Object o : list) {
                Node m = graph.node(String.valueOf(o));
                if (m == null) continue;
                if ("dialogue".equals(m.type)) {
                    if (dialogue == null) dialogue = m;
                } else if (!"conditional".equals(m.type) && !"combo".equals(m.type)) {
                    runInstant(ctx, m);
                }
            }
        }
        return dialogue;
    }


    private static long waitMillis(@Nonnull Node n) {
        double s;
        try {
            s = Double.parseDouble(n.str("seconds").trim());
        } catch (RuntimeException e) {
            s = 1.0;
        }
        return (long) (Math.max(0.0, Math.min(3600.0, s)) * 1000);
    }

    private static void scheduleResume(@Nonnull IcContext ctx, @Nonnull NodeGraph graph,
                                       @Nullable String nextId, long ms, boolean allowDialogue) {
        World world = worldOf(ctx);
        String npc = ctx.npcUuid();
        int gen = generationOf(npc);
        HytaleServer.SCHEDULED_EXECUTOR.schedule(() -> {
            Runnable r = () -> resume(ctx, graph, nextId, allowDialogue, npc, gen);
            if (world != null) world.execute(r);
            else r.run();
        }, ms, TimeUnit.MILLISECONDS);
    }

    private static void resume(@Nonnull IcContext ctx, @Nonnull NodeGraph graph, @Nullable String nextId,
                               boolean allowDialogue, @Nonnull String npc, int gen) {
        if (ctx.player().getReference() == null || !ctx.player().getReference().isValid()) return;
        if (generationOf(npc) != gen) return;
        try {
            Next next = resolveToDialogue(ctx, graph, nextId, allowDialogue);
            if (next.dialogue() != null) {
                NodeDialoguePage.open(ctx, graph, next.dialogue().id, next.afterDialogue());
            }
        } catch (Throwable t) {
            ((HytaleLogger.Api) LOGGER.at(Level.WARNING).withCause(t)).log("Wait resume failed");
        }
    }

    @Nullable
    private static World worldOf(@Nonnull IcContext ctx) {
        try {
            return ((EntityStore) ctx.store().getExternalData()).getWorld();
        } catch (Exception e) {
            return null;
        }
    }

    private static void giveItems(@Nonnull IcContext ctx, @Nonnull Node node) {
        for (Map<String, Object> row : node.rows("items")) {
            String item = String.valueOf(row.getOrDefault("item", "")).trim();
            if (item.isEmpty()) continue;
            ctx.giveItem(item, Math.max(1, asInt(row.get("count"), 1)));
        }
    }

    private static void removeItems(@Nonnull IcContext ctx, @Nonnull Node node) {
        for (Map<String, Object> row : node.rows("items")) {
            String item = String.valueOf(row.getOrDefault("item", "")).trim();
            if (item.isEmpty()) continue;
            ctx.removeItem(item, Math.max(1, asInt(row.get("count"), 1)));
        }
    }


    private static boolean evaluate(@Nonnull IcContext ctx, @Nonnull Node node) {
        return evalRule(ctx, node.str("condition"), node.str("value"), node.str("value2"));
    }

    public static boolean passes(@Nonnull IcContext ctx, @Nullable List<RuleSpec> rules) {
        if (rules == null) return true;
        for (RuleSpec r : rules) {
            if (r.condition == null || r.condition.isBlank()) continue;
            if (!evalRule(ctx, r.condition, r.value == null ? "" : r.value, r.value2 == null ? "" : r.value2)) {
                return false;
            }
        }
        return true;
    }

    public static boolean evalRule(@Nonnull IcContext ctx, @Nonnull String condition,
                                   @Nonnull String value, @Nonnull String value2) {
        return switch (condition) {
            case "permission" -> !value.isBlank() && ctx.player().hasPermission(value);
            case "chance" -> ThreadLocalRandom.current().nextDouble() < percent(value);
            case "flag" -> ctx.hasFlag(value);
            case "not_flag" -> !ctx.hasFlag(value);
            case "has_item" -> ctx.hasItem(value, Math.max(1, (int) FlagStore.parseNum(value2, 1)));
            case "var_set" -> FlagStore.truthy(resolveVar(ctx, value));
            case "var_unset" -> !FlagStore.truthy(resolveVar(ctx, value));
            case "var_eq" -> varsEqual(resolveVar(ctx, value), ctx.expand(value2));
            case "var_ne" -> !varsEqual(resolveVar(ctx, value), ctx.expand(value2));
            case "var_gt" -> varCmp(ctx, value, value2) > 0;
            case "var_lt" -> varCmp(ctx, value, value2) < 0;
            case "var_gte" -> varCmp(ctx, value, value2) >= 0;
            case "var_lte" -> varCmp(ctx, value, value2) <= 0;
            default -> {
                ConditionModule c = ConditionRegistry.get(condition);
                yield c == null || c.test(ctx, value, value2);
            }
        };
    }

    private static void applyVarNode(@Nonnull IcContext ctx, @Nonnull Node n) {
        String name = n.str("flag");
        if (name.isBlank()) return;
        String scope = n.str("scope").isBlank() ? "player" : n.str("scope");
        switch (n.str("mode")) {
            case "clear" -> ctx.clearVar(scope, name);
            case "add" -> ctx.addVar(scope, name, FlagStore.parseNum(ctx.expand(n.str("value")), 1));
            case "subtract" -> ctx.addVar(scope, name, -FlagStore.parseNum(ctx.expand(n.str("value")), 1));
            default -> {
                String val = ctx.expand(n.str("value"));
                ctx.setVar(scope, name, val.isBlank() ? "1" : val);
            }
        }
    }

    private static void applyMath(@Nonnull IcContext ctx, @Nonnull Node n) {
        String out = n.str("out");
        if (out.isBlank()) return;
        double a = FlagStore.parseNum(ctx.expand(n.str("a")), 0);
        double b = FlagStore.parseNum(ctx.expand(n.str("b")), 0);
        double r = FlagStore.applyOp(n.str("op"), a, b);
        String scope = n.str("outScope").isBlank() ? "temp" : n.str("outScope");
        ctx.setVar(scope, out, FlagStore.fmtNum(r));
    }

    private static void applyNavigate(@Nonnull IcContext ctx, @Nonnull Node n) {
        ctx.setMoveSpeed(n.str("speed"));
        switch (n.str("mode")) {
            case "to_position" -> ctx.navigateTo(parsePos(ctx.expand(n.str("target"))));
            case "to_player" -> ctx.navigateTo(ctx.playerPos());
            case "to_volume" -> ctx.navigateTo(ctx.volumePos(ctx.expand(n.str("target")).trim()));
            case "forward" -> {
                double dist = navDist(ctx, n);
                List<double[]> hops = new ArrayList<>();
                hops.add(new double[]{ 0.0, dist });
                if ("yes".equals(n.str("back"))) hops.add(new double[]{ Math.PI, dist });
                ctx.navigate(hops, 1.0);
            }
            default -> {
                double dist = navDist(ctx, n);
                int steps = Math.max(1, Math.min(12, (int) FlagStore.parseNum(n.str("steps"), 4)));
                double minHop = Math.min(1.0, dist);
                double total = 0;
                List<double[]> hops = new ArrayList<>();
                for (int i = 0; i < steps; i++) {
                    double turn = ThreadLocalRandom.current().nextDouble(-2.0943951, 2.0943951);
                    double d = ThreadLocalRandom.current().nextDouble(minHop, Math.max(minHop + 0.5, dist));
                    hops.add(new double[]{ turn, d });
                    total += d;
                }
                if ("yes".equals(n.str("back"))) hops.add(new double[]{ Math.PI, total });
                ctx.navigate(hops, 1.0);
            }
        }
    }

    private static void applyStop(@Nonnull IcContext ctx, @Nonnull Node n) {
        String scope = n.str("scope");
        if (!"routines".equals(scope)) ctx.stopNavigation();
        if (!"nav".equals(scope)) stopRoutines(ctx.npcUuid());
    }

    private static double navDist(@Nonnull IcContext ctx, @Nonnull Node n) {
        double dist = FlagStore.parseNum(ctx.expand(n.str("distance")), 4);
        return dist <= 0 ? 4 : dist;
    }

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

    @Nullable
    private static String resolveVar(@Nonnull IcContext ctx, @Nonnull String ref) {
        String scope = "player";
        String name = ref.trim();
        int i = name.indexOf(':');
        if (i > 0) {
            String s = name.substring(0, i);
            if (s.equals("player") || s.equals("character") || s.equals("global") || s.equals("temp")) {
                scope = s;
                name = name.substring(i + 1);
            }
        }
        return ctx.getVar(scope, name);
    }

    private static boolean varsEqual(@Nullable String a, @Nonnull String b) {
        String av = a == null ? "" : a;
        try {
            return Double.parseDouble(av.trim()) == Double.parseDouble(b.trim());
        } catch (NumberFormatException e) {
            return av.equals(b);
        }
    }

    private static int varCmp(@Nonnull IcContext ctx, @Nonnull String ref, @Nonnull String rhs) {
        String a = resolveVar(ctx, ref);
        if (a == null) a = "";
        String b = ctx.expand(rhs);
        try {
            return Double.compare(Double.parseDouble(a.trim()), Double.parseDouble(b.trim()));
        } catch (NumberFormatException e) {
            return a.compareTo(b);
        }
    }


    private static double percent(@Nonnull String s) {
        String t = s.trim();
        if (t.endsWith("%")) t = t.substring(0, t.length() - 1).trim();
        try {
            double d = Double.parseDouble(t);
            return d > 1.0 ? d / 100.0 : d;
        } catch (NumberFormatException e) {
            return 1.0;
        }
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
