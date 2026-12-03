package com.alex.unijourneybackend.modules.user.application.readmodel;

import java.util.List;

import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

/**
 * The roles of an account after one of its profiles changed:
 * {@code {"roles": ["ROLE_PROFESSOR", "ROLE_STUDENT"]}} (sorted ADMIN, PROFESSOR, STUDENT).
 */
public record AccountRolesView(List<String> roles) {

    public static AccountRolesView of(User account) {
        return new AccountRolesView(RoleType.authoritiesOf(account.getRoles()));
    }
}
