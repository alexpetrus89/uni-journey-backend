package com.alex.unijourneybackend.modules.examination.web.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.modules.examination.application.command.acceptgrade.AcceptGradeCommand;
import com.alex.unijourneybackend.modules.examination.application.command.acceptgrade.AcceptGradeHandler;
import com.alex.unijourneybackend.modules.examination.application.query.getstudentbooklet.GetStudentBookletHandler;
import com.alex.unijourneybackend.modules.examination.application.query.getstudentbooklet.GetStudentBookletQuery;
import com.alex.unijourneybackend.modules.examination.web.dto.response.ExaminationResponse;

/**
 * Student-facing REST endpoints for examinations (booklet).
 * Professor/admin endpoints are intentionally out of scope here.
 */
@RestController
@RequestMapping(path = "/api/v1/examination")
public class ExaminationController {

    private final GetStudentBookletHandler getStudentBookletHandler;
    private final AcceptGradeHandler acceptGradeHandler;

    public ExaminationController(
        GetStudentBookletHandler getStudentBookletHandler,
        AcceptGradeHandler acceptGradeHandler
    ) {
        this.getStudentBookletHandler = getStudentBookletHandler;
        this.acceptGradeHandler = acceptGradeHandler;
    }


    /**
     * Returns the authenticated student's booklet.
     */
    @GetMapping(path = "/booklet")
    public ResponseEntity<List<ExaminationResponse>> getBooklet(Principal principal) {
        return ResponseEntity.ok(getStudentBookletHandler.handle(new GetStudentBookletQuery(principal.getName())));
    }


    /**
     * Accepts the passing grade of a graded outcome: registers the
     * examination in the booklet and marks the outcome as resolved.
     * All examination data is derived server-side from the outcome itself.
     */
    @PostMapping(path = "/from-outcome/{outcomeId}")
    public ResponseEntity<ExaminationResponse> acceptGrade(Principal principal, @PathVariable Long outcomeId) {
        return ResponseEntity.ok(acceptGradeHandler.handle(new AcceptGradeCommand(principal.getName(), outcomeId)));
    }


}
