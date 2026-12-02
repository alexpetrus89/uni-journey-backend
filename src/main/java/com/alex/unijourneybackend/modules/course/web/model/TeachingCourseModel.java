package com.alex.unijourneybackend.modules.course.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.course.application.readmodel.TeachingCourseView;

/** A course of the professor, with the {@code create-appeal} link. */
@Relation(itemRelation = "course", collectionRelation = "courses")
public class TeachingCourseModel extends RepresentationModel<TeachingCourseModel> {

    private final TeachingCourseView view;

    public TeachingCourseModel(TeachingCourseView view) {
        this.view = view;
    }

    public String getId() { return view.id(); }
    public String getName() { return view.name(); }
    public Integer getCfu() { return view.cfu(); }
    public Integer getYearOfStudy() { return view.yearOfStudy(); }
    public String getDegreeCourseName() { return view.degreeCourseName(); }
}
