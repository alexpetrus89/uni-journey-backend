package com.alex.unijourneybackend.modules.course.web.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.course.application.query.professor.GetProfessorCoursesQuery;
import com.alex.unijourneybackend.modules.course.web.dto.TeachingCourseResponse;

/** Courses taught by the authenticated professor. */
@RestController
@RequestMapping(path = "/api/v1/teaching/courses")
public class ProfessorCourseController {

    private final QueryBus queryBus;

    public ProfessorCourseController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    @GetMapping
    public ResponseEntity<List<TeachingCourseResponse>> getCourses(Principal principal) {
        return ResponseEntity.ok(queryBus.dispatch(new GetProfessorCoursesQuery(principal.getName())));
    }


}
