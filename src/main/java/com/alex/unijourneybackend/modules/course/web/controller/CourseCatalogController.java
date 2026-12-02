package com.alex.unijourneybackend.modules.course.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.hateoas.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.web.Paging;
import com.alex.unijourneybackend.common.web.hateoas.PagedModels;
import com.alex.unijourneybackend.modules.course.application.query.degree_course.GetCoursesQuery;
import com.alex.unijourneybackend.modules.course.application.readmodel.CatalogCourseView;
import com.alex.unijourneybackend.modules.course.web.model.CatalogCourseModel;

/** Public course catalog of a degree course (HAL, paged). */
@RestController
@RequestMapping("/api/v1/course")
public class CourseCatalogController {

    private final QueryBus queryBus;

    public CourseCatalogController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    @GetMapping("/read/public/{degreeCourseName}")
    public ResponseEntity<PagedModel<CatalogCourseModel>> getCoursesByDegreeCourse(
        @PathVariable String degreeCourseName,
        @RequestParam(defaultValue = Paging.DEFAULT_PAGE) int page,
        @RequestParam(defaultValue = "100") int size
    ) {
        PageQuery pageQuery = Paging.of(page, size);
        PageResult<CatalogCourseView> result = queryBus.dispatch(new GetCoursesQuery(pageQuery, degreeCourseName));
        return ResponseEntity.ok(PagedModels.of(
            result.content().stream().map(CatalogCourseModel::new).toList(),
            pageQuery,
            result.totalElements(),
            p -> linkTo(methodOn(CourseCatalogController.class).getCoursesByDegreeCourse(degreeCourseName, p, pageQuery.size())).withSelfRel()));
    }
}
