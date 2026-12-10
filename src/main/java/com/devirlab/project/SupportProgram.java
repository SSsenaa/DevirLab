package com.devirlab.project;

import java.util.Arrays;
import java.util.List;

/**
 * Competition or support program a project took part in (e.g. TEKNOFEST, TÜBİTAK 2209-A).
 * Implementation detail of the Project attribute "supportPrograms", not a domain model class:
 * a fixed list of values, separate from Category (the project type), because a
 * Graduation Project can also be a TÜBİTAK 2209-A project.
 */
public enum SupportProgram {
    BAP("BAP"),
    TEKNOFEST("TEKNOFEST"),
    TUBITAK_2209_A("TÜBİTAK 2209-A"),
    TUBITAK_2209_B("TÜBİTAK 2209-B"),
    OTHER("Diğer");

    private final String label;

    SupportProgram(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Labels in display order ("Diğer" last). */
    public static List<String> labels() {
        return Arrays.stream(values()).map(SupportProgram::getLabel).toList();
    }
}
