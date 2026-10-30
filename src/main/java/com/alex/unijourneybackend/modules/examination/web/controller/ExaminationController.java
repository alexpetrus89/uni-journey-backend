package com.alex.unijourneybackend.modules.examination.web.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.examination.application.command.acceptgrade.AcceptGradeCommand;
import com.alex.unijourneybackend.modules.examination.application.query.getstudentbooklet.GetStudentBookletQuery;
import com.alex.unijourneybackend.modules.examination.web.dto.response.ExaminationResponse;

/**
 * Student-facing REST endpoints for examinations (booklet).
 * Professor/admin endpoints are intentionally out of scope here.
 */
@RestController
@RequestMapping(path = "/api/v1/examination")
public class ExaminationController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public ExaminationController(
        CommandBus commandBus,
        QueryBus queryBus
    ) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }

    /**
     * Returns the authenticated student's booklet.
     */
    @GetMapping(path = "/booklet")
    public ResponseEntity<List<ExaminationResponse>> getBooklet(Principal principal) {
        return ResponseEntity.ok(queryBus.dispatch(new GetStudentBookletQuery(principal.getName())));
    }


    /**
     * Accepts the passing grade of a graded outcome: registers the
     * examination in the booklet and marks the outcome as resolved.
     * All examination data is derived server-side from the outcome itself.
     */
    @PostMapping(path = "/from-outcome/{outcomeId}")
    public ResponseEntity<ExaminationResponse> acceptGrade(Principal principal, @PathVariable Long outcomeId) {
        return ResponseEntity.ok(commandBus.dispatch(new AcceptGradeCommand(principal.getName(), outcomeId)));
    }


}
