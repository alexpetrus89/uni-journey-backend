package com.alex.unijourneybackend.modules.student.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.student.application.command.delete.DeleteStudentCommand;
import com.alex.unijourneybackend.modules.student.application.query.getstudents.GetStudentsQuery;
import com.alex.unijourneybackend.modules.student.application.query.getbyid.GetStudentByIdQuery;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudentView;
import com.alex.unijourneybackend.modules.student.web.model.StudentModel;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;
import com.alex.unijourneybackend.modules.student.web.mapper.StudentRegistrationMapper;

import jakarta.validation.Valid;

/** Student management for administrators (HAL): paged list, each item links to itself and to {@code delete}. */
@RestController
@RequestMapping(path = "/api/v1/students")
@PreAuthorize("hasRole('ADMIN')")  // second line of defence besides paths-by-role-mappings.json
public class StudentController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final StudentRegistrationMapper mapper;

    public StudentController(CommandBus commandBus, QueryBus queryBus, StudentRegistrationMapper mapper) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.mapper = mapper;
    }

    @GetMapping
    public ResponseEntity<PagedModel<StudentModel>> getAll(
        @RequestParam(defaultValue = Paging.DEFAULT_PAGE) int page,
        @RequestParam(defaultValue = Paging.DEFAULT_SIZE) int size
    ) {
        PageQuery pageQuery = Paging.of(page, size);
        PageResult<StudentView> result = queryBus.dispatch(new GetStudentsQuery(pageQuery));
        return ResponseEntity.ok(PagedModels.of(
            result.content().stream().map(this::toModel).toList(),
            pageQuery,
            result.totalElements(),
            p -> linkTo(methodOn(StudentController.class).getAll(p, pageQuery.size())).withSelfRel()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<StudentModel> getById(@PathVariable UserId id) {
        return ResponseEntity.ok(toModel(queryBus.dispatch(new GetStudentByIdQuery(id))));
    }

    /** Creates the account; the response links to it ({@code self}, also in the Location header). */
    @PostMapping
    public ResponseEntity<EntityModel<RegistrationResult>> register(@Valid @RequestBody RegistrationRequest request) {
        RegistrationResult result = commandBus.dispatch(mapper.toCommand(request));
        EntityModel<RegistrationResult> model = EntityModel.of(result,
            linkTo(methodOn(StudentController.class).getById(new UserId(result.id()))).withSelfRel());
        return ResponseEntity.created(model.getRequiredLink("self").toUri()).body(model);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UserId id) {
        commandBus.dispatch(new DeleteStudentCommand(id));
        return ResponseEntity.noContent().build();
    }

    private StudentModel toModel(StudentView view) {
        UserId id = new UserId(view.id());
        StudentModel model = new StudentModel(view);
        model.add(linkTo(methodOn(StudentController.class).getById(id)).withSelfRel());
        model.add(linkTo(methodOn(StudentController.class).delete(id)).withRel(Rels.DELETE));
        return model;
    }
}
