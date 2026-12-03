package com.alex.unijourneybackend.modules.user.domain.model;

import java.time.LocalDate;
import java.util.Set;

import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

public record UserSnapshot(
    UserId id,
    String username,
    String firstName,
    String lastName,
    LocalDate dob,
    TaxCode taxCode,
    PhoneNumber phoneNumber,
    Set<RoleType> roles,

    Address address,
    CredentialsSnapshot credentials,
    boolean deleted
) { }
