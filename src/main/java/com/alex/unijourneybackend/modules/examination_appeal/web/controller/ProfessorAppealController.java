package com.alex.unijourneybackend.modules.examination_appeal.web.controller;

import java.net.URI;
import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.create.CreateAppealCommand;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.delete.DeleteAppealCommand;
import com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeals.GetProfessorAppealsQuery;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.CreateAppealRequest;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;

import jakarta.validation.Valid;

/**
 * Professor-facing REST endpoints for examination appeals.
 * Authorized via {@code professorUrls} in paths-by-role-mappings.json.
 */
@RestController
@RequestMapping(path = "/api/v1/teaching/appeals")
public class ProfessorAppealController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public ProfessorAppealController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }


    /** Appeals managed by the authenticated professor, with booked students. */
    @GetMapping
    public ResponseEntity<List<ExaminationAppealDto>> getAppeals(Principal principal) {
        return ResponseEntity.ok(queryBus.dispatch(new GetProfessorAppealsQuery(principal.getName())));
    }


    /** Schedules a new appeal for one of the professor's courses. */
    @PostMapping
    public ResponseEntity<ExaminationAppealDto> createAppeal(Principal principal, @Valid @RequestBody CreateAppealRequest request) {
        ExaminationAppealDto dto = commandBus.dispatch(
            new CreateAppealCommand(principal.getName(), request.courseId(), request.date(), request.description()));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(dto.getId()).toUri();
        return ResponseEntity.created(location).body(dto);
    }


    /** Deletes an appeal with no booked students. */
    @DeleteMapping(path = "/{id}")
    public ResponseEntity<Void> deleteAppeal(Principal principal, @PathVariable Long id) {
        commandBus.dispatch(new DeleteAppealCommand(principal.getName(), id));
        return ResponseEntity.noContent().build();
    }


}
