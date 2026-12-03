package com.alex.unijourneybackend.modules.notification.infrastructure.handler;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.user.domain.event.AccountUnlockedEvent;

class AccountUnlockedEventHandlerTest {

    @Test
    void everyReasonHasItsOwnMessage() {
        assertThat(Arrays.stream(AccountUnlockedEvent.Reason.values()).map(AccountUnlockedEventHandler::messageFor).distinct())
            .hasSize(AccountUnlockedEvent.Reason.values().length)
            .allSatisfy(m -> assertThat(m).contains("unlocked").contains("reset your password"));
    }

    @Test
    void anAdministratorSetPasswordSaysToUseTheNewOne() {
        assertThat(AccountUnlockedEventHandler.messageFor(AccountUnlockedEvent.Reason.ADMINISTRATOR_SET_PASSWORD))
            .contains("set a new password");
    }
}
