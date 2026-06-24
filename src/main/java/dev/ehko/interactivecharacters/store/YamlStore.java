package dev.ehko.interactivecharacters.store;

import com.hypixel.hytale.logger.HytaleLogger;
import dev.ehko.interactivecharacters.model.Action;
import dev.ehko.interactivecharacters.model.Condition;
import dev.ehko.interactivecharacters.model.DialogueChoice;
import dev.ehko.interactivecharacters.model.DialogueNode;
import dev.ehko.interactivecharacters.model.DialogueTree;
import dev.ehko.interactivecharacters.model.InteractionProfile;
import dev.ehko.interactivecharacters.model.Node;
import dev.ehko.interactivecharacters.model.Params;
import dev.ehko.interactivecharacters.model.Rule;
import dev.ehko.interactivecharacters.model.RuleSpec;
import dev.ehko.interactivecharacters.model.TriggerDef;
import dev.ehko.interactivecharacters.runtime.Actions;
import dev.ehko.interactivecharacters.runtime.Conditions;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class YamlStore {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    private final Path root;
    private final Path profilesDir;
    private final Path dialoguesDir;
    private final Path nodesDir;
    private final Path templatesDir;
    private final Path flagsDir;
    private final Path varsDir;
    private final Path settingsDir;
    private final Path triggersDir;

    private final Map<String, InteractionProfile> profiles = new ConcurrentHashMap<>();
    private final Map<String, DialogueTree> dialogues = new ConcurrentHashMap<>();
    private final Map<String, List<TriggerDef>> triggerCache = new ConcurrentHashMap<>();
    private final Set<String> manifestMissing = ConcurrentHashMap.newKeySet();

    public YamlStore(@Nonnull Path dataDir) {
        this.root = dataDir;
        this.profilesDir = dataDir.resolve("profiles");
        this.dialoguesDir = dataDir.resolve("dialogues");
        this.nodesDir = dataDir.resolve("nodes");
        this.templatesDir = dataDir.resolve("templates");
        this.flagsDir = dataDir.resolve("flags");
        this.varsDir = dataDir.resolve("vars");
        this.settingsDir = dataDir.resolve("settings");
        this.triggersDir = dataDir.resolve("triggers");
    }

    @Nonnull
    public List<Node> nodes(@Nonnull String npcUuid, @Nonnull String type) {
        Path f = nodeFile(npcUuid, type);
        if (!Files.exists(f)) return new ArrayList<>();
        return nodesFrom(read(f));
    }

    @Nonnull
    private Path nodeFile(@Nonnull String npcUuid, @Nonnull String type) {
        String suffix = "use".equals(type) ? "" : "." + safeName(type);
        return nodesDir.resolve(safeName(npcUuid) + suffix + ".yml");
    }

    @Nonnull
    private static List<Node> nodesFrom(@Nullable Object raw) {
        List<Node> out = new ArrayList<>();
        if (raw instanceof Map<?, ?> map && map.get("nodes") instanceof List<?> list) {
            for (Object o : list) {
                if (!(o instanceof Map<?, ?> nm)) continue;
                Object idObj = nm.get("id");
                String id = idObj == null ? "" : String.valueOf(idObj).trim();
                if (id.isEmpty()) continue;
                Object typeObj = nm.get("type");
                String type = typeObj == null ? "dialogue" : String.valueOf(typeObj);
                Object folderObj = nm.get("folder");
                String folder = folderObj == null ? "" : String.valueOf(folderObj).trim();
                Map<String, Object> data = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : nm.entrySet()) {
                    String k = String.valueOf(e.getKey());
                    if (!k.equals("id") && !k.equals("type") && !k.equals("folder")) data.put(k, e.getValue());
                }
                Node node = new Node(id, type, data);
                node.folder = folder;
                out.add(node);
            }
        }
        return out;
    }

    @Nonnull
    public List<String> templateModels() {
        List<String> out = new ArrayList<>();
        for (Path f : ymlFiles(templatesDir)) {
            if (read(f) instanceof Map<?, ?> m && m.get("model") != null) {
                String model = String.valueOf(m.get("model")).trim();
                if (!model.isEmpty()) out.add(model);
            }
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    @Nonnull
    public List<Node> template(@Nonnull String modelId) {
        Path f = templatesDir.resolve(safeName(modelId) + ".yml");
        if (!Files.exists(f)) return new ArrayList<>();
        return nodesFrom(read(f));
    }

    public void saveTemplate(@Nonnull String modelId, @Nonnull List<Node> nodes) throws IOException {
        Files.createDirectories(templatesDir);
        List<Object> list = new ArrayList<>();
        for (Node n : nodes) list.add(n.toMap());
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("model", modelId);
        doc.put("nodes", list);
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setPrettyFlow(true);
        opts.setIndent(2);
        Files.writeString(templatesDir.resolve(safeName(modelId) + ".yml"), new Yaml(opts).dump(doc));
    }

    @Nonnull
    public Map<String, String> loadVars(@Nonnull String scope, @Nonnull String key) {
        Map<String, String> out = new LinkedHashMap<>();
        Path f = varFile(scope, key);
        if (!Files.exists(f)) return out;
        Object raw = read(f);
        if (raw instanceof Map<?, ?> m) {
            if (m.get("vars") instanceof Map<?, ?> vm) {
                for (Map.Entry<?, ?> e : vm.entrySet()) {
                    if (e.getValue() != null) out.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
                }
            }
            if (m.get("flags") instanceof List<?> list) {
                for (Object o : list) {
                    String s = String.valueOf(o).trim();
                    if (!s.isEmpty()) out.putIfAbsent(s, "1");
                }
            }
        }
        return out;
    }

    public void saveVars(@Nonnull String scope, @Nonnull String key, @Nonnull Map<String, String> vars) throws IOException {
        Path f = varFile(scope, key);
        Files.createDirectories(f.getParent());
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("vars", new LinkedHashMap<>(vars));
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setPrettyFlow(true);
        opts.setIndent(2);
        Files.writeString(f, new Yaml(opts).dump(doc));
    }

    @Nonnull
    private Path varFile(@Nonnull String scope, @Nonnull String key) {
        return switch (scope) {
            case "character" -> varsDir.resolve(safeName(key) + ".yml");
            case "global" -> varsDir.resolve("__global.yml");
            default -> flagsDir.resolve(safeName(key) + ".yml");
        };
    }

    @Nonnull
    public String defaultAnimation(@Nonnull String npcUuid) {
        Path f = settingsDir.resolve(safeName(npcUuid) + ".yml");
        if (!Files.exists(f)) return "";
        if (read(f) instanceof Map<?, ?> m && m.get("defaultAnimation") != null) {
            return String.valueOf(m.get("defaultAnimation")).trim();
        }
        return "";
    }

    public void setDefaultAnimation(@Nonnull String npcUuid, @Nonnull String animation) throws IOException {
        Files.createDirectories(settingsDir);
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("defaultAnimation", animation);
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setPrettyFlow(true);
        opts.setIndent(2);
        Files.writeString(settingsDir.resolve(safeName(npcUuid) + ".yml"), new Yaml(opts).dump(doc));
    }

    public void saveNodes(@Nonnull String npcUuid, @Nonnull String type, @Nonnull List<Node> nodes) throws IOException {
        Files.createDirectories(nodesDir);
        List<Object> list = new ArrayList<>();
        for (Node n : nodes) list.add(n.toMap());
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("nodes", list);
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setPrettyFlow(true);
        opts.setIndent(2);
        Files.writeString(nodeFile(npcUuid, type), new Yaml(opts).dump(doc));
    }

    public void deleteNodes(@Nonnull String npcUuid, @Nonnull String type) {
        try {
            Files.deleteIfExists(nodeFile(npcUuid, type));
        } catch (IOException ignored) {
        }
    }


    public boolean hasManifest(@Nonnull String npcUuid) {
        loadTriggers(npcUuid);
        return triggerCache.containsKey(npcUuid);
    }

    @Nullable
    public List<TriggerDef> triggersView(@Nonnull String npcUuid) {
        loadTriggers(npcUuid);
        return triggerCache.get(npcUuid);
    }

    @Nonnull
    public List<TriggerDef> triggers(@Nonnull String npcUuid) {
        List<TriggerDef> v = triggersView(npcUuid);
        return v == null ? new ArrayList<>() : new ArrayList<>(v);
    }

    public void saveTriggers(@Nonnull String npcUuid, @Nonnull List<TriggerDef> triggers) throws IOException {
        Files.createDirectories(triggersDir);
        List<Object> list = new ArrayList<>();
        for (TriggerDef t : triggers) {
            Map<String, Object> tm = new LinkedHashMap<>();
            tm.put("id", t.id);
            tm.put("name", t.name);
            tm.put("type", t.type);
            if (t.isProximity()) {
                tm.put("range", t.range);
                tm.put("cooldown", t.cooldown);
            } else if (t.isLoop()) {
                tm.put("interval", t.interval);
            }
            List<Object> rules = new ArrayList<>();
            for (RuleSpec r : t.rules) {
                if (r.condition == null || r.condition.isBlank()) continue;
                Map<String, Object> rm = new LinkedHashMap<>();
                rm.put("condition", r.condition);
                rm.put("value", r.value == null ? "" : r.value);
                rm.put("value2", r.value2 == null ? "" : r.value2);
                rules.add(rm);
            }
            tm.put("rules", rules);
            tm.put("groups", new ArrayList<>(t.groups));
            list.add(tm);
        }
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("triggers", list);
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setPrettyFlow(true);
        opts.setIndent(2);
        Files.writeString(triggersDir.resolve(safeName(npcUuid) + ".yml"), new Yaml(opts).dump(doc));
        triggerCache.put(npcUuid, new ArrayList<>(triggers));
        manifestMissing.remove(npcUuid);
    }

    private void loadTriggers(@Nonnull String npcUuid) {
        if (triggerCache.containsKey(npcUuid) || manifestMissing.contains(npcUuid)) return;
        Path f = triggersDir.resolve(safeName(npcUuid) + ".yml");
        if (!Files.exists(f)) {
            manifestMissing.add(npcUuid);
            return;
        }
        triggerCache.put(npcUuid, triggersFrom(read(f)));
    }

    @Nonnull
    private static List<TriggerDef> triggersFrom(@Nullable Object raw) {
        List<TriggerDef> out = new ArrayList<>();
        if (raw instanceof Map<?, ?> map && map.get("triggers") instanceof List<?> list) {
            for (Object o : list) {
                if (!(o instanceof Map<?, ?> tm)) continue;
                String id = optStr(tm.get("id"), "");
                if (id.isEmpty()) continue;
                TriggerDef t = new TriggerDef(id, optStr(tm.get("name"), id), optStr(tm.get("type"), "use"));
                t.range = optNum(tm.get("range"), 5f);
                t.cooldown = optNum(tm.get("cooldown"), 0f);
                t.interval = optNum(tm.get("interval"), 2f);
                if (tm.get("rules") instanceof List<?> rl) {
                    for (Object ro : rl) {
                        if (!(ro instanceof Map<?, ?> rm)) continue;
                        String c = optStr(rm.get("condition"), "");
                        if (c.isEmpty()) continue;
                        t.rules.add(new RuleSpec(c, optStr(rm.get("value"), ""), optStr(rm.get("value2"), "")));
                    }
                }
                if (tm.get("groups") instanceof List<?> gl) {
                    for (Object g : gl) {
                        String gn = optStr(g, "").trim();
                        if (!gn.isEmpty() && !t.groups.contains(gn)) t.groups.add(gn);
                    }
                }
                out.add(t);
            }
        }
        return out;
    }

    @Nonnull
    private static String optStr(@Nullable Object o, @Nonnull String def) {
        return o == null ? def : String.valueOf(o);
    }

    private static float optNum(@Nullable Object o, float def) {
        if (o instanceof Number n) return n.floatValue();
        try {
            return Float.parseFloat(String.valueOf(o).trim());
        } catch (RuntimeException e) {
            return def;
        }
    }

    @Nonnull
    private static String safeName(@Nonnull String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '-' || c == '_') b.append(c);
        }
        return b.length() == 0 ? "npc" : b.toString();
    }

    public void load() {
        try {
            Files.createDirectories(profilesDir);
            Files.createDirectories(dialoguesDir);
            Files.createDirectories(nodesDir);
            Files.createDirectories(templatesDir);
            Files.createDirectories(flagsDir);
            Files.createDirectories(varsDir);
            Files.createDirectories(settingsDir);
            Files.createDirectories(triggersDir);
        } catch (IOException e) {
            ((HytaleLogger.Api) LOGGER.at(Level.SEVERE).withCause(e)).log("Could not create data directories under %s", root);
            return;
        }
        writeExamplesIfEmpty();

        Map<String, DialogueTree> loadedDialogues = new ConcurrentHashMap<>();
        Map<String, InteractionProfile> loadedProfiles = new ConcurrentHashMap<>();
        for (Path file : ymlFiles(dialoguesDir)) {
            DialogueTree tree = parseDialogue(file);
            if (tree != null) loadedDialogues.put(tree.id(), tree);
        }
        for (Path file : ymlFiles(profilesDir)) {
            InteractionProfile profile = parseProfile(file);
            if (profile != null) loadedProfiles.put(profile.id(), profile);
        }

        dialogues.clear();
        dialogues.putAll(loadedDialogues);
        profiles.clear();
        profiles.putAll(loadedProfiles);

        LOGGER.at(Level.INFO).log("Loaded %d interaction profile(s) and %d dialogue tree(s)",
            profiles.size(), dialogues.size());
    }

    @Nullable
    public InteractionProfile profile(@Nonnull String id) {
        return profiles.get(id);
    }

    @Nullable
    public DialogueTree dialogue(@Nonnull String id) {
        return dialogues.get(id);
    }

    @Nonnull
    public List<String> profileIds() {
        return new ArrayList<>(new TreeMap<>(profiles).keySet());
    }


    @Nullable
    private InteractionProfile parseProfile(@Nonnull Path file) {
        Object root = read(file);
        if (root == null) return null;
        Params p = new Params(root);
        String id = p.str("id", stem(file));
        String nameplate = p.str("nameplate", "");
        List<Rule> rules = new ArrayList<>();
        for (Object ruleSpec : p.list("rules")) {
            Params rp = new Params(ruleSpec);
            rules.add(new Rule(conditions(rp.list("when")), actions(rp.list("do")), rp.bool("continue", false)));
        }
        return new InteractionProfile(id, nameplate, rules);
    }

    @Nullable
    @SuppressWarnings("unchecked")
    private DialogueTree parseDialogue(@Nonnull Path file) {
        Object root = read(file);
        if (root == null) return null;
        Params p = new Params(root);
        String id = p.str("id", stem(file));
        String start = p.str("start", "");
        Map<String, DialogueNode> nodes = new LinkedHashMap<>();
        if (root instanceof Map<?, ?> top && top.get("nodes") instanceof Map<?, ?> nodeMap) {
            for (Map.Entry<?, ?> entry : nodeMap.entrySet()) {
                nodes.put(String.valueOf(entry.getKey()), parseNode(entry.getValue()));
            }
        }
        if (start.isBlank() && !nodes.isEmpty()) {
            start = nodes.keySet().iterator().next();
        }
        return new DialogueTree(id, start, nodes);
    }

    @Nonnull
    private DialogueNode parseNode(@Nullable Object spec) {
        Params p = new Params(spec);
        String speaker = p.str("speaker", "");
        List<String> lines = p.strList("lines");
        if (lines.isEmpty()) {
            String single = p.str("line", p.str("text", ""));
            if (!single.isBlank()) lines = List.of(single);
        }
        List<DialogueChoice> choices = new ArrayList<>();
        for (Object choiceSpec : p.list("choices")) {
            Params cp = new Params(choiceSpec);
            choices.add(new DialogueChoice(cp.str("text", "..."), conditions(cp.list("when")), actions(cp.list("do"))));
        }
        return new DialogueNode(speaker, lines, choices);
    }

    @Nonnull
    private List<Condition> conditions(@Nonnull List<Object> specs) {
        List<Condition> out = new ArrayList<>();
        for (Object s : specs) out.add(Conditions.build(s));
        return out;
    }

    @Nonnull
    private List<Action> actions(@Nonnull List<Object> specs) {
        List<Action> out = new ArrayList<>();
        for (Object s : specs) out.add(Actions.build(s));
        return out;
    }


    @Nullable
    private Object read(@Nonnull Path file) {
        try (Reader r = Files.newBufferedReader(file)) {
            return new Yaml().load(r);
        } catch (Exception e) {
            ((HytaleLogger.Api) LOGGER.at(Level.WARNING).withCause(e)).log("Failed to parse %s", file.getFileName());
            return null;
        }
    }

    @Nonnull
    private List<Path> ymlFiles(@Nonnull Path dir) {
        List<Path> out = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.yml")) {
            for (Path p : ds) out.add(p);
        } catch (IOException e) {
            ((HytaleLogger.Api) LOGGER.at(Level.WARNING).withCause(e)).log("Could not list %s", dir);
        }
        return out;
    }

    @Nonnull
    private static String stem(@Nonnull Path file) {
        String n = file.getFileName().toString();
        int dot = n.lastIndexOf('.');
        return dot > 0 ? n.substring(0, dot) : n;
    }

    private void writeExamplesIfEmpty() {
        if (!ymlFiles(profilesDir).isEmpty() || !ymlFiles(dialoguesDir).isEmpty()) return;
        try {
            Files.writeString(profilesDir.resolve("greeter.yml"), EXAMPLE_PROFILE);
            Files.writeString(dialoguesDir.resolve("greeter_intro.yml"), EXAMPLE_DIALOGUE);
            LOGGER.at(Level.INFO).log("Wrote example profile 'greeter' + dialogue 'greeter_intro' to %s", root);
        } catch (IOException e) {
            ((HytaleLogger.Api) LOGGER.at(Level.WARNING).withCause(e)).log("Could not write example files");
        }
    }

    private static final String EXAMPLE_PROFILE = """
        # Assigned to an NPC via the editor tool. On F-press, rules run top-down;
        # the first matching rule fires (set `continue: true` to keep going).
        id: greeter
        nameplate: "Village Greeter"
        rules:
          - when: [{ type: always }]
            do:   [{ type: dialogue, tree: greeter_intro }]
        """;

    private static final String EXAMPLE_DIALOGUE = """
        # A dialogue tree. Each node = speaker + lines + choices.
        # A choice's `when` gates visibility; its `do` runs on click (goto / end / side effects).
        id: greeter_intro
        start: hello
        nodes:
          hello:
            speaker: "Greeter"
            lines:
              - "Well met, traveler!"
              - "What brings you to our village?"
            choices:
              - text: "Just passing through."
                do: [{ type: goto, node: farewell }]
              - text: "Got any work?"
                do:
                  - { type: message, text: "The Greeter scratches his chin..." }
                  - { type: goto, node: work }
              - text: "Goodbye."
                do: [{ type: end }]
          work:
            speaker: "Greeter"
            lines: [ "Talk to the blacksmith down the road - he always needs ore." ]
            choices:
              - text: "Thanks."
                do: [{ type: goto, node: farewell }]
          farewell:
            speaker: "Greeter"
            lines: [ "Safe travels!" ]
            choices:
              - text: "(Leave)"
                do: [{ type: end }]
        """;
}
