package com.alex.unijourneybackend.modules.student.application.readmodel;

import com.alex.unijourneybackend.modules.student.application.api.ExternalDegreeView;

import java.util.UUID;

/** A declaration as the administration sees it, with who made it. */
public record DeclaredDegreeView(UUID studentId, String firstName, String lastName, String username, ExternalDegreeView degree) {}
