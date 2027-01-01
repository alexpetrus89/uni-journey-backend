# Integrity constraints in the database

- **Status:** accepted, 2026-12-16
- **Implemented by:** `src/main/resources/db/migration/V23__integrity_constraints.sql`
- **Tests:** `infrastructure/persistence/FlywaySchemaIntegrationTest`

## Context

Business rules live in the domain (`Examination`, `ExaminationOutcome`, `Course`), which checks
them before anything is written. Some writes never pass through an aggregate, though: the dev
seeds (`db/seed`), manual SQL, a bug in a persistence adapter. Before V23 the schema let them
store a booklet grade of 45, honours with 25, an appeal naming a module of another course, or an
integrated course whose modules did not add up to its CFU.

## Decision

The domain stays the primary source of the rules and produces the errors users see. The database
repeats only the **stable integrity invariants**: rules whose violation would leave permanently
corrupt data and that are not expected to change. A database violation is a bug, not a user error.

Rule of thumb: *could this rule change next academic year?* If so, it stays in the domain only
(e.g. how long a passed module counts). Since V42 such rules are data, in `academic.regulations`: the
database checks only the limits of the law, which no university may loosen.

Use the weakest tool that expresses the invariant:

1. `CHECK` for one row;
2. `UNIQUE` / partial unique index / `EXCLUDE` for one table;
3. `FOREIGN KEY` (composite if needed) between tables;
4. a trigger only when none of the above can express it: triggers are code, with no built-in
   protection against concurrent transactions.

## What V23 enforces

| Invariant | Tool |
|---|---|
| Booklet: grade 18-30, honours only with 30; `grade` and `with_honors` NOT NULL (the JPA entity maps them to primitives) | `CHECK`, `NOT NULL` |
| Outcomes: grade 0-30 (fails and absences allowed), honours only with 30 | `CHECK` |
| An appeal or a module result names a module of its own course | composite FK `(module_id, course_id) -> course_modules (id, course_id)` |
| An integrated course has at least two modules and their CFU add up to the course's | deferred constraint trigger `ck_course_modules_add_up` |

### Composite foreign keys

A foreign key must reference a key, so `course_modules` gets the redundant superkey
`UNIQUE (id, course_id)` (`id` alone is already unique) as the target. `MATCH SIMPLE`, the default,
skips the check when `module_id` is NULL, i.e. for appeals of ordinary courses.

### The CFU rule: an emulated SQL assertion

The rule spans several rows of two tables, so no `CHECK` can express it. Standard SQL would use
`CREATE ASSERTION`, which PostgreSQL does not implement. The usual emulation is a constraint
trigger:

- **Deferred to COMMIT** (`DEFERRABLE INITIALLY DEFERRED`): a course and its modules are written by
  several statements (the course, then one module at a time, or a new CFU split), so intermediate
  states are illegal by construction. Consistency is required at the transaction boundary only.
- **Fires on every operation that can break it, and only those:** insert, delete, update of `cfu`
  or `course_id` on `course_modules`; update of `cfu` on `courses`. Inserting a course cannot break
  it; deleting one cascades to its modules.
- **Locks the course row (`FOR NO KEY UPDATE`) before reading the modules**, against write skew.
  Without the lock, two concurrent transactions could each pass the check on their own snapshot:
  one removes every module (the course becomes ordinary, which is legal), the other raises the
  course to 15 CFU and adds a 3 CFU module (6 + 6 + 3, legal). Both commit and the course is left
  with 15 CFU and a single 3 CFU module. This was reproduced on PostgreSQL 16 without the lock, and
  refused with it. `FOR NO KEY UPDATE` rather than `FOR UPDATE`: it serializes the checks on one
  course without waiting for the `FOR KEY SHARE` locks foreign keys take. The check relies on READ
  COMMITTED (the application's isolation level): the statement after the lock sees what the other
  transaction committed.

The application already serializes these writes: the modules belong to the `Course` aggregate
(a unidirectional `@OneToMany` owned by `CourseJpaEntity`), so every change bumps
`courses.version`. The lock brings the same guarantee to writes that bypass the aggregate.

## Rejected

- **Views for booklet averages and CFU totals:** the formulas live in `GradeSummary` and
  `IntegratedExamProgress`; an SQL copy would be a second source of truth. Reconsider only for a
  consumer outside the application (e.g. reports read straight from the database).
- **Triggers for `updated_at` or for auditing:** the application already handles both, and the
  database only sees the dynamic Vault user (`v-...`), not who acted.

## Consequences

- A database violation surfaces as a 500: it means some write bypassed the domain.
- New schema rules follow the same criterion: stable invariant in the domain **and** in the
  schema; changing business rule in the domain only.
- `@DataJpaTest` rolls every test back and never commits: test a deferred trigger with
  `set constraints all immediate`, which runs the pending checks at once.
- A constraint trigger name is schema-qualified in `SET CONSTRAINTS`
  (`academic.ck_course_modules_add_up`).

## References

- PostgreSQL documentation: *Constraints* (5.4), *Triggers* (chapter 39), *CREATE TRIGGER*,
  *Transaction Isolation* (13.2), *Explicit Locking* (13.3).
- Atzeni, Ceri, Paraboschi, Torlone, *Basi di dati*, McGraw-Hill.
- Widom, Ceri, *Active Database Systems: Triggers and Rules for Advanced Database Processing*, 1996.
- Berenson et al., *A Critique of ANSI SQL Isolation Levels*, SIGMOD 1995.
- Ports, Grittner, *Serializable Snapshot Isolation in PostgreSQL*, VLDB 2012.
