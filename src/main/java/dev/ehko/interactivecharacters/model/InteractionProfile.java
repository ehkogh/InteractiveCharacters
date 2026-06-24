package dev.ehko.interactivecharacters.model;

import dev.ehko.interactivecharacters.runtime.IcContext;

import javax.annotation.Nonnull;
import java.util.List;

public record InteractionProfile(@Nonnull String id, @Nonnull String nameplate, @Nonnull List<Rule> rules) {

    public void run(@Nonnull IcContext ctx) {
        for (Rule rule : rules) {
            if (rule.matches(ctx)) {
                rule.run(ctx);
                if (!rule.continueAfter()) return;
            }
        }
    }
}
