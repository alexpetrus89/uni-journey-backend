package com.alex.unijourneybackend.modules.student.application.command.register;

import java.time.LocalDate;
import java.util.Map;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.common.validation.PasswordCarrier;
import com.alex.unijourneybackend.common.validation.annotation.ValidBirthDate;
import com.alex.unijourneybackend.common.validation.annotation.ValidCountry;
import com.alex.unijourneybackend.common.validation.annotation.ValidTaxCode;
import com.alex.unijourneybackend.modules.password_policy.application.validation.ValidPassword;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterStudentCommand(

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
    String phone,

    @NotBlank(message = "Degree course is required")
    String degreeCourse,

    // null: the first curriculum of the degree course, if it has any
    String curriculum,

    @NotBlank(message = "ordering is required")
    String ordering,

    // the bachelor's degree of another university, for a master; null: none
    ExternalDegree externalDegree
) implements Command<RegistrationResult>, PasswordCarrier, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", username);
    }

    @Override
    public Map<String, String> auditDetails() {
        return Map.of("degreeCourse", String.valueOf(degreeCourse));
    }


    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getConfirm() {
        return confirm;
    }
}
