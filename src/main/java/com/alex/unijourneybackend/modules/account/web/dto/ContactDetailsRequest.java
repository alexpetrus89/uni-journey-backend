package com.alex.unijourneybackend.modules.account.web.dto;

/**
 * Body of {@code PUT /api/v1/me/account/contact}. Validation is on the command (the bus validates
 * it), so the rules live in one place.
 */
public record ContactDetailsRequest(String street, String zipCode, String city, String country, String phone) {}
