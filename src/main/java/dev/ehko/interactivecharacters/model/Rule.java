package dev.ehko.interactivecharacters.model;

import dev.ehko.interactivecharacters.runtime.IcContext;

import javax.annotation.Nonnull;
import java.util.List;

public record Rule(@Nonnull List<Condition> when, @Nonnull List<Action> actions, boolean continueAfter) {

    public boolean matches(@Nonnull IcContext ctx) {
        for (Condition c : when) {
            if (!c.test(ctx)) return false;
        }
        return true;
    }

    public void run(@Nonnull IcContext ctx) {
        for (Action a : actions) {
            a.run(ctx);
        }
    }
}
