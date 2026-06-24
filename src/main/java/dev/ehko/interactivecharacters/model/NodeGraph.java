package dev.ehko.interactivecharacters.model;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NodeGraph {

    private final List<Node> nodes;
    private final Map<String, Node> byId = new LinkedHashMap<>();

    public NodeGraph(@Nonnull List<Node> nodes) {
        this.nodes = nodes;
        for (Node n : nodes) byId.putIfAbsent(n.id, n);
    }

    public boolean isEmpty() {
        return nodes.isEmpty();
    }

    @Nonnull
    public List<Node> nodes() {
        return nodes;
    }

    @Nullable
    public Node node(@Nullable String id) {
        return id == null ? null : byId.get(id);
    }

    @Nullable
    public Node start() {
        return nodes.isEmpty() ? null : nodes.get(0);
    }
}
