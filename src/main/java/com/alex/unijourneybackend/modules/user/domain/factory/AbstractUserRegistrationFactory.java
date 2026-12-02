package com.alex.unijourneybackend.modules.user.domain.factory;


import com.alex.unijourneybackend.modules.password_policy.domain.policy.PasswordRuleEngine;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.port.PasswordEncoderPort;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;

public abstract class AbstractUserRegistrationFactory<U extends User> {

    protected Address buildAddress(String street, String city, String country, String zip) {
        return new Address(street, city, country, zip);
    }

    protected TaxCode buildTaxCode(String taxCode) {
        return new TaxCode(taxCode);
    }

    protected PhoneNumber buildPhone(String phone) {
        return new PhoneNumber(phone);
    }

    protected U initializeCredentials(
        U user,
        String phone,
        PasswordEncoderPort encoder,
        PasswordRuleEngine ruleEngine,
        String password
    ) {
        user.changePhone(buildPhone(phone));
        user.encodePassword(encoder, ruleEngine, password);
        return user;
    }


}
