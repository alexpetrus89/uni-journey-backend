package com.alex.unijourneybackend.infrastructure.email;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Every direct e-mail renders in HTML and plain text, with its data and no unresolved message. */
class MailComposerTest {

    private final MailComposer composer = MailTestSupport.composer(MailTestSupport.messages());

    @Test
    void registrationActivation() {
        RenderedEmail email = composer.compose("registration-activation",
            Map.of("firstName", "Mario", "link", "https://uni.example/activate-account#token=abc", "hours", 24L));

        assertThat(email.subject()).isEqualTo("Confirm your registration - UniJourney");
        assertComplete(email);
        assertThat(email.text()).startsWith("Hello Mario,").contains("https://uni.example/activate-account#token=abc")
            .contains("The link expires in 24 hours. If you didn't ask to register");
        assertThat(email.html()).contains("Hello Mario,").contains("href=\"https://uni.example/activate-account#token=abc\"")
            .contains("Complete the registration").contains("<title>Confirm your registration - UniJourney</title>");
    }

    @Test
    void registrationAlreadyRegistered() {
        RenderedEmail email = composer.compose("registration-already-registered", Map.of("loginUrl", "https://uni.example/login"));

        assertThat(email.subject()).isEqualTo("You already have a UniJourney account");
        assertComplete(email);
        assertThat(email.text()).contains("profile from your account menu").contains("https://uni.example/login");
        assertThat(email.html()).contains("href=\"https://uni.example/login\"");
    }

    @Test
    void registrationTaxCodeInUse() {
        RenderedEmail email = composer.compose("registration-tax-code-in-use", Map.of("firstName", "Mario"));

        assertThat(email.subject()).isEqualTo("Registration attempt with your tax code - UniJourney");
        assertComplete(email);
        assertThat(email.text()).startsWith("Hello Mario,").contains("your tax code").contains("university's secretariat");
    }

    @ParameterizedTest
    @CsvSource({ "false,Create your account", "true,You already have an account" })
    void professorInvitation(boolean hasAccount, String sentence) {
        RenderedEmail email = composer.compose("professor-invitation", Map.of("code", "ABCD-EFGH-JKMN",
            "link", "https://uni.example/registration#invitation=ABCD-EFGH-JKMN", "hasAccount", hasAccount,
            "expiry", OffsetDateTime.parse("2027-01-04T14:05Z")));

        assertThat(email.subject()).isEqualTo("You are invited to UniJourney as a professor");
        assertComplete(email);
        assertThat(email.text()).contains("Your invitation code: ABCD-EFGH-JKMN").contains(sentence)
            .contains("https://uni.example/registration#invitation=ABCD-EFGH-JKMN").contains("expires on 4 January 2027, 14:05 UTC");
        assertThat(email.html()).contains("<strong>ABCD-EFGH-JKMN</strong>").contains(sentence)
            .contains("href=\"https://uni.example/registration#invitation=ABCD-EFGH-JKMN\"");
        assertThat(email.text().contains("Create your account")).isNotEqualTo(hasAccount);
    }

    @ParameterizedTest
    @CsvSource({ "true,You can now book your exams", "false,could not verify" })
    void externalDegreeDecided(boolean verified, String sentence) {
        RenderedEmail email = composer.compose("external-degree-decided", Map.of("firstName", "Sanne", "degree", "BSc Arts & Crafts",
            "verified", verified, "reasons", verified ? "" : "Unknown to the university", "link", "https://uni.example/user_student/careers"));

        assertComplete(email);
        assertThat(email.text()).startsWith("Hello Sanne,").contains(sentence).contains("https://uni.example/user_student/careers");
        assertThat(email.html()).contains("BSc Arts &amp; Crafts").contains(sentence);
        assertThat(email.text().contains("Unknown to the university")).isNotEqualTo(verified);
    }

    @Test
    void passwordReset() {
        RenderedEmail email = composer.compose("password-reset", Map.of("link", "https://uni.example/reset-password#token=t", "minutes", 30));

        assertThat(email.subject()).isEqualTo("Password reset - UniJourney");
        assertComplete(email);
        assertThat(email.text()).contains("https://uni.example/reset-password#token=t").contains("expires in 30 minutes");
    }

    @Test
    void administratorReset() {
        RenderedEmail email = composer.compose("administrator-reset",
            Map.of("firstName", "Anna", "link", "https://uni.example/reset-password#token=t", "hours", 24));

        assertThat(email.subject()).isEqualTo("Choose a new password - UniJourney");
        assertComplete(email);
        assertThat(email.text()).startsWith("Hello Anna,").contains("Your old password no longer works")
            .contains("https://uni.example/reset-password#token=t").contains("expires in 24 hours");
    }

    @Test
    void accountSetup() {
        RenderedEmail email = composer.compose("account-setup",
            Map.of("firstName", "Anna", "link", "https://uni.example/reset-password?setup=1#token=t", "hours", 72));

        assertThat(email.subject()).isEqualTo("Your UniJourney account is ready - choose your password");
        assertComplete(email);
        assertThat(email.text()).startsWith("Hello Anna,").contains("administration has created your UniJourney account")
            .contains("https://uni.example/reset-password?setup=1#token=t").contains("expires in 72 hours");
    }

    @ParameterizedTest
    @CsvSource({ "enabled,authenticator app was set up", "codes-replaced,were replaced", "recovery-code-used,recovery code was used", "reset,removed the second" })
    void secondFactorChanged(String change, String sentence) {
        RenderedEmail email = composer.compose("second-factor-changed", Map.of("firstName", "Laura", "change", change));

        assertThat(email.subject()).isEqualTo("Second sign-in step changed - UniJourney");
        assertComplete(email);
        assertThat(email.text()).startsWith("Hello Laura,").contains(sentence).contains("If this wasn't you");
        assertThat(email.html()).contains(sentence);
    }

    @Test
    void userDataIsEscapedInTheHtml() {
        RenderedEmail email = composer.compose("registration-tax-code-in-use", Map.of("firstName", "<script>x</script>"));

        assertThat(email.html()).doesNotContain("<script>").contains("&lt;script&gt;");
    }

    static void assertComplete(RenderedEmail email) {
        assertThat(email.html()).startsWith("<!DOCTYPE html>").contains("UniJourney")
            .contains("sent automatically by UniJourney").doesNotContain("??").doesNotContain("{0}");
        assertThat(email.text()).doesNotContain("??").doesNotContain("{0}").doesNotContain("<")
            .contains("sent automatically by UniJourney");
    }
}
