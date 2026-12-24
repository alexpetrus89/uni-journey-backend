package com.alex.unijourneybackend.infrastructure.websocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Principal;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.ssl.SslAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.io.support.ResourcePropertySource;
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
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import com.alex.unijourneybackend.testsupport.tls.TestPki;

/**
 * Two backend "instances" (two Spring contexts with the real {@link UniJourneyWebSocketConfig})
 * share one RabbitMQ: a browser connected to instance A gets a message sent by instance B, and B
 * sees the user as connected. Requires Docker.
 *
 * <p>Everything goes over TLS, as in docker/rabbitmq: the broker starts through the real
 * tls-entrypoint.sh with the real rabbitmq.conf.ctmpl (only the user, normally rendered by Vault,
 * is filled in here) and a certificate from a throwaway CA ({@link TestPki}), its key readable by
 * root only, as on a Linux host. The instances read application.properties and
 * application-tls.properties as they are (SSL bundle "rabbitmq", TLS 1.3, port 61614, the broker's
 * name checked against its certificate): only the address, the user and the folder of ca.crt differ.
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
    private static final int STOMP_TLS = 61614;
    private static final TestPki PKI = new TestPki();
    /** Where the test reaches Docker's published ports; the broker's certificate names this host only. */
    private static final String DOCKER_HOST = DockerClientFactory.instance().dockerHostIpAddress();

    @Container
    static final GenericContainer<?> RABBIT = new GenericContainer<>("rabbitmq:4.4-management-alpine");

    static {
        TestPki.Issued certificate = PKI.issue(DOCKER_HOST, List.of("DNS:" + DOCKER_HOST));
        RABBIT.addExposedPort(STOMP_TLS);
        RABBIT.withCreateContainerCmdModifier(cmd -> cmd.withHostName("rabbitmq"));
        RABBIT.withEnv("RABBITMQ_CONFIG_FILES", "/etc/rabbitmq/unijourney.d");
        RABBIT.withCopyToContainer(Transferable.of(renderedConfig()), "/etc/rabbitmq/unijourney.d/10-unijourney.conf");
        RABBIT.withCopyFileToContainer(MountableFile.forHostPath("docker/rabbitmq/enabled_plugins"), "/etc/rabbitmq/enabled_plugins");
        RABBIT.withCopyFileToContainer(MountableFile.forHostPath("docker/rabbitmq/tls-entrypoint.sh"), "/scripts/tls-entrypoint.sh");
        RABBIT.withCopyToContainer(Transferable.of(PKI.caCertificatePem()), "/tls/ca.crt");
        RABBIT.withCopyToContainer(Transferable.of(certificate.certificatePem()), "/tls/tls.crt");
        // 0600, owned by root: the rabbitmq user cannot read the mounted key, only the entrypoint's copy
        RABBIT.withCopyToContainer(Transferable.of(certificate.privateKeyPem().getBytes(StandardCharsets.US_ASCII), 0600), "/tls/tls.key");
        RABBIT.withTmpFs(Map.of("/run/rabbitmq-tls", "mode=0700"));
        RABBIT.withCreateContainerCmdModifier(cmd -> cmd.withEntrypoint("/bin/sh", "/scripts/tls-entrypoint.sh"));
        RABBIT.setWaitStrategy(Wait.forLogMessage(".*Starting broker.*completed.*", 1)
            .withStartupTimeout(Duration.ofMinutes(2)));
    }

    private static Path tlsDir;
    private static AnnotationConfigWebApplicationContext instanceA;
    private static AnnotationConfigWebApplicationContext instanceB;

    @BeforeAll
    static void startInstances() throws IOException {
        tlsDir = Files.createTempDirectory("rabbitmq-tls");
        Files.writeString(tlsDir.resolve("ca.crt"), PKI.caCertificatePem());
        // the profile also declares the backend's own HTTPS bundle: it must find its files to load
        TestPki.Issued server = PKI.issue("localhost", List.of("DNS:localhost"));
        Files.writeString(tlsDir.resolve("backend.crt"), server.certificatePem());
        Files.writeString(tlsDir.resolve("backend.key"), server.privateKeyPem());

        instanceA = startInstance("a", Map.of());
        instanceB = startInstance("b", Map.of());
    }

    @AfterAll
    static void stopInstances() {
        if (instanceA != null) instanceA.close();
        if (instanceB != null) instanceB.close();
    }

    /** docker/rabbitmq/rabbitmq.conf.ctmpl as the Vault Agent renders it, with the test user. */
    private static String renderedConfig() {
        try {
            String template = Files.readString(Path.of("docker/rabbitmq/rabbitmq.conf.ctmpl"));
            return template
                .replaceAll("\\{\\{ with secret [^}]*}}\\R?", "")
                .replaceAll("\\{\\{ end }}\\R?", "")
                .replace("{{ .Data.data.RABBITMQ_STOMP_USERNAME }}", LOGIN)
                .replace("{{ .Data.data.RABBITMQ_STOMP_PASSWORD }}", PASSCODE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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

    @Test
    void theRelayTalksToTheBrokerOverTls() {
        StompBrokerRelayMessageHandler relay = instanceA.getBean(StompBrokerRelayMessageHandler.class);
        // the published port of the TLS listener, through the SSL bundle of application-tls.properties
        assertThat(relay.getRelayPort()).isEqualTo(RABBIT.getMappedPort(STOMP_TLS));
        assertThat(relay.isBrokerAvailable()).isTrue();
    }

    @Test
    void aRelayWithoutTlsCannotTalkToTheBroker() {
        try (var plain = context("plain", Map.of("RABBITMQ_SSL_BUNDLE", ""))) {
            assertTheBrokerStaysUnavailable(plain);
        }
    }

    /**
     * The other CA has the same name as the real one ("UniJourney test CA"): the chain looks right
     * by name and is refused on the signature.
     */
    @Test
    void aBrokerOutsideTheTrustedCaIsRefused() throws IOException {
        Path otherCa = Files.createTempDirectory("other-ca");
        Files.writeString(otherCa.resolve("ca.crt"), new TestPki().caCertificatePem());
        Files.copy(tlsDir.resolve("backend.crt"), otherCa.resolve("backend.crt"));
        Files.copy(tlsDir.resolve("backend.key"), otherCa.resolve("backend.key"));
        try (var stranger = context("other-ca", Map.of("TLS_DIR", otherCa.toString()))) {
            assertTheBrokerStaysUnavailable(stranger);
        }
    }

    /**
     * Same broker, same trusted CA, reached by its IP address, which its certificate does not name:
     * refused. A certificate our CA issued to another service cannot stand in for RabbitMQ.
     */
    @Test
    void aCertificateForAnotherNameIsRefused() throws IOException {
        String address = InetAddress.getByName(DOCKER_HOST).getHostAddress();
        try (var wrongName = context("wrong-name", Map.of("RABBITMQ_HOST", address))) {
            assertTheBrokerStaysUnavailable(wrongName);
        }
    }

    private static void assertTheBrokerStaysUnavailable(AnnotationConfigWebApplicationContext context) {
        StompBrokerRelayMessageHandler relay = context.getBean(StompBrokerRelayMessageHandler.class);
        await().during(Duration.ofSeconds(10)).atMost(Duration.ofSeconds(15))
            .until(() -> !relay.isBrokerAvailable());
    }

    private static AnnotationConfigWebApplicationContext startInstance(String name, Map<String, String> overrides) {
        AnnotationConfigWebApplicationContext context = context(name, overrides);
        StompBrokerRelayMessageHandler relay = context.getBean(StompBrokerRelayMessageHandler.class);
        await().atMost(Duration.ofSeconds(30)).until(relay::isBrokerAvailable);
        return context;
    }

    /**
     * A backend instance fed with application.properties and application-tls.properties as they
     * are. Only what differs on a developer machine is set: where the broker is published, the user
     * (from Vault in the real stack) and the folder of the certificates.
     */
    private static AnnotationConfigWebApplicationContext context(String name, Map<String, String> overrides) {
        Map<String, Object> machine = new HashMap<>(Map.of(
            "RABBITMQ_HOST", RABBIT.getHost(),
            "RABBITMQ_STOMP_PORT", String.valueOf(RABBIT.getMappedPort(STOMP_TLS)),
            "RABBITMQ_STOMP_USERNAME", LOGIN,
            "RABBITMQ_STOMP_PASSWORD", PASSCODE,
            "TLS_DIR", tlsDir.toString()));
        machine.putAll(overrides);
        AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.setDisplayName("instance-" + name);
        context.setServletContext(new MockServletContext());
        MutablePropertySources sources = context.getEnvironment().getPropertySources();
        sources.addFirst(new MapPropertySource("developer-machine", machine));
        try {
            sources.addLast(new ResourcePropertySource("classpath:application-tls.properties"));
            sources.addLast(new ResourcePropertySource("classpath:application.properties"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        context.register(BackendTls.class, UniJourneyWebSocketConfig.class);
        context.refresh();
        return context;
    }

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration(SslAutoConfiguration.class)
    static class BackendTls {}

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
