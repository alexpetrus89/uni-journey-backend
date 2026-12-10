package com.alex.unijourneybackend.infrastructure.notification.email;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.infrastructure.email.MailComposer;
import com.alex.unijourneybackend.infrastructure.email.RenderedEmail;
import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import com.alex.unijourneybackend.modules.notification.application.dto.RenderedNotification;
import com.alex.unijourneybackend.modules.notification.application.port.out.NotificationContentRenderer;

/**
 * Notification wording from {@code mail/messages.properties}: {@code notification.<key>.text}
 * with the content's arguments, {@code notification.<key>.subject} or that of the parent key
 * ({@code exam-outcome.graded} -> {@code exam-outcome}). The e-mail uses the "notification" template.
 */
@Component
public class TemplateNotificationContentRenderer implements NotificationContentRenderer {

    static final String TEMPLATE = "notification";
    private static final String PREFIX = "notification.";

    private final MessageSource messages;
    private final MailComposer composer;

    public TemplateNotificationContentRenderer(
        @Qualifier("mailMessageSource") MessageSource messages,
        MailComposer composer
    ) {
        this.messages = messages;
        this.composer = composer;
    }

    @Override
    public RenderedNotification render(NotificationContent content) {
        String text = messages.getMessage(PREFIX + content.key() + ".text", content.args().toArray(), MailComposer.LOCALE);
        String subject = subject(content.key());

        Map<String, Object> model = new HashMap<>();
        model.put("subject", subject);
        model.put("text", text);
        if (content.details() != null) model.put("details", content.details());
        RenderedEmail email = composer.compose(TEMPLATE, model);

        return new RenderedNotification(subject, text, email.text(), email.html());
    }

    private String subject(String key) {
        String current = key;
        while (true) {
            try {
                return messages.getMessage(PREFIX + current + ".subject", null, MailComposer.LOCALE);
            } catch (NoSuchMessageException ex) {
                int dot = current.lastIndexOf('.');
                if (dot < 0) throw ex;
                current = current.substring(0, dot);
            }
        }
    }
}
