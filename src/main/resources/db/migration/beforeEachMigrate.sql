-- Flyway runs this before each migration, in the same transaction (a callback, not a migration).
--
-- During a release the previous version is still answering. An ALTER TABLE needs the table for itself: if a
-- transaction in progress holds it, it waits, and every request that arrives afterwards queues up behind it, even
-- those that only read. Better to give up after 3 seconds and try again: the pod starts over by itself.
set local lock_timeout = '3s';
