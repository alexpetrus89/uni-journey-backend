package com.alex.unijourneybackend.modules.account.application.command.updatecontact;

import com.alex.unijourneybackend.common.application.audit.AuditTarget;
import com.alex.unijourneybackend.common.application.audit.Audited;
import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.account.application.readmodel.MyAccountView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * {@code PUT /api/v1/me/account/contact}: the holder changes address and phone. There is no field
 * for name, date of birth, tax code or profile codes: they cannot be changed this way.
 */
public record UpdateMyContactDetailsCommand(
    @NotBlank
    String username,

    @NotBlank(message = "Street is required")
    @Size(max = Address.STREET_MAX_LENGTH, message = "Street must be at most {max} characters")
    String street,

    @NotBlank(message = "ZIP code is required")
    @Pattern(regexp = Address.POSTCODE_REGEX, message = Address.POSTCODE_MESSAGE)
    String zipCode,

    @NotBlank(message = "City is required")
    @Size(max = Address.CITY_MAX_LENGTH, message = "City must be at most {max} characters")
    String city,

    @NotBlank(message = "Country is required")
    @Size(max = Address.COUNTRY_MAX_LENGTH, message = "Country must be at most {max} characters")
    String country,

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = PhoneNumber.REGEX, message = PhoneNumber.FORMAT_MESSAGE)
    String phone
) implements Command<MyAccountView>, Audited {

    @Override
    public AuditTarget auditTarget() {
        return AuditTarget.of("ACCOUNT", username);
    }


}
