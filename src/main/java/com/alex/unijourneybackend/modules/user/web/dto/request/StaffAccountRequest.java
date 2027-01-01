package com.alex.unijourneybackend.modules.user.web.dto.request;

import java.time.LocalDate;

import com.alex.unijourneybackend.common.validation.annotation.ValidBirthDate;
import com.alex.unijourneybackend.common.validation.annotation.ValidCountry;
import com.alex.unijourneybackend.common.validation.annotation.ValidTaxCode;
import com.alex.unijourneybackend.modules.user.application.validation.UniqueTaxCode;
import com.alex.unijourneybackend.modules.user.application.validation.UniqueUsername;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * An administrator creates a professor or another administrator ({@code POST /api/v1/professors},
 * {@code POST /api/v1/admins}). No password: the new holder chooses it from the link sent by e-mail,
 * so the administrator never knows it.
 */
public record StaffAccountRequest(

    @NotBlank(message = "Username is mandatory")
    @Size(min = 4, max = 50, message = "Username must be between {min} and {max} characters")
    @Email
    @UniqueUsername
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
    @UniqueTaxCode
    @ValidTaxCode
    String taxCode,

    @NotBlank(message = "Street is mandatory")
    @Size(max = Address.STREET_MAX_LENGTH, message = "Street must be at most {max} characters")
    String street,

    @NotBlank(message = "City is mandatory")
    @Size(max = Address.CITY_MAX_LENGTH, message = "City must be at most {max} characters")
    String city,

    @NotBlank(message = "Country is mandatory")
    @Size(max = Address.COUNTRY_MAX_LENGTH, message = "Country must be at most {max} characters")
    @ValidCountry
    String country,

    @NotBlank(message = "Zip code is mandatory")
    @Pattern(regexp = Address.POSTCODE_REGEX, message = Address.POSTCODE_MESSAGE)
    String zip,

    @NotBlank(message = "Phone number is mandatory")
    @Pattern(regexp = PhoneNumber.REGEX, message = PhoneNumber.FORMAT_MESSAGE)
    String phone
) {}
