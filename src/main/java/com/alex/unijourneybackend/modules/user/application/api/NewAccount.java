package com.alex.unijourneybackend.modules.user.application.api;

import java.time.LocalDate;

/**
 * Data of a new account, as entered at registration (raw password: it is encoded on creation).
 * A null password means the account is created by an administrator: the holder chooses it from a
 * link sent by e-mail.
 */
public record NewAccount(
    String username,
    String password,
    String firstName,
    String lastName,
    LocalDate dob,
    String taxCode,
    String street,
    String city,
    String country,
    String zip,
    String phone
) {

    @Override
    public String toString() {   // never log the password
        return "NewAccount[username=" + username + "]";
    }
}
