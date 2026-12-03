package com.alex.unijourneybackend.modules.user.application.api;

import java.time.LocalDate;

/** Data of a new account, as entered at registration (raw password: it is encoded on creation). */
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
