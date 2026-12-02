package com.alex.unijourneybackend.modules.admin.application.readmodel;

import java.time.LocalDate;

public record AdminView(
    String id,
    String username,
    String role,
    String firstName,
    String lastName,
    LocalDate dob,
    Integer age,
    String taxCode,
    String phone,
    String adminCode,
    String street,
    String city,
    String country,
    String zip
) {}

