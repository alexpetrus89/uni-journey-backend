package com.alex.unijourneybackend.modules.course.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;
import java.util.List;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.course.application.query.getprofessorcourses.GetProfessorCoursesQuery;
import com.alex.unijourneybackend.modules.course.application.readmodel.TeachingCourseView;
import com.alex.unijourneybackend.modules.course.web.model.TeachingCourseModel;
import com.alex.unijourneybackend.modules.examination_appeal.web.controller.ProfessorAppealController;

/** Courses taught by the authenticated professor (HAL). */
@RestController
@RequestMapping(path = "/api/v1/teaching/courses")
public class ProfessorCourseController {

    private final QueryBus queryBus;

    public ProfessorCourseController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    @GetMapping
    public ResponseEntity<CollectionModel<TeachingCourseModel>> getCourses(Principal principal) {
        List<TeachingCourseView> courses = queryBus.dispatch(new GetProfessorCoursesQuery(principal.getName()));
        return ResponseEntity.ok(CollectionModel.of(
            courses.stream().map(this::toModel).toList(),
            linkTo(methodOn(ProfessorCourseController.class).getCourses(null)).withSelfRel()));
    }

    private TeachingCourseModel toModel(TeachingCourseView view) {
        TeachingCourseModel model = new TeachingCourseModel(view);
        model.add(linkTo(methodOn(ProfessorAppealController.class).createAppeal(null, null)).withRel(Rels.CREATE_APPEAL));
        return model;
    }
}
