package com.alex.unijourneybackend.modules.regulation;

import java.time.MonthDay;
import java.util.List;

import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.regulation.application.api.RegulationDirectory;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

public final class RegulationFixtures {

    private RegulationFixtures() {}

    /** The rules the code had before the regulations: V42 writes the same row. */
    public static Regulation initial() { return initialFrom(2000); }

    public static Regulation initialFrom(int year) {
        return new Regulation(new AcademicYear(year), MonthDay.of(1, 8), MonthDay.of(6, 11), 18, 42, 6, 12, 8, 20, 12, 8, 30, true, 1);
    }

    /** Another university, or the same one some years later: every threshold differs. */
    public static Regulation another(int year) {
        return new Regulation(new AcademicYear(year), MonthDay.of(12, 18), MonthDay.of(5, 28), 30, 75, 12, 18, 12, 18, 11, 10, 28, false, 2);
    }

    public static RegulationDirectory directory(Regulation... regulations) {
        return year -> Regulation.inForceIn(year, List.of(regulations));
    }
}
