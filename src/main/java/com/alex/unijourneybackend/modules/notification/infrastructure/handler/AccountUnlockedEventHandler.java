package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.event.AccountUnlockedEvent;

import tools.jackson.databind.ObjectMapper;

/** Tells the holder that their account can sign in again, and why. */
@Component
public class AccountUnlockedEventHandler extends AbstractNotificationEventHandler<AccountUnlockedEvent> {

    static final String NOT_YOU = " If you weren't expecting this, reset your password from the sign-in page.";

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
    protected String resolveMessage(AccountUnlockedEvent event) {
        return messageFor(event.reason());
    }

    static String messageFor(AccountUnlockedEvent.Reason reason) {
        return switch (reason) {
            case ADMINISTRATOR ->
                "Your UniJourney account has been unlocked by an administrator. "
                    + "You can sign in again with your current password." + NOT_YOU;
            case ADMINISTRATOR_SET_PASSWORD ->
                "Your UniJourney account has been unlocked by an administrator, who also set a new password. "
                    + "Sign in with the password they gave you." + NOT_YOU;
            case PASSWORD_RESET ->
                "Your UniJourney account has been unlocked because you reset your password. "
                    + "You can sign in with the new password." + NOT_YOU;
        };
    }
}
