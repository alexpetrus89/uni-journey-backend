package com.alex.unijourneybackend.modules.course.web.model;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.course.application.readmodel.CatalogCourseView;

@Relation(itemRelation = "course", collectionRelation = "courses")
public class CatalogCourseModel extends RepresentationModel<CatalogCourseModel> {

    private final CatalogCourseView view;

    public CatalogCourseModel(CatalogCourseView view) {
        this.view = view;
    }

    public String getName() { return view.name(); }
    public String getType() { return view.type(); }
    public Integer getCfu() { return view.cfu(); }
    public Integer getYearOfStudy() { return view.yearOfStudy(); }
    public boolean isMandatoryCourse() { return view.mandatoryCourse(); }
    public String getDegreeCourseName() { return view.degreeCourseName(); }
    public CatalogCourseView.Professor getProfessor() { return view.professor(); }
    /** The modules of an integrated course, each with its professor; absent for a plain course. */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public List<CatalogCourseView.Module> getModules() { return view.modules(); }
}
