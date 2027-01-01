package com.alex.unijourneybackend.modules.degree_course.domain.enums;

public enum DegreeType {

    BACHELOR("Bachelor's Degree", 1),
    MASTER("Master's Degree", 2),
    /** Five years in one, entered with a school diploma: a degree of the same level as a master's ("laurea magistrale a ciclo unico"). */
    SINGLE_CYCLE("Single-cycle Master's Degree", 2),
    PHD("PhD", 3);

    private final String displayName;
    private final int level;

    DegreeType(String displayName, int level) {
        this.displayName = displayName;
        this.level = level;
    }

    public String getDisplayName() { return displayName; }

    public int getLevel() { return level; }

    /** A master's degree, in two years after a bachelor or in five. */
    public boolean isSecondLevel() { return level == 2; }


}
