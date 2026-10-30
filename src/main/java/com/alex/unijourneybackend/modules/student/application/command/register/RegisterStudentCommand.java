package com.alex.unijourneybackend.modules.student.application.command.register;

import java.time.LocalDate;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.common.validation.PasswordCarrier;
import com.alex.unijourneybackend.common.validation.annotation.UniqueTaxCode;
import com.alex.unijourneybackend.common.validation.annotation.UniqueUsername;
import com.alex.unijourneybackend.common.validation.annotation.ValidBirthDate;
import com.alex.unijourneybackend.common.validation.annotation.ValidCountry;
import com.alex.unijourneybackend.common.validation.annotation.ValidPassword;
import com.alex.unijourneybackend.common.validation.annotation.ValidTaxCode;
import com.alex.unijourneybackend.modules.user.web.dto.response.RegistrationResponse;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterStudentCommand(

    @NotBlank(message = "username is required")
    @Size(min = 4, max = 50, message = "username must be between 4 and 50 characters")
    @Email
    @UniqueUsername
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
    @UniqueTaxCode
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
    @Pattern(regexp = "\\d{5}", message = "ZIP code must be 5 digits")
    String zip,

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "\\+?\\d{9,15}", message = "Phone number is invalid")
    String phone,

    @NotBlank(message = "Degree course is required")
    String degreeCourse,

    @NotBlank(message = "ordering is required")
    String ordering
) implements Command<RegistrationResponse>, PasswordCarrier {

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getConfirm() {
        return confirm;
    }
}
