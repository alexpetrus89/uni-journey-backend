package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import com.alex.unijourneybackend.modules.notification.application.dto.NotificationContent;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.event.AccountUnlockedEvent;

import tools.jackson.databind.ObjectMapper;

/** Tells the holder that their account can sign in again, and why. */
@Component
public class AccountUnlockedEventHandler extends AbstractNotificationEventHandler<AccountUnlockedEvent> {


    public AccountUnlockedEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification, port);
    }

    @Override
    public String consumerName() {
        return "notification.account-unlocked";
    }

    @Override
    public String eventType() {
        return AccountUnlockedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<AccountUnlockedEvent> eventClass() {
        return AccountUnlockedEvent.class;
    }

    @Override
    protected String resolveRecipientUsername(AccountUnlockedEvent event) {
        return event.username();
    }

    @Override
    protected NotificationContent content(AccountUnlockedEvent event) {
        return contentFor(event.reason());
    }

    static NotificationContent contentFor(AccountUnlockedEvent.Reason reason) {
        return NotificationContent.of(switch (reason) {
            case ADMINISTRATOR -> "account-unlocked.administrator";
            case ADMINISTRATOR_SET_PASSWORD -> "account-unlocked.administrator-set-password";
            case PASSWORD_RESET -> "account-unlocked.password-reset";
        });
    }
}
