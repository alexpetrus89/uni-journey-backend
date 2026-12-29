package com.alex.unijourneybackend.infrastructure.websocket;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import javax.net.ssl.SSLException;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ssl.SslBundle;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.config.StompBrokerRelayRegistration;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.simp.stomp.StompReactorNettyCodec;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.messaging.tcp.reactor.ReactorNettyTcpClient;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.server.support.HttpSessionHandshakeInterceptor;

import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;

/**
 * STOMP over WebSocket (SockJS) at {@code /api/v1/ws}. Browsers subscribe only to their own
 * user destinations ({@code /user/topic/...}); the server only pushes, clients never send.
 *
 * <p>Two brokers, chosen by {@code app.websocket.broker}:
 * <ul>
 *   <li>{@code relay} (default): Spring relays subscriptions and messages to RabbitMQ (STOMP
 *       plugin). Every backend instance shares the same broker, so a message sent by one instance
 *       reaches a browser connected to another one. The instances also exchange their connected
 *       users through the broker, so {@code SimpUserRegistry} sees the users of all instances.</li>
 *   <li>{@code simple}: in-memory broker of this instance. Correct for a single instance only.</li>
 * </ul>
 *
 * <p>With {@code app.websocket.relay.ssl-bundle} set (profile tls) the relay speaks STOMP over
 * TLS: it checks RabbitMQ's chain against the bundle's trust material and the broker's name
 * against its certificate (endpoint identification "HTTPS", RFC 2818/6125). The frames carry the
 * notifications, personal data included, and the relay's login, so they must not cross the
 * network in clear.
 */
@Configuration
@EnableWebSocketMessageBroker
public class UniJourneyWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    /**
     * STOMP handshake endpoint (SockJS adds sub-paths below it). A contract with the frontend,
     * nginx ({@code location ^~ /api/v1/ws}) and paths-by-role-mappings.json, so a constant and
     * not a property: changing it here alone would break the others.
     */
    public static final String ENDPOINT = "/api/v1/ws";


    /** Broker destination prefix: what Spring publishes (server to client). */
    static final String BROKER_PREFIX = "/topic";
    /** A user destination no instance could resolve locally is re-published here for all of them. */
    static final String UNRESOLVED_USER_DESTINATION = "/topic/unresolved-user-destination";
    /** Every instance periodically publishes its connected users here (MultiServerUserRegistry). */
    static final String USER_REGISTRY_BROADCAST = "/topic/simp-user-registry";

    private final String[] allowedOrigins;
    private final String broker;
    private final StompRelay relay;
    /** Netty TLS context for the relay, or null for plain TCP. */
    private final SslContext relaySsl;

    public UniJourneyWebSocketConfig(
        @Value("${app.websocket.allowed-origins}") String[] allowedOrigins,
        @Value("${app.websocket.broker:relay}") String broker,
        @Value("${app.websocket.relay.host:localhost}") String relayHost,
        @Value("${app.websocket.relay.port:61613}") int relayPort,
        @Value("${app.websocket.relay.virtual-host:unijourney}") String virtualHost,
        @Value("${app.websocket.relay.login:}") String login,
        @Value("${app.websocket.relay.passcode:}") String passcode,
        @Value("${app.websocket.relay.ssl-bundle:}") String sslBundle,
        ObjectProvider<SslBundles> sslBundles
    ) {
        this.allowedOrigins = allowedOrigins;
        this.broker = broker.trim().toLowerCase(Locale.ROOT);
        if (!this.broker.equals("relay") && !this.broker.equals("simple"))
            throw new IllegalStateException("app.websocket.broker must be 'relay' or 'simple', not '" + broker + "'");
        this.relay = new StompRelay(relayHost, relayPort, virtualHost, login, passcode);
        if (usesRelay() && (login.isBlank() || passcode.isBlank()))
            throw new IllegalStateException(
                "app.websocket.broker=relay needs the RabbitMQ user (RABBITMQ_STOMP_USERNAME / RABBITMQ_STOMP_PASSWORD, "
                + "from Vault: docker/vault/setup-rabbitmq.ps1), or set WEBSOCKET_BROKER=simple for a single instance");
        this.relaySsl = usesRelay() && !sslBundle.isBlank()
            ? relaySslContext(sslBundles.getObject().getBundle(sslBundle.trim()))
            : null;
    }

    /**
     * A client-side Netty TLS context from a Spring Boot SSL bundle: the bundle's trust managers
     * (the dev CA), its protocols and ciphers, and host name verification switched on explicitly,
     * so the relay refuses a certificate issued by our CA to another service.
     */
    static SslContext relaySslContext(SslBundle bundle) {
        try {
            SslContextBuilder builder = SslContextBuilder.forClient()
                .trustManager(bundle.getManagers().getTrustManagerFactory())
                .endpointIdentificationAlgorithm("HTTPS");
            if (bundle.getOptions().getEnabledProtocols() != null)
                builder.protocols(bundle.getOptions().getEnabledProtocols());
            if (bundle.getOptions().getCiphers() != null)
                builder.ciphers(List.of(bundle.getOptions().getCiphers()));
            return builder.build();
        } catch (SSLException e) {
            throw new IllegalStateException("Cannot build the TLS context of the STOMP relay", e);
        }
    }

    private boolean usesRelay() {
        return broker.equals("relay");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Client -> server prefix (@MessageMapping). Unused today: the server only pushes.
        config.setApplicationDestinationPrefixes("/unj");

        if (usesRelay()) {
            StompBrokerRelayRegistration registration = config.enableStompBrokerRelay(BROKER_PREFIX)
                .setRelayHost(relay.host())
                .setRelayPort(relay.port())
                // STOMP "host" header = RabbitMQ virtual host
                .setVirtualHost(relay.virtualHost())
                // one TCP connection per browser session ("client") ...
                .setClientLogin(relay.login())
                .setClientPasscode(relay.passcode())
                // ... plus one shared "system" connection per instance, used to send messages
                // published by the application (convertAndSendToUser) and for the broadcasts below
                .setSystemLogin(relay.login())
                .setSystemPasscode(relay.passcode())
                .setUserDestinationBroadcast(UNRESOLVED_USER_DESTINATION)
                .setUserRegistryBroadcast(USER_REGISTRY_BROADCAST);
            if (relaySsl != null)
                // Spring builds a plain TCP client from host and port; over TLS we hand it our own.
                // Host and port above stay set: the broker status page reads them.
                registration.setTcpClient(new ReactorNettyTcpClient<>(
                    tcp -> tcp.host(relay.host()).port(relay.port()).secure(spec -> spec.sslContext(relaySsl)),
                    new StompReactorNettyCodec()));
        } else {
            config.enableSimpleBroker(BROKER_PREFIX);
        }

        // /user/topic/x: each browser subscribes to its own copy; Spring rewrites it to a
        // per-session destination (/topic/x-user<sessionId>) on the broker.
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry
            .addEndpoint(ENDPOINT)
            .setAllowedOriginPatterns(Objects.requireNonNull(allowedOrigins))
            // the id of the HTTP session (and no attribute of it): LiveConnectionGuard closes what outlives it
            .addInterceptors(new HttpSessionHandshakeInterceptor(List.of()))
            .withSockJS();
    }


    /**
     * Browsers may only subscribe to their own user destinations ({@code /user/...}) and may only
     * send to the application prefix ({@code /unj/...}). Without this a client could subscribe to
     * the broker's {@code /topic/...} directly, or SEND to it and have the broker (with the relay,
     * RabbitMQ) push its frames to other users' destinations.
     *
     * @see <a href="https://github.com/spring-projects/spring-framework/issues/23701">spring-framework#23701</a>
     */
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null)
                    return message;
                String destination = accessor.getDestination();
                if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())
                    && (accessor.getUser() == null || destination == null || !destination.startsWith("/user/")))
                    throw new MessageDeliveryException("Only user-specific subscriptions are allowed");
                if (StompCommand.SEND.equals(accessor.getCommand())
                    && (destination == null || !destination.startsWith("/unj/")))
                    throw new MessageDeliveryException("Clients may only send to /unj/ destinations");
                return message;
            }
        });
    }

    /** Where and how the relay reaches RabbitMQ. */
    private record StompRelay(String host, int port, String virtualHost, String login, String passcode) {

        @Override
        public String toString() {  // never log the passcode
            return "StompRelay[" + login + "@" + host + ":" + port + "/" + virtualHost + "]";
        }
    }
}
