package com.alex.unijourneybackend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * Keeps docs/security/threats.yaml true: a threat model nobody checks describes the system of the day it
 * was written. Here a renamed test, a flow without an answer to one of the STRIDE categories or an
 * accepted risk past its date fail the build.
 */
class ThreatModelTest {

    private static final Path MODEL = Path.of("docs/security/threat-model.md");
    private static final Path REGISTER = Path.of("docs/security/threats.yaml");
    private static final Path TESTS = Path.of("src/test/java");
    private static final Set<String> STRIDE = Set.of("S", "T", "R", "I", "D", "E");
    private static final Pattern TEST = Pattern.compile("([A-Z]\\w*Tests?)(?:\\.(\\w+))?");

    private final List<Map<String, Object>> threats = threats();

    @Test
    void everyFlowAnswersEveryCategory() throws IOException {
        Set<String> expected = flowsOfTheModel().stream()
            .flatMap(flow -> STRIDE.stream().map(letter -> flow + " " + letter))
            .collect(Collectors.toCollection(TreeSet::new));

        assertThat(threats.stream().map(threat -> threat.get("flow") + " " + threat.get("stride")).collect(Collectors.toSet()))
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void everyThreatHasAnIdAndACompleteAnswer() {
        assertThat(threats).extracting(threat -> threat.get("id")).doesNotHaveDuplicates().doesNotContainNull();
        for (Map<String, Object> threat : threats) {
            String id = threat.get("id").toString();
            switch (String.valueOf(threat.get("response"))) {
                case "mitigate" -> {
                    assertThat(threat).as(id).containsKeys("threat", "risk", "controls", "proof", "asvs");
                    assertThat(texts(threat, "proof")).as(id + ": a control without a proof is a hope").isNotEmpty();
                }
                case "accept" -> assertThat(threat).as(id).containsKeys("threat", "risk", "reason", "expires", "asvs");
                case "none" -> assertThat(threat).as(id).containsKey("reason");
                default -> throw new AssertionError(id + ": the response must be mitigate, accept or none");
            }
            if (threat.get("risk") instanceof List<?> risk) {
                assertThat(risk).as(id + ": risk [without the controls, with them]").hasSize(2)
                    .allMatch(value -> Set.of(1, 2, 3, 4, 6, 9).contains(value));
                assertThat((Integer) risk.get(1)).as(id).isLessThanOrEqualTo((Integer) risk.get(0));
            }
        }
    }

    @Test
    void everyProofExists() throws IOException {
        List<String> missing = new ArrayList<>();
        for (Map<String, Object> threat : threats)
            for (String proof : texts(threat, "proof"))
                if (!exists(proof)) missing.add(threat.get("id") + ": " + proof);

        assertThat(missing).as("proofs that are not there (renamed or deleted?)").isEmpty();
    }

    /** An acceptance is a decision to make again, not a silence: renew it with a reason, or act. */
    @Test
    void noAcceptedRiskIsPastItsDate() {
        LocalDate today = LocalDate.now();
        assertThat(threats.stream()
            .filter(threat -> "accept".equals(threat.get("response")))
            .filter(threat -> day(threat.get("expires")).isBefore(today))
            .map(threat -> threat.get("id")))
            .isEmpty();
    }

    /** The headings "### `flow`: ..." of the model. */
    private static List<String> flowsOfTheModel() throws IOException {
        List<String> flows = Pattern.compile("(?m)^### `([a-z-]+)`").matcher(Files.readString(MODEL)).results()
            .map(match -> match.group(1)).toList();
        assertThat(flows).isNotEmpty();
        return flows;
    }

    private static boolean exists(String proof) throws IOException {
        Matcher test = TEST.matcher(proof);
        if (!test.matches()) return Files.isRegularFile(Path.of(proof));
        try (Stream<Path> files = Files.walk(TESTS)) {
            Path source = files.filter(file -> file.getFileName().toString().equals(test.group(1) + ".java")).findFirst().orElse(null);
            return source != null && (test.group(2) == null || Files.readString(source).contains("void " + test.group(2) + "("));
        }
    }

    private static List<String> texts(Map<String, Object> threat, String key) {
        return threat.get(key) instanceof List<?> values ? values.stream().map(Object::toString).toList() : List.of();
    }

    /** YAML turns an unquoted 2027-06-30 into a date at midnight UTC. */
    private static LocalDate day(Object value) {
        return ((Date) value).toInstant().atZone(ZoneId.of("UTC")).toLocalDate();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> threats() {
        LoaderOptions options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        try (Reader reader = Files.newBufferedReader(REGISTER)) {
            Map<String, Object> register = new Yaml(new SafeConstructor(options)).load(reader);
            return (List<Map<String, Object>>) register.get("threats");
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + REGISTER, e);
        }
    }
}
