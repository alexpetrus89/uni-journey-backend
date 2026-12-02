package com.alex.unijourneybackend.modules.study_plan.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.study_plan.application.readmodel.StudyPlanCourseView;

/** A course of the plan (link {@code replace}) or a swap candidate (link {@code swap}). */
@Relation(itemRelation = "course", collectionRelation = "courses")
public class StudyPlanCourseModel extends RepresentationModel<StudyPlanCourseModel> {

    private final String name;
    private final String degreeCourse;
    private final Integer cfu;
    private final Integer yearOfStudy;
    private final boolean mandatoryCourse;
    private final String type;

    public StudyPlanCourseModel(StudyPlanCourseView view) {
        this.name = view.name();
        this.degreeCourse = view.degreeCourse();
        this.cfu = view.cfu();
        this.yearOfStudy = view.yearOfStudy();
        this.mandatoryCourse = view.mandatoryCourse();
        this.type = view.type();
    }

    public String getName() { return name; }
    public String getDegreeCourse() { return degreeCourse; }
    public Integer getCfu() { return cfu; }
    public Integer getYearOfStudy() { return yearOfStudy; }
    public boolean isMandatoryCourse() { return mandatoryCourse; }
    public String getType() { return type; }
}
