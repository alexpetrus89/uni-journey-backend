package com.alex.unijourneybackend.modules.professor.application.command.register;

import java.time.LocalDate;

import com.alex.unijourneybackend.common.validation.PasswordCarrier;
import com.alex.unijourneybackend.common.validation.annotation.ValidBirthDate;
import com.alex.unijourneybackend.common.validation.annotation.ValidCountry;
import com.alex.unijourneybackend.common.validation.annotation.ValidTaxCode;
import com.alex.unijourneybackend.modules.password_policy.application.validation.ValidPassword;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Data and chosen password of a professor's public registration: the payload of
 * {@link RegisterInvitedProfessorCommand} (an admin creates professors with
 * {@code CreateProfessorAccountCommand}, without password).
 */
public record RegisterProfessorCommand(

    @NotBlank(message = "username is required")
    @Size(min = 4, max = 50, message = "username must be between 4 and 50 characters")
    @Email
    String username,

    @NotBlank(message = "Password is required")
    @ValidPassword
    String password,

    @NotBlank(message = "Password confirmation is required")
    String confirm,

    @NotBlank(message = "First name is required")
    String firstName,

    @NotBlank(message = "Last name is required")
    String lastName,

    @NotNull(message = "Date of birth is required")
    @ValidBirthDate
    LocalDate dob,

    @NotBlank(message = "Tax code is required")
    @ValidTaxCode
    String taxCode,

    @NotBlank(message = "Street is required")
    String street,

    @NotBlank(message = "City is required")
    String city,

    @NotBlank(message = "Country is required")
    @ValidCountry
    String country,

    @NotBlank(message = "ZIP code is required")
    @Pattern(regexp = Address.POSTCODE_REGEX, message = Address.POSTCODE_MESSAGE)
    String zip,

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = PhoneNumber.REGEX, message = PhoneNumber.FORMAT_MESSAGE)
    String phone
) implements PasswordCarrier {


    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getConfirm() {
        return confirm;
    }
}
