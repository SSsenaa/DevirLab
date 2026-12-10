package com.devirlab.access;

/** What a viewer may see of a project (TASK-23). */
public enum ProjectAccess {
    /** The project is hidden from this viewer. */
    NONE,
    /** Only basic information: title, year, category, academic unit, owner. */
    BASIC,
    /** Everything, including summary, purpose and the experience record. */
    FULL
}
