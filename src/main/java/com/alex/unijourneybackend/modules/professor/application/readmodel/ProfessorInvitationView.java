package com.alex.unijourneybackend.modules.professor.application.readmodel;

import java.time.Instant;

/** {@code code}: da consegnare al professore; non e' recuperabile in un secondo momento. */
public record ProfessorInvitationView(String code, String email, Instant expiresAt) {}
