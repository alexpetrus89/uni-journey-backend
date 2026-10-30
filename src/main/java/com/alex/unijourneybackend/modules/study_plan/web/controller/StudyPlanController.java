package com.alex.unijourneybackend.modules.study_plan.web.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.study_plan.application.command.SwapCourseCommand;
import com.alex.unijourneybackend.modules.study_plan.application.query.GetAvailableCoursesQuery;
import com.alex.unijourneybackend.modules.study_plan.application.query.GetStudyPlanQuery;
import com.alex.unijourneybackend.modules.study_plan.web.dto.SwapCoursesRequest;
import com.alex.unijourneybackend.modules.study_plan.web.dto.response.StudyPlanResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/study-plan")
public class StudyPlanController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public StudyPlanController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }


    /**
     * GET /api/v1/study-plan
     * Restituisce il piano di studi dello studente autenticato.
     */
    @GetMapping
    public ResponseEntity<StudyPlanResponse> getStudyPlan(Principal principal) {
        return ResponseEntity.ok(queryBus.dispatch(new GetStudyPlanQuery(principal.getName())));
    }


    /**
     * GET /api/v1/study-plan/courses?degreeCourse=X
     * Restituisce i corsi disponibili per un dato corso di laurea,
     * esclusi quelli già nel piano dello studente.
     */
    @GetMapping("/courses")
    public ResponseEntity<List<StudyPlanResponse.CourseDto>> getAvailableCourses(
        @RequestParam String degreeCourse,
        Principal principal
    ) {
        return ResponseEntity.ok(queryBus.dispatch(new GetAvailableCoursesQuery(principal.getName(), degreeCourse)));
    }


    /**
     * PUT /api/v1/study-plan/swap
     * Sostituisce un corso nel piano dello studente autenticato.
     */
    @PutMapping("/swap")
    public ResponseEntity<StudyPlanResponse> swapCourse(
        @Valid @RequestBody SwapCoursesRequest request,
        Principal principal
    ) {
        var command = new SwapCourseCommand(
            principal.getName(),
            request.courseToRemove(),
            request.degreeCourseOfCourseToRemove(),
            request.courseToAdd(),
            request.degreeCourseOfCourseToAdd()
        );
        StudyPlanResponse result = commandBus.dispatch(command).studyPlan();
        return ResponseEntity.ok(result);
    }

}