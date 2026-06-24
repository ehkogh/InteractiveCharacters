package dev.ehko.interactivecharacters.model;

import java.util.ArrayList;
import java.util.List;

public final class TriggerDef {

    public String id = "";
    public String name = "";
    public String type = "use";
    public float range = 5f;
    public float cooldown = 0f;
    public float interval = 2f;
    public final List<RuleSpec> rules = new ArrayList<>();
    public final List<String> groups = new ArrayList<>();

    public TriggerDef() {
    }

    public TriggerDef(String id, String name, String type) {
        this.id = id;
        this.name = name;
        this.type = type;
    }

    public boolean isProximity() {
        return "proximity".equals(type);
    }

    public boolean isLoop() {
        return "loop".equals(type);
    }
}
