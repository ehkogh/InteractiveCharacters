package dev.ehko.interactivecharacters.model;

import dev.ehko.interactivecharacters.runtime.IcContext;

@FunctionalInterface
public interface Action {
    void run(IcContext ctx);
}
