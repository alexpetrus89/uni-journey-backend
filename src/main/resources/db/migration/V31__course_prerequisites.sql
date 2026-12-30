-- ============================================================
-- V31: prerequisites between the courses of a degree course
--
-- One row: the exam of course_id can be booked only with prerequisite_id in the booklet. The composite keys
-- keep both courses in the same degree course. That the rows form no cycle is not something a
-- key or a check can say: the application verifies it, holding a lock on the degree course.
-- ============================================================

-- contract: id alone is already unique, so this refuses no row; it is only the target of the composite keys below
ALTER TABLE academic.courses
    ADD CONSTRAINT uq_courses_id_degree_course UNIQUE (id, degree_course_id);

CREATE TABLE academic.course_prerequisites (
    degree_course_id uuid NOT NULL,
    course_id        uuid NOT NULL,
    prerequisite_id  uuid NOT NULL,
    CONSTRAINT course_prerequisites_pkey PRIMARY KEY (course_id, prerequisite_id),
    CONSTRAINT ck_course_prerequisites_not_itself CHECK (course_id <> prerequisite_id),
    CONSTRAINT fk_course_prerequisites_course FOREIGN KEY (course_id, degree_course_id)
        REFERENCES academic.courses (id, degree_course_id) ON DELETE CASCADE,
    CONSTRAINT fk_course_prerequisites_prerequisite FOREIGN KEY (prerequisite_id, degree_course_id)
        REFERENCES academic.courses (id, degree_course_id) ON DELETE CASCADE
);

CREATE INDEX ix_course_prerequisites_degree_course ON academic.course_prerequisites (degree_course_id);
CREATE INDEX ix_course_prerequisites_prerequisite ON academic.course_prerequisites (prerequisite_id);

-- the panel of the administrators: the list of the names grows by one
ALTER TABLE people.admin_permissions DROP CONSTRAINT ck_admin_permissions_permission;

-- contract: it accepts all the names the previous version writes, and one more, which that version ignores when it reads
ALTER TABLE people.admin_permissions
    ADD CONSTRAINT ck_admin_permissions_permission CHECK (permission IN (
        'STUDENTS', 'PROFESSORS', 'PREREQUISITES', 'ACCOUNT_CREATION', 'ACCOUNTS', 'BLOCKED_IPS',
        'AUDIT_LOG', 'MONITORING', 'MESSAGE_BROKER', 'SERVER'));
