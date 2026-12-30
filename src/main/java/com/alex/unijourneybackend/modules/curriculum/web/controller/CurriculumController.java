package com.alex.unijourneybackend.modules.curriculum.web.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.curriculum.application.query.getcurricula.GetCurriculaQuery;
import com.alex.unijourneybackend.modules.curriculum.application.readmodel.CurriculumView;

/** The curricula to choose from when enrolling. Public: the registration needs them before there is an account. */
@RestController
@RequestMapping("/api/v1/curricula")
public class CurriculumController {

    private final QueryBus queryBus;

    public CurriculumController(QueryBus queryBus) {
        this.queryBus = queryBus;
    }

    /** Empty for a degree course without curricula: its students get all its courses. */
    @GetMapping
    public ResponseEntity<List<CurriculumView>> getByDegreeCourse(@RequestParam String degreeCourse) {
        return ResponseEntity.ok(queryBus.dispatch(new GetCurriculaQuery(degreeCourse)));
    }
}
