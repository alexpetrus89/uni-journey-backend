package com.alex.unijourneybackend.modules.registration.application.query.getpending;

import com.alex.unijourneybackend.common.application.bus.query.Query;
import com.alex.unijourneybackend.modules.registration.domain.model.RegistrationData;

/** The data of the registration that an activation link confirms. */
public record GetPendingRegistrationQuery(String token) implements Query<RegistrationData> {

    @Override
    public String toString() {   // the token is a credential
        return "GetPendingRegistrationQuery[token=***]";
    }
}
