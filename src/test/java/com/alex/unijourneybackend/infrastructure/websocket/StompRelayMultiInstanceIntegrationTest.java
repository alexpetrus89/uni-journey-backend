package com.alex.unijourneybackend.infrastructure.websocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.SubscribableChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompBrokerRelayMessageHandler;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.mock.web.MockServletContext;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Two backend "instances" (two Spring contexts with the real {@link UniJourneyWebSocketConfig})
 * share one RabbitMQ: a browser connected to instance A gets a message sent by instance B, and B
 * sees the user as connected. Requires Docker.
 *
 * <p>The browser is simulated where the WebSocket layer would hand its frames to Spring:
 * STOMP frames go into A's {@code clientInboundChannel}, frames for the browser are read from
 * A's {@code clientOutboundChannel}, and the session events the WebSocket handler would publish
 * are published by hand.
 */
@Testcontainers
class StompRelayMultiInstanceIntegrationTest {

    private static final String LOGIN = "uni-journey-backend";
    private static final String PASSCODE = "test-passcode";
    private static final String VHOST = "unijourney";

    @Container
    static final GenericContainer<?> RABBIT = new GenericContainer<>("rabbitmq:4.4-management-alpine");

    static {
        RABBIT.addExposedPort(61613);
        RABBIT.withCopyToContainer(Transferable.of("[rabbitmq_stomp]."), "/etc/rabbitmq/enabled_plugins");
        RABBIT.withCopyToContainer(Transferable.of("""
            default_vhost = %s
            default_user = %s
            default_pass = %s
            stomp.listeners.tcp.1 = 61613
            """.formatted(VHOST, LOGIN, PASSCODE)), "/etc/rabbitmq/conf.d/90-test.conf");
        RABBIT.setWaitStrategy(Wait.forLogMessage(".*Server startup complete.*", 1)
            .withStartupTimeout(Duration.ofMinutes(2)));
    }

    private static AnnotationConfigWebApplicationContext instanceA;
    private static AnnotationConfigWebApplicationContext instanceB;

    @BeforeAll
    static void startInstances() {
        instanceA = startInstance("a");
        instanceB = startInstance("b");
    }

    @AfterAll
    static void stopInstances() {
        if (instanceA != null) instanceA.close();
        if (instanceB != null) instanceB.close();
    }

    @Test
    void aMessageSentByOneInstanceReachesABrowserConnectedToTheOther() {
        List<Message<?>> toBrowser = new CopyOnWriteArrayList<>();
        instanceA.getBean("clientOutboundChannel", SubscribableChannel.class).subscribe(toBrowser::add);
        MessageChannel fromBrowser = instanceA.getBean("clientInboundChannel", MessageChannel.class);
        Principal mario = () -> "mario";
        String session = "browser-session-1";

        // 1. the browser connects to A: A's relay opens a STOMP connection to RabbitMQ for it
        Message<byte[]> connect = frame(StompCommand.CONNECT, session, mario, null);
        fromBrowser.send(connect);
        await().atMost(Duration.ofSeconds(10)).until(() -> commands(toBrowser).contains(StompCommand.CONNECTED));
        instanceA.publishEvent(new SessionConnectedEvent(instanceA, connectedFrame(session, connect), mario));

        // 2. it subscribes to its own notifications
        Message<byte[]> subscribe = frame(StompCommand.SUBSCRIBE, session, mario, "/user/topic/exam-scheduled");
        fromBrowser.send(subscribe);
        instanceA.publishEvent(new SessionSubscribeEvent(instanceA, subscribe, mario));

        // 3. B learns from the registry broadcast that mario is connected (to A)
        SimpUserRegistry usersSeenByB = instanceB.getBean(SimpUserRegistry.class);
        await().atMost(Duration.ofSeconds(30)).until(() -> usersSeenByB.getUser("mario") != null);

        // 4. B sends, A's browser session receives it through RabbitMQ
        instanceB.getBean(SimpMessagingTemplate.class)
            .convertAndSendToUser("mario", "/topic/exam-scheduled", "{\"title\":\"Exam scheduled\"}");

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(toBrowser)
            .filteredOn(m -> StompCommand.MESSAGE.equals(StompHeaderAccessor.wrap(m).getCommand()))
            .anySatisfy(m -> {
                assertThat(SimpMessageHeaderAccessor.getSessionId(m.getHeaders())).isEqualTo(session);
                assertThat(new String((byte[]) m.getPayload(), StandardCharsets.UTF_8)).contains("Exam scheduled");
            }));
    }

    private static AnnotationConfigWebApplicationContext startInstance(String name) {
        AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.setDisplayName("instance-" + name);
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", Map.of(
            "app.websocket.allowed-origins", "http://localhost",
            "app.websocket.broker", "relay",
            "app.websocket.relay.host", RABBIT.getHost(),
            "app.websocket.relay.port", String.valueOf(RABBIT.getMappedPort(61613)),
            "app.websocket.relay.virtual-host", VHOST,
            "app.websocket.relay.login", LOGIN,
            "app.websocket.relay.passcode", PASSCODE)));
        context.register(UniJourneyWebSocketConfig.class);
        context.refresh();
        StompBrokerRelayMessageHandler relay = context.getBean(StompBrokerRelayMessageHandler.class);
        await().atMost(Duration.ofSeconds(30)).until(relay::isBrokerAvailable);
        return context;
    }

    private static Message<byte[]> frame(StompCommand command, String session, Principal user, String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionId(session);
        accessor.setUser(user);
        if (command == StompCommand.CONNECT) {
            accessor.setAcceptVersion("1.2");
            accessor.setHeartbeat(0, 0);
        }
        if (destination != null) {
            accessor.setDestination(destination);
            accessor.setSubscriptionId("sub-1");
        }
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    /** The CONNECTED frame the WebSocket handler would publish in SessionConnectedEvent. */
    private static Message<byte[]> connectedFrame(String session, Message<byte[]> connect) {
        SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create(SimpMessageType.CONNECT_ACK);
        accessor.setSessionId(session);
        accessor.setHeader(SimpMessageHeaderAccessor.CONNECT_MESSAGE_HEADER, connect);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private static List<StompCommand> commands(List<Message<?>> frames) {
        return frames.stream().map(m -> StompHeaderAccessor.wrap(m).getCommand()).toList();
    }
}
