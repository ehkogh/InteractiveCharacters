package dev.ehko.interactivecharacters.model;

import javax.annotation.Nonnull;
import java.util.List;

public record DialogueNode(@Nonnull String speaker, @Nonnull List<String> lines, @Nonnull List<DialogueChoice> choices) {
}
