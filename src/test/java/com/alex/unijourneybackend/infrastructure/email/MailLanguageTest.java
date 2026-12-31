package com.alex.unijourneybackend.infrastructure.email;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.institution.domain.model.Language;

/** The e-mails speak the language of the university, and carry its name, colour and contacts. */
class MailLanguageTest {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\d}");

    @Test
    void theTwoLanguagesHaveTheSameMessagesWithTheSameArguments() throws IOException {
        Properties english = load("messages.properties");
        Properties italian = load("messages_it.properties");

        assertThat(italian.stringPropertyNames()).isEqualTo(english.stringPropertyNames());
        assertThat(english.stringPropertyNames()).allSatisfy(key -> {
            assertThat(placeholders(italian.getProperty(key))).as(key).isEqualTo(placeholders(english.getProperty(key)));
            // MessageFormat swallows a quote written once, and the arguments after it
            assertThat(italian.getProperty(key).replace("''", "")).as(key).doesNotContain("'");
        });
    }

    @Test
    void anItalianUniversityWritesInItalian() {
        RenderedEmail email = MailTestSupport.composer(MailTestSupport.messages(), Language.IT).compose("professor-invitation",
            Map.of("code", "ABCD", "link", "https://uni.example/x", "hasAccount", true, "expiry", OffsetDateTime.parse("2027-01-04T14:05Z")));

        assertThat(email.subject()).isEqualTo("Invito a UniJourney come docente");
        assertThat(email.text()).contains("scade il 4 gennaio 2027, 14:05 UTC").contains("Università del Levante");
        assertThat(email.html()).contains("lang=\"it\"").contains("4 gennaio 2027");
    }

    @Test
    void theUniversityIsInEveryEmail() {
        RenderedEmail email = MailTestSupport.composer(MailTestSupport.messages(), Language.EN).compose("password-reset",
            Map.of("link", "https://uni.example/x", "minutes", 30));

        assertThat(email.html()).contains("lang=\"en\"").contains("background-color:#7a1f3d").contains(">UniLevante<")
            .contains("Levante University").contains("+39 080 111 1111").doesNotContain(" th:");
        assertThat(email.text()).endsWith("""
            Levante University - Corso Levante 10, 70100 Bari - +39 080 111 1111 - segreteria@levante.test
            """);
    }

    private static TreeSet<String> placeholders(String message) {
        return new TreeSet<>(PLACEHOLDER.matcher(message).results().map(MatchResult::group).toList());
    }

    private static Properties load(String name) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = new InputStreamReader(
                MailLanguageTest.class.getResourceAsStream("/mail/" + name), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }
}
