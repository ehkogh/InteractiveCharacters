package dev.ehko.interactivecharacters.runtime;

import javax.annotation.Nonnull;

public interface DialogueControl {

    void goTo(@Nonnull String nodeId);

    void end();
}
