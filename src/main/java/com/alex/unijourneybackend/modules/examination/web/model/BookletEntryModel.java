package com.alex.unijourneybackend.modules.examination.web.model;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryView;

/** HAL representation of a booklet entry. */
@Relation(itemRelation = "examination", collectionRelation = "examinations")
public class BookletEntryModel extends RepresentationModel<BookletEntryModel> {

    private final String courseName;
    private final Integer courseCfu;
    private final Integer grade;
    private final boolean withHonors;
    private final LocalDate date;
    private final String degreeCourseName;
    private final String recognizedFrom;
    private final List<BookletEntryView.ModuleEntry> modules;

    public BookletEntryModel(BookletEntryView view) {
        this.courseName = view.courseName();
        this.courseCfu = view.courseCfu();
        this.grade = view.grade();
        this.withHonors = view.withHonors();
        this.date = view.date();
        this.degreeCourseName = view.degreeCourseName();
        this.recognizedFrom = view.recognizedFrom();
        this.modules = view.modules();
    }

    public String getCourseName() { return courseName; }
    public Integer getCourseCfu() { return courseCfu; }
    public Integer getGrade() { return grade; }
    public boolean isWithHonors() { return withHonors; }
    public LocalDate getDate() { return date; }
    public String getDegreeCourseName() { return degreeCourseName; }
    /** The exams of a previous career the entry was recognised from. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public String getRecognizedFrom() { return recognizedFrom; }
    /** For an integrated course, the modules whose grades made up the entry. */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public List<BookletEntryView.ModuleEntry> getModules() { return modules; }


}
