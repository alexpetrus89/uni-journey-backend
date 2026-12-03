package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.notification.application.port.in.CreateNotificationUseCase;
import com.alex.unijourneybackend.modules.notification.infrastructure.handler.support.AbstractMultiRecipientNotificationEventHandler;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.event.AccountLockedEvent;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

import tools.jackson.databind.ObjectMapper;

@Component
public class AccountLockedEventHandler
    extends AbstractMultiRecipientNotificationEventHandler<AccountLockedEvent> {

    private static final String OWNER_MESSAGE =
        "Your UniJourney account has been locked after too many failed sign-in attempts. "
        + "To unlock it, reset your password with \"Forgot your password?\" on the sign-in page, "
        + "or ask an administrator. If these attempts weren't yours, reset your password as soon as possible.";

    private final UserRepositoryPort port;

    public AccountLockedEventHandler(
        ObjectMapper mapper,
        CreateNotificationUseCase createNotification,
        UserRepositoryPort port
    ) {
        super(mapper, createNotification);
        this.port = port;
    }

    @Override
    public String consumerName() {
        return "notification.account-locked";
    }

    @Override
    public String eventType() {
        return AccountLockedEvent.EVENT_TYPE;
    }

    @Override
    protected Class<AccountLockedEvent> eventClass() {
        return AccountLockedEvent.class;
    }

    @Override
    protected int expiresInDays() {
        return 7;
    }

    @Override
    protected List<Recipient> resolveRecipients(AccountLockedEvent event) {
        List<Recipient> recipients = new ArrayList<>();

        User owner = port
            .findByUsername(Objects.requireNonNull(event.username()))
            .orElseThrow(() -> new RuntimeException("Owner not found"));

        recipients.add(Recipient.emailOnly(owner, OWNER_MESSAGE));

        String adminMessage = "Account locked: " + event.username();
        port.findAllByRole(RoleType.ADMIN, new PageQuery(0, Integer.MAX_VALUE))
            .content()
            .forEach(admin -> recipients.add(Recipient.webSocketOnly(admin, adminMessage)));

        return recipients;
    }


}
