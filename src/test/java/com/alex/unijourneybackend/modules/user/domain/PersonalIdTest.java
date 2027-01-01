package com.alex.unijourneybackend.modules.user.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.validation.validator.TaxCodeValidator;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ForeignDocument;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PersonalId;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.AddressEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.PersonalIdEmbeddable;

class PersonalIdTest {

    @Test
    void theSameDocumentWrittenInTwoWaysIsTheSamePerson() {
        PersonalId typed = PersonalId.parse(" passport fr 12-ab 345 67 ");

        assertThat(typed).isEqualTo(new ForeignDocument(ForeignDocument.Kind.PASSPORT, "FR", "12AB34567"));
        assertThat(typed.value()).isEqualTo("PASSPORT FR 12AB34567");
        assertThat(PersonalId.parse(typed.value())).isEqualTo(typed);
        assertThat(typed).isNotEqualTo(PersonalId.parse("PASSPORT BE 12AB34567"));
        assertThat(PersonalId.parse("rssmra80e15h501z")).isEqualTo(new TaxCode("RSSMRA80E15H501Z"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "RSSMRA80E15H501", "PASSPORT IT AB1234567", "PASSPORT XX AB1234567", "VISA FR AB1234567", "PASSPORT FR 12", "PASSPORT FR 12_4567" })
    void whatIdentifiesNobodyIsRefused(String text) {
        assertThatThrownBy(() -> PersonalId.parse(text)).isInstanceOf(DomainValidationException.class);
        assertThat(PersonalId.tryParse(text)).isEmpty();
    }

    @Test
    void theRequestAcceptsTheCanonicalForms() {
        TaxCodeValidator validator = new TaxCodeValidator();
        assertThat(validator.isValid("RSSMRA80E15H501Z", null)).isTrue();
        assertThat(validator.isValid("NATIONAL_ID DE L01X00T47", null)).isTrue();
        assertThat(validator.isValid("PASSPORT IT YA1234567", null)).isFalse();
        assertThat(validator.isValid("EXT_0123456789AB", null)).as("the placeholder is not for who registers").isFalse();
    }

    /** The previous version reads tax_code and zip_code only, and refuses anything but 16 word characters and 5 digits. */
    @Test
    void thePreviousVersionStillReadsTheRow() {
        PersonalId document = PersonalId.parse("PASSPORT NL NX4K7P2R1");
        PersonalIdEmbeddable row = PersonalIdEmbeddable.of(document);

        assertThat(row.taxCode()).matches("EXT_[0-9A-F]{12}").isNotEqualTo(PersonalIdEmbeddable.of(PersonalId.parse("PASSPORT BE NX4K7P2R1")).taxCode());
        assertThat(row.toDomain()).isEqualTo(document);

        AddressEmbeddable address = AddressEmbeddable.of(new Address("Oudegracht 120", "Utrecht", "NL", "3511 AW"));
        assertThat(address.zipCode()).isEqualTo("00000");
        assertThat(address.toDomain().zipCode()).isEqualTo("3511 AW");
        // moved to Bari with the previous version, which leaves the column it does not know as it was
        assertThat(new AddressEmbeddable("Via Amendola 126", "Bari", "IT", "70126", "3511 AW").toDomain().zipCode()).isEqualTo("70126");
    }

    @ParameterizedTest
    @CsvSource({ "NL,contact,false", "IT,70126,true", "IT,7012,false", "IT,SW1A 1AA,false", "GB,SW1A 1AA,true", "NL,3511 AW,true", "PT,1000-205,true", "GB,--,false", "GB,A  B,false" })
    void eachCountryHasItsPostcodes(String country, String postcode, boolean valid) {
        if (valid) assertThat(new Address("Street 1", "City", country, postcode).zipCode()).isEqualTo(postcode);
        else assertThatThrownBy(() -> new Address("Street 1", "City", country, postcode)).isInstanceOf(DomainValidationException.class);
    }
}
