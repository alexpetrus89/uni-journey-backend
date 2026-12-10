package com.alex.unijourneybackend.infrastructure.events.kafka;


public final class KafkaTopics {

    public static final String DOMAIN_EVENTS = "unijourney.domain-events";
    public static final String DOMAIN_EVENTS_DLT = "unijourney.domain-events.dlt";
    public static final String DOMAIN_EVENTS_CONSUMER_GROUP = "unijourney-domain-events-consumer";
    public static final String DOMAIN_EVENTS_DLT_CONSUMER_GROUP = "unijourney-domain-events-dlt-consumer";

    public static final String HEADER_EVENT_TYPE = "eventType";

    private KafkaTopics() {}


}
