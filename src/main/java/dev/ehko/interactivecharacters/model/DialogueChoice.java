package dev.ehko.interactivecharacters.model;

import dev.ehko.interactivecharacters.runtime.IcContext;

import javax.annotation.Nonnull;
import java.util.List;

public record DialogueChoice(@Nonnull String text, @Nonnull List<Condition> when, @Nonnull List<Action> actions) {

    public boolean visible(@Nonnull IcContext ctx) {
        for (Condition c : when) {
            if (!c.test(ctx)) return false;
        }
        return true;
    }
}
