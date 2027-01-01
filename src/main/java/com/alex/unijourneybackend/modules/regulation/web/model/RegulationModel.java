package com.alex.unijourneybackend.modules.regulation.web.model;

import java.time.MonthDay;
import java.time.format.DateTimeFormatter;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.regulation.application.readmodel.RegulationView;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

/** HAL representation of a regulation: {@code edit} and {@code delete} while it has not begun. */
@Relation(itemRelation = "regulation", collectionRelation = "regulations")
public class RegulationModel extends RepresentationModel<RegulationModel> {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");

    private final Regulation regulation;
    private final RegulationView view;

    public RegulationModel(RegulationView view) {
        this.view = view;
        this.regulation = view.regulation();
    }

    public int getFirstYear() { return regulation.firstYear().startYear(); }
    public String getAcademicYear() { return regulation.firstYear().toString(); }
    public RegulationView.State getState() { return view.state(); }
    public long getVersion() { return view.version(); }
    public String getFirstSemesterEnd() { return day(regulation.firstSemesterEnd()); }
    public String getSecondSemesterEnd() { return day(regulation.secondSemesterEnd()); }
    public int getSecondYearEntryCfu() { return regulation.secondYearEntryCfu(); }
    public int getThirdYearEntryCfu() { return regulation.thirdYearEntryCfu(); }
    public int getYearCfuTolerance() { return regulation.yearCfuTolerance(); }
    public int getBachelorFreeChoiceCfu() { return regulation.bachelorFreeChoiceCfu(); }
    public int getMasterFreeChoiceCfu() { return regulation.masterFreeChoiceCfu(); }
    public int getBachelorMaxExams() { return regulation.bachelorMaxExams(); }
    public int getMasterMaxExams() { return regulation.masterMaxExams(); }
    public int getSingleCycleFreeChoiceCfu() { return regulation.singleCycleFreeChoiceCfu(); }
    public int getSingleCycleMaxExams() { return regulation.singleCycleMaxExams(); }
    public int getModuleValidityYears() { return regulation.moduleValidityYears(); }
    public boolean isInternshipRequired() { return regulation.internshipRequired(); }

    private static String day(MonthDay day) { return DAY.format(day); }
}
