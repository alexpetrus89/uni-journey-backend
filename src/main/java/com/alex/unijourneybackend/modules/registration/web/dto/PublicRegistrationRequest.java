package com.alex.unijourneybackend.modules.registration.web.dto;

import java.time.LocalDate;

import com.alex.unijourneybackend.common.validation.annotation.ValidBirthDate;
import com.alex.unijourneybackend.common.validation.annotation.ValidCountry;
import com.alex.unijourneybackend.common.validation.annotation.ValidTaxCode;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.web.dto.request.ExternalDegreeRequest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Public registration form. Shape checks only: nothing here may depend on what is already
 * registered (no unique e-mail / tax code checks), and there is no password, which is chosen
 * when the e-mail link is opened ({@link ActivationRequest}).
 */
public record PublicRegistrationRequest(

    @NotBlank(message = "E-mail is mandatory")
    @Size(min = 4, max = 50, message = "E-mail must be between {min} and {max} characters")
    @Email
    String username,

    @NotBlank(message = "First name is mandatory")
    @Size(min = 2, max = User.NAME_MAX_LENGTH, message = "First name must be between {min} and {max} characters")
    String firstName,

    @NotBlank(message = "Last name is mandatory")
    @Size(min = 2, max = User.NAME_MAX_LENGTH, message = "Last name must be between {min} and {max} characters")
    String lastName,

    @NotNull(message = "Date of birth is mandatory")
    @ValidBirthDate
    LocalDate dob,

    @NotBlank(message = "Tax code is mandatory")
    @ValidTaxCode
    String taxCode,

    @NotBlank(message = "Street is mandatory")
    String street,

    @NotBlank(message = "City is mandatory")
    String city,

    @Size(max = Address.COUNTRY_MAX_LENGTH, message = "Country must be at most {max} characters")
    @ValidCountry
    String country,

    @NotBlank(message = "Zip code is mandatory")
    @Pattern(regexp = Address.POSTCODE_REGEX, message = Address.POSTCODE_MESSAGE)
    String zip,

    @NotBlank(message = "Phone number is mandatory")
    @Pattern(regexp = PhoneNumber.REGEX, message = PhoneNumber.FORMAT_MESSAGE)
    String phone,

    @NotNull(message = "Role is mandatory")
    RoleType role,

    // Students only.
    @Size(max = 100, message = "Degree course is too long")
    String degreeCourse,

    // Students only; null: the first curriculum of the degree course, if it has any.
    @Size(max = 100, message = "Curriculum must be at most {max} characters")
    String curriculum,

    // Students only.
    @Size(max = 20, message = "Ordering is too long")
    String ordering,

    // Professors only: the one-time code issued by an administrator.
    @Size(max = 32, message = "Invitation code is too long")
    String invitationCode,

    // Students of a master's degree course only: the bachelor's degree they hold.
    @Valid
    ExternalDegreeRequest externalDegree
) {}
