package com.alex.unijourneybackend.infrastructure.notification.email;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;

import com.alex.unijourneybackend.infrastructure.email.MailTestSupport;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import com.alex.unijourneybackend.modules.notification.application.dto.RenderedNotification;

class TemplateNotificationContentRendererTest {

    private final MessageSource messages = MailTestSupport.messages();
    private final TemplateNotificationContentRenderer renderer =
        new TemplateNotificationContentRenderer(messages, MailTestSupport.composer(messages));

    @Test
    void anExamResultWithItsData() {
        RenderedNotification n = renderer.render(NotificationContent.of("exam-outcome.graded-honors", "Analisi I", "2026-12-01", 30));

        assertThat(n.subject()).isEqualTo("New exam result - UniJourney");   // from the parent key
        assertThat(n.text()).isEqualTo("Result for \"Analisi I\" (2026-12-01): 30/30 cum laude.");
        assertThat(n.emailText()).contains(n.text()).contains("Open UniJourney: " + MailTestSupport.APP_URL);
        assertThat(n.emailHtml()).contains("Result for &quot;Analisi I&quot; (2026-12-01): 30/30 cum laude.")
            .contains("href=\"" + MailTestSupport.APP_URL + "\"");
    }

    @Test
    void userWrittenDetailsAreShownEscapedBelowTheText() {
        RenderedNotification n = renderer.render(NotificationContent.of("faculty-news", "Exams moved").withDetails("<b>Room</b> B"));

        assertThat(n.text()).isEqualTo("Exams moved");
        assertThat(n.emailText()).contains("<b>Room</b> B");
        assertThat(n.emailHtml()).contains("&lt;b&gt;Room&lt;/b&gt; B").doesNotContain("<b>Room</b>");
    }

    @Test
    void withoutDetailsTheBoxIsLeftOut() {
        assertThat(renderer.render(NotificationContent.of("password-changed")).emailHtml()).doesNotContain("border-left:4px");
    }

    /** Every notification message renders, with a subject, and uses all its arguments. */
    @Test
    void everyNotificationKeyRenders() throws Exception {
        Properties properties = new Properties();
        try (InputStream in = getClass().getResourceAsStream("/mail/messages.properties")) {
            properties.load(in);
        }
        List<String> keys = properties.stringPropertyNames().stream()
            .filter(k -> k.startsWith("notification.") && k.endsWith(".text"))
            .map(k -> k.substring("notification.".length(), k.length() - ".text".length()))
            .sorted().toList();
        assertThat(keys).hasSizeGreaterThanOrEqualTo(19);

        for (String key : keys) {
            String raw = properties.getProperty("notification." + key + ".text");
            List<Object> args = new ArrayList<>();
            Matcher m = Pattern.compile("\\{(\\d+)}").matcher(raw);
            int count = 0;
            while (m.find()) count = Math.max(count, Integer.parseInt(m.group(1)) + 1);
            for (int i = 0; i < count; i++) args.add("arg" + i);

            RenderedNotification n = renderer.render(new NotificationContent(key, args, null));
            assertThat(n.subject()).as(key).endsWith("UniJourney");
            assertThat(n.text()).as(key).doesNotContain("{").doesNotContain("??");
            for (Object arg : args) assertThat(n.text()).as(key).contains((String) arg);
            assertThat(n.emailHtml()).as(key).doesNotContain("??");
        }
    }
}
