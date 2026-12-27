package com.alex.unijourneybackend.modules.mfa.domain.model;

/** Result of a second-factor attempt; a refused one must be saved too (it counts). */
public enum VerificationOutcome { ACCEPTED, WRONG, LOCKED, NOT_ENROLLED }
