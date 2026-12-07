package com.alex.unijourneybackend.infrastructure.websocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.messaging.simp.stomp.StompBrokerRelayMessageHandler;
import org.springframework.messaging.simp.user.SimpUserRegistry;

class WebSocketBrokerStatusServiceTest {

    private final SimpUserRegistry users = mock(SimpUserRegistry.class);
    private final StaticListableBeanFactory beans = new StaticListableBeanFactory();
    private final WebSocketBrokerStatusService service =
        new WebSocketBrokerStatusService(beans.getBeanProvider(StompBrokerRelayMessageHandler.class), users);

    @Test
    void relayStatusComesFromTheRelayHandler() {
        StompBrokerRelayMessageHandler handler = mock(StompBrokerRelayMessageHandler.class);
        beans.addBean("stompBrokerRelayMessageHandler", handler);
        when(handler.isBrokerAvailable()).thenReturn(true);
        when(handler.getRelayHost()).thenReturn("rabbitmq");
        when(handler.getRelayPort()).thenReturn(61613);
        when(handler.getVirtualHost()).thenReturn("unijourney");
        when(handler.getConnectionCount()).thenReturn(4);
        when(users.getUserCount()).thenReturn(3);

        assertThat(service.status())
            .isEqualTo(new WebSocketBrokerStatus("relay", true, "rabbitmq:61613/unijourney", 4, 3));
    }

    @Test
    void theSimpleBrokerHasNoRelay() {
        when(users.getUserCount()).thenReturn(2);

        assertThat(service.status()).isEqualTo(new WebSocketBrokerStatus("simple", true, null, 0, 2));
    }
}
