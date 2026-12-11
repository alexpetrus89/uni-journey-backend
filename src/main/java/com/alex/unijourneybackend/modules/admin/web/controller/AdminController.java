package com.alex.unijourneybackend.modules.admin.web.controller;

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
import org.springframework.web.bind.annotation.PutMapping;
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
import com.alex.unijourneybackend.modules.admin.application.command.delete.DeleteAdminCommand;
import com.alex.unijourneybackend.modules.admin.application.command.permissions.UpdateAdminPermissionsCommand;
import com.alex.unijourneybackend.modules.admin.application.query.getadmins.GetAdminsQuery;
import com.alex.unijourneybackend.modules.admin.application.query.getbyid.GetAdminByIdQuery;
import com.alex.unijourneybackend.modules.admin.application.readmodel.AdminView;
import com.alex.unijourneybackend.modules.admin.web.dto.AdminPermissionsRequest;
import com.alex.unijourneybackend.modules.admin.web.dto.NewAdminRequest;
import com.alex.unijourneybackend.modules.admin.web.model.AdminModel;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.admin.web.mapper.AdminRegistrationMapper;

import jakarta.validation.Valid;

/**
 * Admin management, for the super admin only (AdminAreaAuthorizationManager): paged list, each item
 * links to itself and, unless it is the super admin, to {@code update-permissions} and {@code delete}.
 */
@RestController
@RequestMapping(path = "/api/v1/admins")
@PreAuthorize("hasRole('ADMIN')")  // second line of defence besides paths-by-role-mappings.json
public class AdminController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;
    private final AdminRegistrationMapper mapper;

    public AdminController(CommandBus commandBus, QueryBus queryBus, AdminRegistrationMapper mapper) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
        this.mapper = mapper;
    }

    @GetMapping
    public ResponseEntity<PagedModel<AdminModel>> getAll(
        @RequestParam(defaultValue = Paging.DEFAULT_PAGE) int page,
        @RequestParam(defaultValue = Paging.DEFAULT_SIZE) int size
    ) {
        PageQuery pageQuery = Paging.of(page, size);
        PageResult<AdminView> result = queryBus.dispatch(new GetAdminsQuery(pageQuery));
        return ResponseEntity.ok(PagedModels.of(
            result.content().stream().map(this::toModel).toList(),
            pageQuery,
            result.totalElements(),
            p -> linkTo(methodOn(AdminController.class).getAll(p, pageQuery.size())).withSelfRel()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdminModel> getById(@PathVariable UserId id) {
        return ResponseEntity.ok(toModel(queryBus.dispatch(new GetAdminByIdQuery(id))));
    }

    /**
     * Creates the account without password: the new admin chooses it from the e-mailed link. The
     * response links to it ({@code self}, also in the Location header).
     */
    @PostMapping
    public ResponseEntity<EntityModel<RegistrationResult>> register(@Valid @RequestBody NewAdminRequest request) {
        RegistrationResult result = commandBus.dispatch(mapper.toCommand(request));
        EntityModel<RegistrationResult> model = EntityModel.of(result, linkTo(methodOn(AdminController.class).getById(new UserId(result.id()))).withSelfRel());
        return ResponseEntity.created(model.getRequiredLink("self").toUri()).body(model);
    }

    /** Every panel the admin may use from now on (not the super admin's: 403 SUPER_ADMIN_PROTECTED). */
    @PutMapping("/{id}/permissions")
    public ResponseEntity<AdminModel> updatePermissions(@PathVariable UserId id, @Valid @RequestBody AdminPermissionsRequest request) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(new UpdateAdminPermissionsCommand(id, request.permissions()))));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UserId id) {
        commandBus.dispatch(new DeleteAdminCommand(id));
        return ResponseEntity.noContent().build();
    }

    private AdminModel toModel(AdminView view) {
        UserId id = new UserId(view.id());
        AdminModel model = new AdminModel(view);
        model.add(linkTo(methodOn(AdminController.class).getById(id)).withSelfRel());
        // the super admin's profile stays, with every permission: no link to change it
        if (!view.superAdmin()) {
            model.add(linkTo(methodOn(AdminController.class).updatePermissions(id, null)).withRel(Rels.UPDATE_PERMISSIONS));
            model.add(linkTo(methodOn(AdminController.class).delete(id)).withRel(Rels.DELETE));
        }
        return model;
    }


}
