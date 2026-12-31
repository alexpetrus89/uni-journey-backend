package com.alex.unijourneybackend.modules.institution.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.modules.institution.InstitutionFixtures;
import com.alex.unijourneybackend.modules.institution.domain.model.BrandColor;
import com.alex.unijourneybackend.modules.institution.domain.model.Institution;
import com.alex.unijourneybackend.modules.institution.domain.model.Language;
import com.alex.unijourneybackend.modules.institution.domain.model.Logo;
import com.alex.unijourneybackend.modules.institution.domain.model.Notice;
import com.alex.unijourneybackend.modules.institution.domain.model.NoticeLevel;

class InstitutionTest {

    private static final LocalDate DAY = LocalDate.of(2027, 1, 10);

    @ParameterizedTest
    @ValueSource(strings = { "#0e5e67", "#767676", "#7A1F3D", "#000000" })
    void aColourWhiteCanBeReadOnIsAccepted(String color) {
        assertThat(new BrandColor(color).value()).isEqualTo(color.toLowerCase());
    }

    /** #767676 is the lightest grey at 4.5 to 1 with white, #777777 is just below. */
    @ParameterizedTest
    @ValueSource(strings = { "#777777", "#ffcc00", "#ffffff", "red", "#abc", "#0e5e67;}", "" })
    void aColourTooLightOrNotAColourIsRefused(String color) {
        assertThatThrownBy(() -> new BrandColor(color)).isInstanceOf(DomainValidationException.class);
    }

    @Test
    void whatIsOptionalMayBeMissingAndIsNeverBlank() {
        Institution institution = new Institution(" Ateneo ", " ", "Ateneo", new BrandColor("#000000"), "", null, "  ", null, Language.IT);

        assertThat(institution.name()).isEqualTo("Ateneo");
        assertThat(institution.englishName()).isNull();
        assertThat(institution.address()).isNull();
        assertThat(institution.email()).isNull();
    }

    @Test
    void theNamesAreMandatoryAndOnOneLine() {
        assertThatThrownBy(() -> with(" ", null, null)).hasMessageContaining("name is mandatory");
        assertThatThrownBy(() -> with("Ateneo\r\nBcc: x", null, null)).hasMessageContaining("one line");
    }

    @ParameterizedTest
    @ValueSource(strings = { "http://www.levante.test", "javascript:alert(1)", "www.levante.test", "https://", "https://a@b.test", "https://a b" })
    void theWebsiteIsAnHttpsAddress(String website) {
        assertThatThrownBy(() -> with("Ateneo", null, website)).isInstanceOf(DomainValidationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "call us", "123", "+39 080 <b>" })
    void theTelephoneNumberIsANumber(String phone) {
        assertThatThrownBy(() -> with("Ateneo", phone, null)).isInstanceOf(DomainValidationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "segreteria", "segreteria@levante", "@levante.test", "a@levante..test", "a@.test", "a@b@levante.test", "<a@levante.test>" })
    void theEmailIsAnAddress(String email) {
        assertThatThrownBy(() -> withEmail(email)).isInstanceOf(DomainValidationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "segreteria@levante.test", "segreteria.studenti@studenti.uni.levante.test" })
    void anOrdinaryEmailIsAccepted(String email) {
        assertThat(withEmail(email).email()).isEqualTo(email);
    }

    @Test
    void theContentDecidesWhatTheLogoIs() {
        assertThat(Logo.received(InstitutionFixtures.image("png", 200, 60)).mediaType()).isEqualTo("image/png");
        assertThat(Logo.received(InstitutionFixtures.image("jpg", 200, 60)).mediaType()).isEqualTo("image/jpeg");
    }

    @Test
    void whatIsNotAPngOrJpgImageIsRefused() {
        byte[] png = InstitutionFixtures.image("png", 200, 60);
        refused("<svg xmlns='http://www.w3.org/2000/svg'><script/></svg>".getBytes(StandardCharsets.UTF_8));
        refused(InstitutionFixtures.image("gif", 20, 20));
        refused(Arrays.copyOf(png, png.length / 2));
        refused(new byte[0]);
        refused(null);
    }

    @Test
    void aLogoTooLargeIsRefusedBeforeItIsOpened() {
        assertThatThrownBy(() -> Logo.received(InstitutionFixtures.image("png", 1025, 10))).hasMessageContaining("1024 pixels");
        assertThatThrownBy(() -> Logo.received(new byte[Logo.MAX_SIZE + 1])).hasMessageContaining("256 KB");
    }

    @Test
    void aNoticeSaysItInBothLanguagesAndMayLastOneDay() {
        assertThatCode(() -> notice("Chiuso", "Closed", DAY)).doesNotThrowAnyException();
        assertThatThrownBy(() -> notice("Chiuso", " ", DAY)).hasMessageContaining("English text is mandatory");
        assertThatThrownBy(() -> notice("Chiuso", "Closed", DAY.minusDays(1))).hasMessageContaining("last day");
        assertThatThrownBy(() -> notice("x".repeat(301), "Closed", DAY)).hasMessageContaining("300 characters");
    }

    private static void refused(byte[] content) {
        assertThatThrownBy(() -> Logo.received(content)).isInstanceOf(DomainValidationException.class).hasMessageContaining("PNG or JPG");
    }

    private static Notice notice(String italian, String english, LocalDate end) {
        return new Notice(UUID.randomUUID(), NoticeLevel.INFO, italian, english, DAY, end);
    }

    private static Institution with(String name, String phone, String website) {
        return new Institution(name, null, "Ateneo", new BrandColor("#000000"), null, phone, null, website, Language.IT);
    }

    private static Institution withEmail(String email) {
        return new Institution("Ateneo", null, "Ateneo", new BrandColor("#000000"), null, null, email, null, Language.IT);
    }
}
