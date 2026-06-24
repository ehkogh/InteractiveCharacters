package dev.ehko.interactivecharacters.model;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Map;

public record DialogueTree(@Nonnull String id, @Nonnull String start, @Nonnull Map<String, DialogueNode> nodes) {

    @Nullable
    public DialogueNode node(@Nonnull String nodeId) {
        return nodes.get(nodeId);
    }

    @Nullable
    public DialogueNode startNode() {
        return nodes.get(start);
    }
}
