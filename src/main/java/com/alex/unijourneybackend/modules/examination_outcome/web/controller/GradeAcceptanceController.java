package com.alex.unijourneybackend.modules.examination_outcome.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.examination.web.controller.ExaminationController;
import com.alex.unijourneybackend.modules.examination_outcome.web.model.GradeAcceptanceModel;
import com.alex.unijourneybackend.modules.examination_outcome.application.command.acceptgrade.AcceptGradeCommand;

/**
 * The student accepts a passing outcome, which becomes a booklet entry. Same URL as before, under
 * the booklet; the use case belongs to the outcome module, which depends on the booklet and not
 * the other way round.
 */
@RestController
@RequestMapping(path = "/api/v1/examination")
public class GradeAcceptanceController {

    private final CommandBus commandBus;

    public GradeAcceptanceController(CommandBus commandBus) {
        this.commandBus = commandBus;
    }

    /**
     * Registers a passing outcome in the booklet (for a module of an integrated course: as a module
     * result, and the course once every module is passed); the response links back to the booklet.
     */
    @PostMapping(path = "/from-outcome/{outcomeId}")
    public ResponseEntity<GradeAcceptanceModel> acceptGrade(Principal principal, @PathVariable Long outcomeId) {
        GradeAcceptanceModel model = new GradeAcceptanceModel(commandBus.dispatch(new AcceptGradeCommand(principal.getName(), outcomeId)));
        model.add(linkTo(methodOn(ExaminationController.class).getBooklet(null, null)).withRel(Rels.BOOKLET));
        return ResponseEntity.ok(model);
    }
}
