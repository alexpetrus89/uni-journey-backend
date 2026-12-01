package com.alex.unijourneybackend.modules.professor.web.dto.response;

import java.time.Instant;

/** {@code code}: da consegnare al professore; non e' recuperabile in un secondo momento. */
public record ProfessorInvitationResponse(String code, String email, Instant expiresAt) {}
