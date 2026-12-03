package com.alex.unijourneybackend.modules.account.web.dto;

/** Body of {@code PUT /api/v1/accounts/{id}/password}; rules are checked on the command. */
public record SetPasswordRequest(String password) {

    @Override
    public String toString() {
        return "SetPasswordRequest[password=***]";
    }
}
