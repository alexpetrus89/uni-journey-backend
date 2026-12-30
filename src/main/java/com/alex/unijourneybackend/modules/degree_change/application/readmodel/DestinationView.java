package com.alex.unijourneybackend.modules.degree_change.application.readmodel;

import java.util.UUID;

/** A degree course the student may ask to move to. Its curricula: {@code GET /api/v1/curricula?degreeCourse=name}. */
public record DestinationView(UUID id, String name) {}
