package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.user.domain.event.AccountUnlockedEvent;

class AccountUnlockedEventHandlerTest {

    @Test
    void everyReasonHasItsOwnMessage() {
        assertThat(Arrays.stream(AccountUnlockedEvent.Reason.values())
                .map(AccountUnlockedEventHandler::contentFor).map(c -> c.key()).distinct())
            .hasSize(AccountUnlockedEvent.Reason.values().length)
            .allSatisfy(key -> assertThat(key).startsWith("account-unlocked."));
    }
}
