package com.alex.unijourneybackend.modules.user.web.dto.request;

import java.time.LocalDate;

import com.alex.unijourneybackend.common.validation.PasswordCarrier;
import com.alex.unijourneybackend.modules.user.application.validation.UniqueTaxCode;
import com.alex.unijourneybackend.modules.user.application.validation.UniqueUsername;
import com.alex.unijourneybackend.common.validation.annotation.ValidBirthDate;
import com.alex.unijourneybackend.common.validation.annotation.ValidCountry;
import com.alex.unijourneybackend.modules.password.application.validation.ValidPassword;
import com.alex.unijourneybackend.common.validation.annotation.ValidTaxCode;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.web.validation.StudentDataRequired;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@StudentDataRequired
public record RegistrationRequest(

    @NotBlank(message = "Username is mandatory")
    @Size(min = 4, max = 50, message = "Username must be between {min} and {max} characters")
    @Email
    @UniqueUsername
    String username,

    @NotBlank(message = "Password is mandatory")
    @Size(min = 8, max = 30, message = "Password must be between 8 and 30 characters")
    @ValidPassword
    String password,

    @NotBlank(message = "Password confirmation is mandatory")
    @Size(min = 8, max = 30, message = "Password confirmation must be between 8 and 30 characters")
    String confirm,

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
    @Pattern(regexp = "\\d{5}", message = "ZIP code must be 5 digits")
    String zip,

    @NotBlank(message = "Phone number is mandatory")
    @Pattern(regexp = PhoneNumber.REGEX, message = PhoneNumber.FORMAT_MESSAGE)
    String phone,

    @NotNull(message = "Role is mandatory")
    RoleType role,

    /** Obbligatorio solo per role = STUDENT (vedi {@link StudentDataRequired}). */
    String degreeCourse,

    /** Obbligatorio solo per role = STUDENT (vedi {@link StudentDataRequired}). */
    String ordering,

    /**
     * Codice monouso emesso da un admin, usato solo dalla registrazione pubblica con role = PROFESSOR.
     * L'obbligo e' imposto da RegisterInvitedProfessorCommand, non qui: lo stesso DTO serve anche
     * all'admin che crea un professore da POST /api/v1/professors, senza invito.
     */
    @Size(max = 32, message = "Invitation code is too long")
    String invitationCode
) implements PasswordCarrier {

    @Override public String getPassword() { return password; }
    @Override public String getConfirm() { return confirm; }
}
