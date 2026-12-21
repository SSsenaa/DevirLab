package com.devirlab.domain;

/** Domain model enumeration: ResourceType. The label is the Turkish name shown on the pages. */
public enum ResourceType {
    GITHUB_REPOSITORY("GitHub deposu"),
    DEMO("Demo"),
    DOCUMENTATION("Doküman"),
    OTHER("Diğer");

    private final String label;

    ResourceType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
