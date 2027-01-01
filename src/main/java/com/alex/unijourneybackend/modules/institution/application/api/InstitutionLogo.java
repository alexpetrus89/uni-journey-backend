package com.alex.unijourneybackend.modules.institution.application.api;

/** The logo, ready to be sent or drawn. */
public record InstitutionLogo(String mediaType, byte[] content) {}
