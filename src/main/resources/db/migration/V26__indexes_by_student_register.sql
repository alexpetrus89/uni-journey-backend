-- ============================================================
-- V26: indexes for what a student reads at every visit
--
-- Booklet, bookings and outcomes are looked up by register, appeals by course. No index started with
-- those columns (the primary key of the bookings starts with the appeal), so every page read the
-- whole table: about 4.5 ms of database CPU each with 5,000 students, found by the capacity test
-- (maintenance/load). Each index costs a little at every write, and these rows are read far more
-- often than written.
-- ============================================================

CREATE INDEX ix_examinations_register_course ON academic.examinations (register, course_id);
CREATE INDEX ix_examination_appeal_registers_register ON academic.examination_appeal_registers (register);
CREATE INDEX ix_examination_outcomes_register ON academic.examination_outcomes (register);
-- "appeals of these courses from today on"
CREATE INDEX ix_examination_appeals_course_date ON academic.examination_appeals (course_id, date);
