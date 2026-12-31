package com.alex.unijourneybackend.modules.degree_change.domain.service;

import java.util.Map;

import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;

/** Which year of course the recognised CFU suggest to start from. A suggestion: the professor decides. */
public final class EntryYear {

    /** As the Politecnico di Bari asks for (D.R. 279/2026): 18 CFU for the second year of a bachelor's degree, 42 for the third. */
    private static final Map<Integer, Integer> BACHELOR = Map.of(2, 18, 3, 42);

    private EntryYear() {}

    /** Year of course -> recognised CFU that suggest it. Empty where nothing suggests a year. */
    public static Map<Integer, Integer> thresholds(DegreeType level) {
        return level == DegreeType.BACHELOR ? BACHELOR : Map.of();
    }
}
