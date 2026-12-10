package com.alex.unijourneybackend.infrastructure.events.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;

import com.alex.unijourneybackend.infrastructure.events.dispatch.DomainEventDispatcher;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class KafkaDeadLetterListenerTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final KafkaDeadLetterListener listener = new KafkaDeadLetterListener(registry);
    private final Acknowledgment acknowledgment = mock(Acknowledgment.class);

    @Test
    void countsTheDeadLetterByEventTypeAndAcknowledgesIt() {
        ConsumerRecord<String, String> deadLetter = record("1b4e28ba-2fa1-11d2-883f-0016d3cca427");
        deadLetter.headers().add(KafkaTopics.HEADER_EVENT_TYPE, "UserRegisteredEvent".getBytes(StandardCharsets.UTF_8));
        deadLetter.headers().add(KafkaHeaders.DLT_ORIGINAL_OFFSET, ByteBuffer.allocate(Long.BYTES).putLong(42L).array());

        listener.onDeadLetter(deadLetter, acknowledgment);

        assertThat(registry.get(KafkaDeadLetterListener.COUNTER).tag("event_type", "UserRegisteredEvent").counter().count())
            .isEqualTo(1d);
        assertThat(KafkaDeadLetterListener.header(deadLetter, KafkaHeaders.DLT_ORIGINAL_OFFSET)).isEqualTo("42");
        verify(acknowledgment).acknowledge();
    }

    @Test
    void aRecordWithoutHeadersIsStillCountedAndNeverThrows() {
        listener.onDeadLetter(record(null), acknowledgment);

        assertThat(registry.get(KafkaDeadLetterListener.COUNTER).tag("event_type", KafkaDeadLetterListener.UNKNOWN).counter().count())
            .isEqualTo(1d);
        verify(acknowledgment).acknowledge();
    }

    @Test
    void aRecordThatIsNotADomainEventIsNotRetryable() {
        DomainEventDispatcher dispatcher = mock(DomainEventDispatcher.class);
        var mainListener = new KafkaDomainEventListener(dispatcher);

        assertThatThrownBy(() -> mainListener.onMessage(record("not-a-uuid"), acknowledgment))
            .isInstanceOf(MalformedDomainEventException.class);
        verifyNoInteractions(dispatcher, acknowledgment);
    }

    private static ConsumerRecord<String, String> record(String key) {
        return new ConsumerRecord<>(KafkaTopics.DOMAIN_EVENTS_DLT, 0, 7L, key, "{}");
    }
}
