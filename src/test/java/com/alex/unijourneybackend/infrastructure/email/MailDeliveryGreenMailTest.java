package com.alex.unijourneybackend.infrastructure.email;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import com.alex.unijourneybackend.infrastructure.notification.email.SmtpNotificationTransportAdapter;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;

import com.alex.unijourneybackend.modules.institution.InstitutionFixtures;
import com.alex.unijourneybackend.modules.institution.domain.model.Language;

import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.MimeMessage;

/** The real SMTP path against an in-memory server: what a mail client actually receives. */
class MailDeliveryGreenMailTest {

    @RegisterExtension
    static final GreenMailExtension smtp = new GreenMailExtension(ServerSetupTest.SMTP);

    private MailDelivery delivery() {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost("localhost");
        sender.setPort(smtp.getSmtp().getPort());
        return new MailDelivery(sender, "noreply@uni.example", InstitutionFixtures.directory(Language.EN));
    }

    @Test
    void aTemplatedEmailArrivesAsTextPlusHtml() throws Exception {
        RenderedEmail email = MailTestSupport.composer(MailTestSupport.messages()).compose("password-reset",
            Map.of("link", "https://uni.example/reset-password#token=t", "minutes", 30));

        delivery().deliver("mario.rossi@example.com", email);

        MimeMessage[] received = smtp.getReceivedMessages();
        assertThat(received).hasSize(1);
        MimeMessage message = received[0];
        assertThat(message.getSubject()).isEqualTo("Password reset - UniJourney");
        assertThat(message.getFrom()[0].toString()).isEqualTo("UniLevante <noreply@uni.example>");
        assertThat(message.getAllRecipients()[0].toString()).isEqualTo("mario.rossi@example.com");

        Map<String, String> parts = new LinkedHashMap<>();
        collect(message, parts);
        assertThat(parts.keySet()).containsExactly("text/plain", "text/html");   // multipart/alternative: text first
        assertThat(parts.get("text/plain")).contains("https://uni.example/reset-password#token=t").doesNotContain("<");
        assertThat(parts.get("text/html")).contains("href=\"https://uni.example/reset-password#token=t\"");
    }

    @Test
    void aNotificationWithoutHtmlIsPlainText() throws Exception {
        new SmtpNotificationTransportAdapter(delivery()).send("mario.rossi@example.com", "Subject", "Just text.", null);

        MimeMessage message = smtp.getReceivedMessages()[0];
        assertThat(message.getContentType()).startsWith("text/plain");
        assertThat(((String) message.getContent()).strip()).isEqualTo("Just text.");
    }

    private static void collect(Part part, Map<String, String> into) throws Exception {
        if (part.getContent() instanceof Multipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) collect(multipart.getBodyPart(i), into);
        } else {
            into.put(part.getContentType().split(";")[0].trim().toLowerCase(), (String) part.getContent());
        }
    }
}
