package com.alex.unijourneybackend.modules.examination_appeal.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;

import org.springframework.hateoas.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.web.Paging;
import com.alex.unijourneybackend.common.web.hateoas.PagedModels;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.create.CreateAppealCommand;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.delete.DeleteAppealCommand;
import com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeals.ProfessorAppealFilter;
import com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeal.GetProfessorAppealQuery;
import com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeals.GetProfessorAppealsQuery;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.CreateAppealRequest;
import com.alex.unijourneybackend.modules.examination_appeal.web.model.AppealModel;
import com.alex.unijourneybackend.modules.examination_appeal.web.model.AppealModelAssembler;

import jakarta.validation.Valid;

/**
 * Professor-facing examination appeal endpoints (HAL). Authorized via {@code professorUrls} in
 * paths-by-role-mappings.json. Each appeal links to itself and, when allowed, to {@code delete}
 * and {@code outcomes}; the list is paged and filtered server-side.
 */
@RestController
@RequestMapping(path = "/api/v1/teaching/appeals")
public class ProfessorAppealController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final AppealModelAssembler assembler;

    public ProfessorAppealController(CommandBus commandBus, QueryBus queryBus, AppealModelAssembler assembler) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.assembler = assembler;
    }

    /** One page of the professor's appeals: {@code filter} = UPCOMING, TO_GRADE or ALL. */
    @GetMapping
    public ResponseEntity<PagedModel<AppealModel>> getAppeals(
        Principal principal,
        @RequestParam(defaultValue = "ALL") ProfessorAppealFilter filter,
        @RequestParam(defaultValue = Paging.DEFAULT_PAGE) int page,
        @RequestParam(defaultValue = Paging.DEFAULT_SIZE) int size
    ) {
        PageQuery pageQuery = Paging.of(page, size);
        PageResult<AppealView> result = queryBus.dispatch(new GetProfessorAppealsQuery(principal.getName(), filter, pageQuery));
        return ResponseEntity.ok(PagedModels.of(
            result.content().stream().map(assembler::toProfessorModel).toList(),
            pageQuery,
            result.totalElements(),
            p -> linkTo(methodOn(ProfessorAppealController.class).getAppeals(null, filter, p, pageQuery.size())).withSelfRel()));
    }

    /** A single appeal managed by the professor, with its booked students. */
    @GetMapping(path = "/{id}")
    public ResponseEntity<AppealModel> getAppeal(Principal principal, @PathVariable Long id) {
        return ResponseEntity.ok(assembler.toProfessorModel(queryBus.dispatch(new GetProfessorAppealQuery(principal.getName(), id))));
    }

    /** Schedules a new appeal for one of the professor's courses. */
    @PostMapping
    public ResponseEntity<AppealModel> createAppeal(Principal principal, @Valid @RequestBody CreateAppealRequest request) {
        AppealView created = commandBus.dispatch(
            new CreateAppealCommand(principal.getName(), request.courseId(), request.moduleId(), request.date(), request.description()));
        AppealModel model = assembler.toProfessorModel(created);
        return ResponseEntity.created(model.getRequiredLink("self").toUri()).body(model);
    }

    /** Deletes an appeal with no booked students. */
    @DeleteMapping(path = "/{id}")
    public ResponseEntity<Void> deleteAppeal(Principal principal, @PathVariable Long id) {
        commandBus.dispatch(new DeleteAppealCommand(principal.getName(), id));
        return ResponseEntity.noContent().build();
    }
}
