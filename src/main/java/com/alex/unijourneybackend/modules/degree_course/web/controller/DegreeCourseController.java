package com.alex.unijourneybackend.modules.degree_course.web.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.degree_course.application.query.catalog.DegreeCourseCatalog;
import com.alex.unijourneybackend.modules.degree_course.application.query.catalog.GetDegreeCourseCatalogQuery;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.web.dto.DegreeCourseDto;

@RestController
@RequestMapping("/api/v1/degree-course")
public class DegreeCourseController {

    private final QueryBus queryBus;

    public DegreeCourseController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    @GetMapping("/catalog")
    public ResponseEntity<List<DegreeCourseDto>> getCatalog() {
        DegreeCourseCatalog catalog = queryBus.dispatch(new GetDegreeCourseCatalogQuery());
        return ResponseEntity.ok(catalog
            .degreeCourses()
            .stream()
            .map(e -> new DegreeCourseDto(new DegreeCourseId(e.id()), e.name(), e.graduationClass(), e.duration()))
            .toList());
    }


}
