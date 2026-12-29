package com.alex.unijourneybackend.architecture;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/** What the two security registers (docs/security) have in common: proofs that must exist, and dates. */
final class Proofs {

    private static final Path TESTS = Path.of("src/test/java");
    private static final Pattern TEST = Pattern.compile("([A-Z]\\w*Tests?)(?:\\.(\\w+))?");
    /** A file of the other repository: not here at every build. */
    private static final String FRONTEND = "frontend: ";

    private Proofs() {}

    static <T> T load(Path register) {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        try (Reader reader = Files.newBufferedReader(register)) {
            return new Yaml(new SafeConstructor(options)).load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + register, e);
        }
    }

    /** The proofs of an entry that are neither a test nor a file of this repository. */
    static List<String> missing(Map<String, Object> entry) {
        return of(entry).stream().filter(proof -> !proof.startsWith(FRONTEND) && !exists(proof)).toList();
    }

    static List<String> of(Map<String, Object> entry) {
        return entry.get("proof") instanceof List<?> proofs ? proofs.stream().map(Object::toString).toList() : List.of();
    }

    /** An acceptance is a decision to make again, not a silence: renew it with a reason, or act. */
    static boolean expired(Map<String, Object> entry) {
        // YAML turns an unquoted 2027-06-30 into a date at midnight UTC
        LocalDate expires = ((Date) entry.get("expires")).toInstant().atZone(ZoneId.of("UTC")).toLocalDate();
        return expires.isBefore(LocalDate.now());
    }

    private static boolean exists(String proof) {
        Matcher test = TEST.matcher(proof);
        if (!test.matches()) return Files.isRegularFile(Path.of(proof));
        try (Stream<Path> files = Files.walk(TESTS)) {
            Path source = files.filter(file -> file.getFileName().toString().equals(test.group(1) + ".java")).findFirst().orElse(null);
            return source != null && (test.group(2) == null || Files.readString(source).contains("void " + test.group(2) + "("));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
