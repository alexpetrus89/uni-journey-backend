package com.alex.unijourneybackend.infrastructure.websocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.Principal;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.mock.web.MockServletContext;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;

/** Broker choice and the rules on what browsers may subscribe and send to (no RabbitMQ needed). */
class UniJourneyWebSocketConfigTest {

    private AnnotationConfigWebApplicationContext context;

    @AfterEach
    void close() {
        if (context != null) context.close();
    }

    @Test
    void simpleBrokerForASingleInstance() {
        start(Map.of("app.websocket.broker", "simple"));

        assertThat(context.getBeansOfType(SimpleBrokerMessageHandler.class)).hasSize(1);
    }

    @Test
    void theRelayRefusesToStartWithoutTheRabbitMqUser() {
        assertThatThrownBy(() -> start(Map.of("app.websocket.broker", "relay")))
            .rootCause().hasMessageContaining("RABBITMQ_STOMP_USERNAME");
    }

    @Test
    void anUnknownBrokerIsRejected() {
        assertThatThrownBy(() -> start(Map.of("app.websocket.broker", "kafka")))
            .rootCause().hasMessageContaining("'relay' or 'simple'");
    }

    @Test
    void aBrowserMaySubscribeToItsOwnUserDestinations() {
        start(Map.of("app.websocket.broker", "simple"));

        assertThatCode(() -> inbound().send(frame(StompCommand.SUBSCRIBE, "/user/topic/exam-scheduled", () -> "mario")))
            .doesNotThrowAnyException();
    }

    @Test
    void aBrowserMayNotSubscribeToTheBrokerDirectly() {
        start(Map.of("app.websocket.broker", "simple"));

        assertThatThrownBy(() -> inbound().send(frame(StompCommand.SUBSCRIBE, "/topic/exam-scheduled-usersomeone", () -> "mario")))
            .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void anAnonymousBrowserMayNotSubscribe() {
        start(Map.of("app.websocket.broker", "simple"));

        assertThatThrownBy(() -> inbound().send(frame(StompCommand.SUBSCRIBE, "/user/topic/exam-scheduled", null)))
            .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void aBrowserMayNotSendToTheBroker() {
        start(Map.of("app.websocket.broker", "simple"));

        assertThatThrownBy(() -> inbound().send(frame(StompCommand.SEND, "/topic/exam-scheduled-usersomeone", () -> "mario")))
            .isInstanceOf(MessageDeliveryException.class);
    }

    private void start(Map<String, Object> properties) {
        Map<String, Object> all = new HashMap<>(properties);
        all.put("app.websocket.allowed-origins", "http://localhost");
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", all));
        context.register(UniJourneyWebSocketConfig.class);
        context.refresh();
    }

    private MessageChannel inbound() {
        return context.getBean("clientInboundChannel", MessageChannel.class);
    }

    private static Message<byte[]> frame(StompCommand command, String destination, Principal user) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionId("s1");
        accessor.setSubscriptionId("sub-1");
        accessor.setDestination(destination);
        if (user != null) accessor.setUser(user);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
