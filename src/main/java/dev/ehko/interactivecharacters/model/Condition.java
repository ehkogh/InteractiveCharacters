package dev.ehko.interactivecharacters.model;

import dev.ehko.interactivecharacters.runtime.IcContext;

@FunctionalInterface
public interface Condition {
    boolean test(IcContext ctx);
}
