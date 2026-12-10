package com.alex.unijourneybackend.modules.examination.web.model;

import java.time.LocalDate;
import java.util.List;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryView;
import com.alex.unijourneybackend.modules.examination.application.readmodel.PartialExamView;

/** HAL representation of an integrated course in progress (some modules passed). */
@Relation(itemRelation = "partialExam", collectionRelation = "partialExams")
public class PartialExamModel extends RepresentationModel<PartialExamModel> {

    private final PartialExamView view;

    public PartialExamModel(PartialExamView view) {
        this.view = view;
    }

    public String getCourseId() { return view.courseId(); }
    public String getCourseName() { return view.courseName(); }
    public Integer getCourseCfu() { return view.courseCfu(); }
    public String getDegreeCourseName() { return view.degreeCourseName(); }
    public List<BookletEntryView.ModuleEntry> getPassedModules() { return view.passedModules(); }
    public List<PartialExamView.MissingModule> getMissingModules() { return view.missingModules(); }
    public String getAcademicYear() { return view.academicYear(); }
    public LocalDate getValidUntil() { return view.validUntil(); }
    public boolean isLapsed() { return view.lapsed(); }
}
