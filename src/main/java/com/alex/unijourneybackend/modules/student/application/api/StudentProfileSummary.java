package com.alex.unijourneybackend.modules.student.application.api;

/** The student profile of an account, as shown with the account: register and degree course name. */
public record StudentProfileSummary(String register, String degreeCourse) {}
