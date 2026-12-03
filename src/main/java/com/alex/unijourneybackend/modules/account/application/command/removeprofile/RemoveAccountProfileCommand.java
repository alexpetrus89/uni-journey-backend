package com.alex.unijourneybackend.modules.account.application.command.removeprofile;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** An administrator removes a profile of another account (never the last one: 409 LAST_PROFILE). */
public record RemoveAccountProfileCommand(
    @NotBlank String actorUsername,
    @NotNull UserId accountId,
    @NotNull RoleType role
) implements Command<AccountView> {}
