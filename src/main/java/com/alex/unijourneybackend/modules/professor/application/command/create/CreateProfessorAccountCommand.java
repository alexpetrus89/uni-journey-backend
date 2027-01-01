package com.alex.unijourneybackend.modules.professor.application.command.create;

import java.time.LocalDate;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.common.validation.annotation.ValidBirthDate;
import com.alex.unijourneybackend.common.validation.annotation.ValidCountry;
import com.alex.unijourneybackend.common.validation.annotation.ValidTaxCode;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * An admin creates a professor ({@code POST /api/v1/professors}). No password: the professor
 * chooses it from the link sent by e-mail, so the admin never knows it.
 */
public record CreateProfessorAccountCommand(

    @NotBlank(message = "username is required")
    @Size(min = 4, max = 50, message = "username must be between 4 and 50 characters")
    @Email
    String username,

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
) implements Command<RegistrationResult>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", username);
    }
}
