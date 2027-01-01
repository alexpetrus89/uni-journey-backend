package com.alex.unijourneybackend.modules.student.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.UUID;

import org.springframework.hateoas.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.student.application.command.externaldegree.DecideExternalDegreeCommand;
import com.alex.unijourneybackend.modules.student.application.query.externaldegree.GetExternalDegreesQuery;
import com.alex.unijourneybackend.modules.student.application.readmodel.DeclaredDegreeView;
import com.alex.unijourneybackend.modules.student.domain.enums.DeclarationStatus;
import com.alex.unijourneybackend.modules.student.web.dto.DegreeRejectionRequest;
import com.alex.unijourneybackend.modules.student.web.dto.DegreeVerificationRequest;
import com.alex.unijourneybackend.modules.student.web.model.ExternalDegreeModel;

import jakarta.validation.Valid;

/** The administration checks the degrees of other universities declared by the students (HAL, panel of the students). */
@RestController
@RequestMapping("/api/v1/students")
@PreAuthorize("hasRole('ADMIN')")
public class ExternalDegreeController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public ExternalDegreeController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }

    @GetMapping("/external-degrees")
    public ResponseEntity<PagedModel<ExternalDegreeModel>> getAll(
        @RequestParam(defaultValue = Paging.DEFAULT_PAGE) int page,
        @RequestParam(defaultValue = Paging.DEFAULT_SIZE) int size
    ) {
        PageQuery pageQuery = Paging.of(page, size);
        PageResult<DeclaredDegreeView> result = queryBus.dispatch(new GetExternalDegreesQuery(pageQuery));
        return ResponseEntity.ok(PagedModels.of(
            result.content().stream().map(ExternalDegreeController::toModel).toList(),
            pageQuery,
            result.totalElements(),
            p -> linkTo(methodOn(ExternalDegreeController.class).getAll(p, pageQuery.size())).withSelfRel()));
    }

    @PostMapping("/{id}/external-degree/verification")
    public ResponseEntity<ExternalDegreeModel> verify(@PathVariable UUID id, @Valid @RequestBody DegreeVerificationRequest request) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(DecideExternalDegreeCommand.verify(id, request.version()))));
    }

    @PostMapping("/{id}/external-degree/rejection")
    public ResponseEntity<ExternalDegreeModel> reject(@PathVariable UUID id, @Valid @RequestBody DegreeRejectionRequest request) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(new DecideExternalDegreeCommand(id, request.version(), request.reasons()))));
    }

    /** Links built from the base path: reading never invokes the command handler. */
    private static ExternalDegreeModel toModel(DeclaredDegreeView view) {
        ExternalDegreeModel model = new ExternalDegreeModel(view);
        if (view.degree().status() == DeclarationStatus.DECLARED) {
            var degree = linkTo(ExternalDegreeController.class).slash(view.studentId()).slash("external-degree");
            model.add(degree.slash("verification").withRel(Rels.APPROVE), degree.slash("rejection").withRel(Rels.REJECT));
        }
        return model;
    }
}
