package com.alex.unijourneybackend.modules.professor.application.readmodel;

import java.time.LocalDate;


public record ProfessorView(
    String id,
    String username,
    String firstName,
    String lastName,
    LocalDate dob,
    Integer age,
    String taxCode,
    String phone,
    String professorCode,
    String street,
    String city,
    String country,
    String zip
) {}

