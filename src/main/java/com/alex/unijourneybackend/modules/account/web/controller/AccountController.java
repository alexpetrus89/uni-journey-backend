package com.alex.unijourneybackend.modules.account.web.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.security.Principal;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

import org.springframework.hateoas.CollectionModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alex.unijourneybackend.common.application.bus.command.CommandBus;
import com.alex.unijourneybackend.common.application.bus.query.QueryBus;
import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.account.application.command.addprofile.AddAccountProfileCommand;
import com.alex.unijourneybackend.modules.account.application.command.removeprofile.RemoveAccountProfileCommand;
import com.alex.unijourneybackend.modules.account.application.command.resetpassword.ResetAccountPasswordCommand;
import com.alex.unijourneybackend.modules.account.application.command.unlock.UnlockAccountCommand;
import com.alex.unijourneybackend.modules.account.application.query.getaccount.GetAccountQuery;
import com.alex.unijourneybackend.modules.account.application.query.getlocked.GetLockedAccountsQuery;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.account.application.readmodel.LockedAccountView;
import com.alex.unijourneybackend.modules.account.web.dto.AccountProfileRequest;
import com.alex.unijourneybackend.modules.account.web.model.AccountModel;
import com.alex.unijourneybackend.modules.account.web.model.LockedAccountModel;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.web.dto.request.ExternalDegreeRequest;

import jakarta.validation.Valid;

/**
 * Accounts and their profiles for administrators (HAL). Writes on the administrator's own account
 * answer 403 SELF_ACTION_FORBIDDEN.
 */
@RestController
@RequestMapping(path = "/api/v1/accounts")
@PreAuthorize("hasRole('ADMIN')")  // second line of defence besides paths-by-role-mappings.json
public class AccountController {

    private final CommandBus commandBus;
    private final QueryBus queryBus;

    public AccountController(CommandBus commandBus, QueryBus queryBus) {
        this.commandBus = commandBus;
        this.queryBus = queryBus;
    }

    /** Accounts locked by wrong passwords, most recent first. */
    @GetMapping("/locked")
    public ResponseEntity<CollectionModel<LockedAccountModel>> getLockedAccounts(Principal principal) {
        List<LockedAccountModel> items = queryBus.dispatch(new GetLockedAccountsQuery(nameOf(principal))).stream()
            .map(AccountController::toModel)
            .toList();
        return ResponseEntity.ok(CollectionModel.of(items,
            linkTo(methodOn(AccountController.class).getLockedAccounts(null)).withSelfRel()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AccountModel> getAccount(@PathVariable UserId id, Principal principal) {
        return ResponseEntity.ok(toModel(queryBus.dispatch(new GetAccountQuery(nameOf(principal), id))));
    }

    /** {@code role}: STUDENT (body with degreeCourseName, ordering), PROFESSOR or ADMIN (no body or {}). */
    @PostMapping("/{id}/profiles/{role}")
    public ResponseEntity<AccountModel> addProfile(
        @PathVariable UserId id,
        @PathVariable String role,
        @Valid @RequestBody(required = false) AccountProfileRequest body,
        Principal principal
    ) {
        AccountView view = commandBus.dispatch(new AddAccountProfileCommand(
            nameOf(principal), id, parse(role),
            body == null ? null : body.degreeCourseName(),
            body == null ? null : body.curriculum(),
            body == null ? null : body.ordering(),
            body == null ? null : ExternalDegreeRequest.toDomain(body.externalDegree())));
        AccountModel model = toModel(view);
        return ResponseEntity.created(model.getRequiredLink("self").toUri()).body(model);
    }

    @DeleteMapping("/{id}/profiles/{role}")
    public ResponseEntity<AccountModel> removeProfile(@PathVariable UserId id, @PathVariable String role, Principal principal) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(new RemoveAccountProfileCommand(nameOf(principal), id, parse(role)))));
    }

    /** Lifts the lock left by wrong passwords (403 on one's own account). */
    @PostMapping("/{id}/unlock")
    public ResponseEntity<AccountModel> unlock(@PathVariable UserId id, Principal principal) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(new UnlockAccountCommand(nameOf(principal), id))));
    }

    /** Voids the password, ends the sessions and e-mails the holder a link to choose another (403 on one's own account). */
    @PostMapping("/{id}/password-reset")
    public ResponseEntity<AccountModel> resetPassword(@PathVariable UserId id, Principal principal) {
        return ResponseEntity.ok(toModel(commandBus.dispatch(new ResetAccountPasswordCommand(nameOf(principal), id))));
    }

    private static LockedAccountModel toModel(LockedAccountView view) {
        UserId id = new UserId(view.id());
        LockedAccountModel model = new LockedAccountModel(view);
        model.add(linkTo(methodOn(AccountController.class).getAccount(id, null)).withRel("account"));
        if (view.canUnlock())
            model.add(linkTo(methodOn(AccountController.class).unlock(id, null)).withRel(Rels.UNLOCK));
        return model;
    }

    private AccountModel toModel(AccountView view) {
        UserId id = new UserId(view.id());
        AccountModel model = new AccountModel(view);
        model.add(linkTo(methodOn(AccountController.class).getAccount(id, null)).withSelfRel());
        for (RoleType role : view.addable())
            model.add(linkTo(methodOn(AccountController.class).addProfile(id, role.name(), null, null))
                .withRel(Rels.ADD_PROFILE_PREFIX + role.name().toLowerCase(Locale.ROOT)));
        for (RoleType role : view.removable())
            model.add(linkTo(methodOn(AccountController.class).removeProfile(id, role.name(), null))
                .withRel(Rels.REMOVE_PROFILE_PREFIX + role.name().toLowerCase(Locale.ROOT)));
        if (view.canUnlock())
            model.add(linkTo(methodOn(AccountController.class).unlock(id, null)).withRel(Rels.UNLOCK));
        if (view.canResetPassword())
            model.add(linkTo(methodOn(AccountController.class).resetPassword(id, null)).withRel(Rels.RESET_PASSWORD));
        return model;
    }

    private static RoleType parse(String role) {
        return RoleType.parse(role).orElseThrow(() -> new NoSuchElementException("Unknown profile '%s'.".formatted(role)));
    }

    private static String nameOf(Principal principal) {
        return principal == null ? null : principal.getName();
    }
}
