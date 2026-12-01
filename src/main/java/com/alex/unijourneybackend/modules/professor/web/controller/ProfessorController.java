package com.alex.unijourneybackend.modules.professor.web.controller;

import java.net.URI;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.professor.application.command.delete.DeleteProfessorCommand;
import com.alex.unijourneybackend.modules.professor.application.query.getbyid.GetProfessorByIdQuery;
import com.alex.unijourneybackend.modules.professor.application.query.getprofessors.GetProfessorsQuery;
import com.alex.unijourneybackend.modules.professor.web.dto.ProfessorResponse;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;
import com.alex.unijourneybackend.modules.user.web.dto.response.RegistrationResponse;
import com.alex.unijourneybackend.modules.user.web.mapper.RegistrationMapper;

import jakarta.validation.Valid;

@RestController
@RequestMapping(path = "api/v1/professors")
@PreAuthorize("hasRole('ADMIN')")  // seconda difesa oltre a paths-by-role-mappings.json
public class ProfessorController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final RegistrationMapper mapper;

    public ProfessorController(
        CommandBus commandBus,
        QueryBus queryBus,
        RegistrationMapper mapper
    ) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.mapper = mapper;
    }

    @GetMapping
    public ResponseEntity<PageResult<ProfessorResponse>> getAll(
        @RequestParam int page,
        @RequestParam int size
    ) {
        PageQuery query = new PageQuery(page, size);
        return ResponseEntity.ok(queryBus.dispatch(new GetProfessorsQuery(query)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProfessorResponse> getById(@PathVariable UserId id) {
        return ResponseEntity.ok(queryBus.dispatch(new GetProfessorByIdQuery(id)));
    }

    @PostMapping
    public ResponseEntity<RegistrationResponse> register(
        @Valid @RequestBody RegistrationRequest request
    ) {
        RegistrationResponse response = commandBus.dispatch(mapper.toProfessorCommand(request));
        URI location = ServletUriComponentsBuilder
            .fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(response.id())
            .toUri();

        return ResponseEntity.created(location).body(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UserId id) {
        commandBus.dispatch(new DeleteProfessorCommand(id));
        return ResponseEntity.noContent().build();
    }


}
