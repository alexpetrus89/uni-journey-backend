package com.alex.unijourneybackend.modules.course.application.readmodel;

/** A professor an administrator may assign to a course. */
public record AssignableProfessorView(String professorCode, String firstName, String lastName, String username) {}
