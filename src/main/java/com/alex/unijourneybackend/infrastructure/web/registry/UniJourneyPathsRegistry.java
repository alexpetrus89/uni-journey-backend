package com.alex.unijourneybackend.infrastructure.web.registry;


import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.infrastructure.config.mapping.PathsByRoleMappings;
import com.alex.unijourneybackend.infrastructure.config.mapping.WebSocketTopics;


/** Holder of the path configuration: URL access by role and WebSocket topics by event type. */
@Component
public class UniJourneyPathsRegistry {

    private final PathsByRoleMappings roleMappings;
    private final WebSocketTopics topics;

    public UniJourneyPathsRegistry(
        PathsByRoleMappings roleMappings,
        WebSocketTopics topics
    ) {
        this.roleMappings = roleMappings;
        this.topics = topics;
    }

    public PathsByRoleMappings getPathsByRoleMappings()   { return roleMappings; }
    public WebSocketTopics getWebSocketTopics() { return topics; }
    public String getWebSocketUrl() { return "/api/v1/ws/**"; }


}

