-- Load tests only (load-test.ps1): 5,000 students with booklets, past and open appeals and bookings,
-- on top of the dev seed. With the seed's dozen students every query looks fast.
--
-- The same database every time: "random" choices are hashes of the student and the course, so two
-- runs differ only in the code under test (and in the dates, relative to today). Course ids are not
-- in the hashes: the seed creates them at random.
-- Accounts: load00001@load.test ... load05000@load.test, registers 200001 ... 205000, the seed's password.
\set ON_ERROR_STOP on
begin;

-- a number in [0, 1) that depends only on the text
create function pg_temp.chance(p_text text) returns double precision language sql immutable as
$$ select (hashtextextended(p_text, 42) & 1048575) / 1048576.0 $$;

-- Degree courses have very different sizes: the exponent gives the largest one student in seven.
create temp table load_students as
with degrees as (
    select id, name, row_number() over (order by md5(name)) as rank, count(*) over () as degrees
    from academic.degree_courses
), numbers as (
    select n, 1 + floor(28 * power(pg_temp.chance('degree' || n), 1.7))::int as rank from generate_series(1, 5000) n
)
select n.n,
       md5('load-account-' || n.n)::uuid as id,
       md5('load-plan-' || n.n)::uuid    as study_plan_id,
       'load' || lpad(n.n::text, 5, '0') || '@load.test' as username,
       (200000 + n.n)::text as register,
       d.id as degree_course_id,
       1 + floor(pg_temp.chance('year' || n.n) * case when d.name like '%MAGISTRALE' then 2 else 3 end)::int as year
from numbers n join degrees d on d.rank = least(n.rank, d.degrees);

insert into auth.users (id, username, first_name, last_name, dob, tax_code, phone, street, city, country, zip_code,
                        deleted, created_at, updated_at, version)
select id, username, 'Load', 'Student ' || n, date '2004-01-01', 'LOADTEST' || lpad(n::text, 8, '0'), '+390000' || lpad(n::text, 6, '0'),
       'Via di Prova ' || n, 'Bari', 'Italy', '70125', false, now(), now(), 0
from load_students;

insert into auth.user_roles (user_id, role) select id, 'STUDENT' from load_students;

-- Cost 10, the application's (the seed uses 12): the cost decides how much CPU a sign-in takes.
-- One hash for all, computed once.
insert into auth.credentials (user_id, password, enabled, locked, credentials_expiration_date, failed_login_attempts)
select s.id, h.hash, true, false, date '2090-01-01', 0
from load_students s cross join (select crypt('UniJourney2026!', gen_salt('bf', 10)) as hash offset 0) h;

insert into study.study_plans (study_plan_id, version, ordering) select study_plan_id, 0, 'ORD270' from load_students;
-- Without a curriculum: every course of the degree course, those of its other curricula too, so a few more than 180 or 120 CFU
insert into study.study_plan_courses (study_plan_id, course_id)
select s.study_plan_id, c.id from load_students s join academic.courses c using (degree_course_id);
-- Enrolled so that the lectures of every course up to "year" are over: an exam opens only then
insert into people.students (id, account_id, register, degree_course_id, study_plan_id, enrolled_on)
select id, id, register, degree_course_id, study_plan_id,
       make_date(extract(year from current_date - interval '8 months')::int - year, 10, 1)
from load_students;

-- What an appeal is about: a course, or each module of an integrated one
create temp table load_subjects as
select c.id as course_id, null::uuid as module_id, c.professor_code
from academic.courses c
where c.professor_code is not null and not exists (select 1 from academic.course_modules m where m.course_id = c.id)
union all
select m.course_id, m.id, m.professor_code from academic.course_modules m where m.professor_code is not null;

-- six past sessions and three open ones for each
insert into academic.examination_appeals (course_id, module_id, date, description, professor_unique_code)
select course_id, module_id, current_date + days, 'Load test ' || days, professor_code
from load_subjects cross join unnest(array[-600, -450, -300, -200, -120, -60, 20, 45, 75]) as days;

-- Exams passed: most of the previous years, some of this one. Each on one of the past sessions.
create temp table load_passed as
select s.register, s.n, c.id as course_id, c.name,
       (array[-600, -450, -300, -200, -120, -60])[1 + floor(6 * pg_temp.chance('session' || s.n || c.name))::int] as days,
       18 + floor(13 * pg_temp.chance('grade' || s.n || c.name))::int as grade
from load_students s join academic.courses c using (degree_course_id)
where pg_temp.chance('passed' || s.n || c.name) < case when c.year_of_study < s.year then 0.85 when c.year_of_study = s.year then 0.3 else 0 end;

insert into academic.examinations (id, course_id, course_name_snapshot, examination_date, grade, register,
                                   student_first_name, student_last_name, with_honors)
select md5('load-exam-' || n || course_id)::uuid, course_id, name, current_date + days, grade, register, 'Load', 'Student ' || n, false
from load_passed;

-- integrated courses have no appeal of their own: only the booklet entry above
create temp table load_past as
select a.examination_appeal_id, p.register, p.grade
from load_passed p
join academic.examination_appeals a on a.course_id = p.course_id and a.module_id is null
                                   and a.date = current_date + p.days and a.description = 'Load test ' || p.days;
insert into academic.examination_appeal_registers (examination_appeal_id, register) select examination_appeal_id, register from load_past;
insert into academic.examination_outcomes (accepted, examination_appeal_id, grade, graded, present, register, with_honors)
select true, examination_appeal_id, grade, true, true, register, false from load_past;

-- Bookings already there when the test starts: one in four of the exams still to take
insert into academic.examination_appeal_registers (examination_appeal_id, register)
select a.examination_appeal_id, s.register
from load_students s
join academic.courses c on c.degree_course_id = s.degree_course_id and c.year_of_study <= s.year
join academic.examination_appeals a on a.course_id = c.id and a.date = current_date + 20 and a.description = 'Load test 20'
where not exists (select 1 from load_passed p where p.n = s.n and p.course_id = c.id)
  and pg_temp.chance('booked' || s.n || c.name) < 0.25;

commit;
-- the planner must know the new sizes, as it would after a night of autovacuum
vacuum analyze;

select (select count(*) from people.students) as students,
       (select count(*) from academic.examinations) as exams,
       (select count(*) from academic.examination_appeals) as appeals,
       (select count(*) from academic.examination_appeal_registers) as bookings;
