package com.alex.unijourneybackend.modules.mfa.infrastructure.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record RecoveryCodeEmbeddable(
    @Column(name = "salt", nullable = false) String salt,
    @Column(name = "code_hash", nullable = false) String codeHash,
    @Column(name = "used_at") Instant usedAt
) {}
