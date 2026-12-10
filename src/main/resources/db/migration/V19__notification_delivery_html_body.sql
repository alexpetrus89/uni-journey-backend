-- E-mail notifications are composed from templates: plain text (message) + HTML (html_body),
-- sent as multipart/alternative. Null for WebSocket deliveries and for rows written before V19.
ALTER TABLE communication.notification_delivery ADD COLUMN html_body TEXT;
