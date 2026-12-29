package com.alex.unijourneybackend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * During a release the previous version works on the new schema, and it must be able to come back. So a migration
 * only adds (expand); what the previous version still uses goes away in a later release (contract). A statement that
 * could break it needs a comment above, {@code -- contract: why the previous version does not mind}.
 *
 * <p>This reads the text and knows the usual cases, not all of them: {@code deploy/release/check.sh} runs the
 * previous version for real. Theory and examples: {@code docs/runbooks/release.md}.
 */
class MigrationCompatibilityTest {

    private static final Path MIGRATIONS = Path.of("src/main/resources/db/migration");
    /** The rule was introduced after this one. */
    private static final int LAST_WITHOUT_RULE = 29;
    private static final Pattern VERSION = Pattern.compile("V(\\d+)__.*\\.sql");
    private static final Pattern EXPLAINED = Pattern.compile("(?m)^\\s*--\\s*contract:\\s*\\S.{19,}$");

    private static final Pattern COMMENT_OR_TEXT = Pattern.compile("--[^\\n]*|'(?:[^']|'')*'");

    private static final Map<String, Pattern> BREAKING = Map.of(
        "removes something", pattern("\\bdrop\\s+(table|column|view|materialized|schema|function|sequence|type)\\b"
            + "|\\balter\\s+table\\b.*\\bdrop\\s+(?!constraint|default|not\\s+null|column|identity|expression)\\w+"),
        "renames something", pattern("\\brename\\b"),
        "moves something to another schema", pattern("\\bset\\s+schema\\b"),
        "changes a type", pattern("\\balter\\s+(column\\s+)?\\S+\\s+(set\\s+data\\s+)?type\\b"),
        "refuses the rows the previous version writes", pattern("\\bset\\s+not\\s+null\\b|\\bdrop\\s+default\\b"
            + "|\\balter\\s+table\\b.*\\badd\\s+(constraint|check|unique|foreign|primary|exclude)\\b|\\bcreate\\s+unique\\s+index\\b"
            + "|\\bcreate\\s+(or\\s+replace\\s+)?(constraint\\s+)?trigger\\b"),
        "takes a permission away", pattern("\\brevoke\\b"));
    private static final Pattern ADDED_COLUMN = pattern("\\badd\\s+column\\b[^,;]*");

    @Test
    void newMigrationsLeaveThePreviousVersionWorking() throws IOException {
        List<String> problems = new ArrayList<>();
        try (Stream<Path> files = Files.list(MIGRATIONS)) {
            for (Path file : files.sorted().toList()) {
                Matcher name = VERSION.matcher(file.getFileName().toString());
                if (name.matches() && Integer.parseInt(name.group(1)) > LAST_WITHOUT_RULE)
                    breaking(Files.readString(file)).forEach(problem -> problems.add(file.getFileName() + ": " + problem));
            }
        }
        assertThat(problems).as("see docs/runbooks/release.md").isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "alter table people.students drop column register;",
        "alter table people.students drop register;",
        "ALTER TABLE people.students\n    RENAME COLUMN register TO number;",
        "alter table people.students alter column register type integer;",
        "alter table people.students alter column register set not null;",
        "alter table people.students add column nickname varchar(50) not null;",
        "alter table people.students add column a int default 1, add column b int not null;",
        "alter table people.students add constraint ck_register check (register <> '');",
        "create unique index uq_register on people.students (register);",
        "drop table people.students;",
        "-- contract: no\ndrop table people.students;",
        "create table t (id int);\n-- contract: the first one is not used since version 1.4\ndrop table a;\ndrop table b;",
    })
    void breakingStatements(String sql) {
        assertThat(breaking(sql)).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "alter table people.students add column nickname varchar(50);",
        "alter table people.students add column active boolean not null default true;",
        "create table people.notes (id bigint primary key, body text not null, unique (body));",
        "create index ix_register on people.students (register);",
        "alter table people.students alter column register drop not null;",
        "alter table people.students drop constraint ck_register;",
        "-- the old column stays: drop column comes later\nselect 1;",
        "-- it doesn't hurt; the previous version doesn't look\nselect 1;",
        "comment on table people.students is 'we never drop table; nor rename';",
        "-- contract: nobody has read this table since V30, two releases ago\ndrop table people.old_students;",
    })
    void harmlessStatements(String sql) {
        assertThat(breaking(sql)).isEmpty();
    }

    /** One problem for each statement that may break the previous version and does not say why it does not. */
    static List<String> breaking(String sql) {
        List<String> problems = new ArrayList<>();
        // a comment or a text between quotes may hold anything, a semicolon or an apostrophe too
        String plain = COMMENT_OR_TEXT.matcher(sql)
            .replaceAll(found -> found.group().startsWith("--") ? found.group().replaceAll("[;'$\\\\]", " ") : "''");
        for (String statement : plain.split(";")) {
            String code = statement.replaceAll("--[^\\n]*", " ").strip();
            if (EXPLAINED.matcher(statement).find()) continue;
            BREAKING.entrySet().stream()
                .filter(rule -> rule.getValue().matcher(code).find())
                .map(Map.Entry::getKey)
                .findFirst()
                .or(() -> ADDED_COLUMN.matcher(code).results()
                    .map(column -> column.group().toLowerCase())
                    .filter(column -> column.contains("not null") && !column.contains("default") && !column.contains("generated"))
                    .findFirst().map(column -> "adds a mandatory column the previous version does not fill"))
                .ifPresent(problem -> problems.add(problem + ": " + code.replaceAll("\\s+", " ")));
        }
        return problems;
    }

    private static Pattern pattern(String regex) {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    }
}
