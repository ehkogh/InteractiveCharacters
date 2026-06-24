package dev.ehko.interactivecharacters.model;

public final class RuleSpec {

    public String condition = "";
    public String value = "";
    public String value2 = "";

    public RuleSpec() {
    }

    public RuleSpec(String condition, String value, String value2) {
        this.condition = condition;
        this.value = value;
        this.value2 = value2;
    }
}
