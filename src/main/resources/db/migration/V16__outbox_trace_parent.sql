-- W3C trace context (traceparent) of the request that raised the event: the relay sends it as a
-- Kafka header, so the consumers' spans join the same trace in Tempo.
ALTER TABLE events.outbox_message ADD COLUMN trace_parent VARCHAR(55);
