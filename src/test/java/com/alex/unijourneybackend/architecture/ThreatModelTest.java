package com.alex.unijourneybackend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

/**
 * Keeps docs/security/threats.yaml true: a threat model nobody checks describes the system of the day it
 * was written. Here a renamed test, a flow without an answer to one of the STRIDE categories or an
 * accepted risk past its date fail the build.
 */
class ThreatModelTest {

    private static final Path MODEL = Path.of("docs/security/threat-model.md");
    private static final Set<String> STRIDE = Set.of("S", "T", "R", "I", "D", "E");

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
                    assertThat(Proofs.of(threat)).as(id + ": a control without a proof is a hope").isNotEmpty();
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
    void everyProofExists() {
        assertThat(threats.stream()
            .flatMap(threat -> Proofs.missing(threat).stream().map(proof -> threat.get("id") + ": " + proof)))
            .as("proofs that are not there (renamed or deleted?)").isEmpty();
    }

    @Test
    void noAcceptedRiskIsPastItsDate() {
        assertThat(threats.stream()
            .filter(threat -> "accept".equals(threat.get("response")) && Proofs.expired(threat))
            .map(threat -> threat.get("id"))).isEmpty();
    }

    /** The headings "### `flow`: ..." of the model. */
    private static List<String> flowsOfTheModel() throws IOException {
        List<String> flows = Pattern.compile("(?m)^### `([a-z-]+)`").matcher(Files.readString(MODEL)).results()
            .map(match -> match.group(1)).toList();
        assertThat(flows).isNotEmpty();
        return flows;
    }

    private static List<Map<String, Object>> threats() {
        Map<String, List<Map<String, Object>>> register = Proofs.load(Path.of("docs/security/threats.yaml"));
        return register.get("threats");
    }
}
