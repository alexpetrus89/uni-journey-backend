package com.alex.unijourneybackend.modules.student.web.controller;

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
import com.alex.unijourneybackend.modules.student.application.command.delete.DeleteStudentCommand;
import com.alex.unijourneybackend.modules.student.application.query.getbyid.GetStudentByIdQuery;
import com.alex.unijourneybackend.modules.student.application.query.getstudents.GetStudentsQuery;
import com.alex.unijourneybackend.modules.student.web.dto.response.StudentResponse;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;
import com.alex.unijourneybackend.modules.user.web.dto.response.RegistrationResponse;
import com.alex.unijourneybackend.modules.user.web.mapper.RegistrationMapper;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;


@RestController
@RequestMapping(path = "api/v1/students")
@PreAuthorize("hasRole('ADMIN')")  // seconda difesa oltre a paths-by-role-mappings.json
public class StudentController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final RegistrationMapper mapper;

    public StudentController(
        CommandBus commandBus,
        QueryBus queryBus,
        RegistrationMapper mapper
    ) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.mapper = mapper;
    }

    @Operation(summary = "Retrieve all students")
    @GetMapping
    public ResponseEntity<PageResult<StudentResponse>> getAll(
        @RequestParam int page,
        @RequestParam int size
    ) {
        PageQuery query = new PageQuery(page, size);
        return ResponseEntity.ok(queryBus.dispatch(new GetStudentsQuery(query)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<StudentResponse> getById(@PathVariable UserId id) {
        return ResponseEntity.ok(queryBus.dispatch(new GetStudentByIdQuery(id)));
    }

    @PostMapping
    public ResponseEntity<RegistrationResponse> register(
        @Valid @RequestBody RegistrationRequest request
    ) {
        RegistrationResponse response = commandBus.dispatch(mapper.toStudentCommand(request));
        URI location = ServletUriComponentsBuilder
            .fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(response.id())
            .toUri();

        return ResponseEntity.created(location).body(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UserId id) {
        commandBus.dispatch(new DeleteStudentCommand(id));
        return ResponseEntity.noContent().build();
    }


}
