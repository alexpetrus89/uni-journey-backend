package com.alex.unijourneybackend.modules.regulation.web.dto;

import java.time.MonthDay;

import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.validation.constraints.NotNull;

/**
 * A whole regulation. The days are written {@code MM-dd}; the limits of each number are in {@link Regulation}.
 *
 * @param firstYear the calendar year in which its first academic year begins; read only when the regulation is added
 * @param singleCycleFreeChoiceCfu null from a page opened before these two existed: the limit of the law, as in the migration
 * @param version   the version read, for a change
 */
public record RegulationRequest(
    Integer firstYear,
    @NotNull @JsonFormat(pattern = "MM-dd") MonthDay firstSemesterEnd,
    @NotNull @JsonFormat(pattern = "MM-dd") MonthDay secondSemesterEnd,
    @NotNull Integer secondYearEntryCfu,
    @NotNull Integer thirdYearEntryCfu,
    @NotNull Integer yearCfuTolerance,
    @NotNull Integer bachelorFreeChoiceCfu,
    @NotNull Integer masterFreeChoiceCfu,
    @NotNull Integer bachelorMaxExams,
    @NotNull Integer masterMaxExams,
    Integer singleCycleFreeChoiceCfu,
    Integer singleCycleMaxExams,
    @NotNull Boolean internshipRequired,
    @NotNull Integer moduleValidityYears,
    Long version
) {

    public Regulation toRegulation(int year) {
        return new Regulation(new AcademicYear(year), firstSemesterEnd, secondSemesterEnd, secondYearEntryCfu, thirdYearEntryCfu, yearCfuTolerance,
            bachelorFreeChoiceCfu, masterFreeChoiceCfu, bachelorMaxExams, masterMaxExams,
            singleCycleFreeChoiceCfu == null ? Regulation.LAW_MASTER_FREE_CHOICE : singleCycleFreeChoiceCfu,
            singleCycleMaxExams == null ? Regulation.LAW_SINGLE_CYCLE_EXAMS : singleCycleMaxExams, internshipRequired, moduleValidityYears);
    }
}
