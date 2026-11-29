-- ============================================================================
-- V12: un solo esito per studente per appello
-- ============================================================================
-- Il docente registra/corregge l'esito con un upsert applicativo
-- (RecordOutcomeHandler): il vincolo impedisce duplicati in caso di richieste
-- concorrenti.

ALTER TABLE academic.examination_outcomes
    ADD CONSTRAINT uk_examination_outcomes_appeal_register
    UNIQUE (examination_appeal_id, register);
