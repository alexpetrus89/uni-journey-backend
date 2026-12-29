package com.alex.unijourneybackend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

/** Keeps docs/security/asvs.yaml complete and true: every requirement answered, every proof there, no date past. */
class AsvsTest {

    /** OWASP ASVS 5.0.0: requirements of level 1, and those that level 2 adds. */
    private static final int LEVEL_1 = 70;
    private static final int LEVEL_2 = 183;

    private final Map<String, Map<String, Object>> requirements = requirements();

    @Test
    void everyRequirementOfTheTwoLevelsIsThere() {
        assertThat(requirements.values().stream().collect(Collectors.groupingBy(answer -> answer.get("level"), Collectors.counting())))
            .containsExactlyInAnyOrderEntriesOf(Map.of(1, (long) LEVEL_1, 2, (long) LEVEL_2));
    }

    @Test
    void everyRequirementHasOneAnswer() {
        requirements.forEach((id, answer) -> {
            assertThat(answer.keySet().stream().filter(key -> key.equals("met") || key.equals("none") || key.equals("accept")))
                .as(id).hasSize(1);
            if (answer.containsKey("met")) assertThat(Proofs.of(answer)).as(id + ": met, says who?").isNotEmpty();
            if (answer.containsKey("accept")) assertThat(answer).as(id).containsKey("expires");
        });
    }

    @Test
    void everyProofExists() {
        assertThat(requirements.entrySet().stream()
            .flatMap(entry -> Proofs.missing(entry.getValue()).stream().map(proof -> entry.getKey() + ": " + proof)))
            .as("proofs that are not there (renamed or deleted?)").isEmpty();
    }

    @Test
    void noAcceptedRiskIsPastItsDate() {
        assertThat(requirements.entrySet().stream()
            .filter(entry -> entry.getValue().containsKey("accept") && Proofs.expired(entry.getValue()))
            .map(Map.Entry::getKey)).isEmpty();
    }

    private static Map<String, Map<String, Object>> requirements() {
        Map<String, Map<String, Map<String, Object>>> chapters = Proofs.load(Path.of("docs/security/asvs.yaml"));
        Map<String, Map<String, Object>> all = new LinkedHashMap<>();
        chapters.values().forEach(chapter -> chapter.forEach((id, answer) ->
            assertThat(all.put(id, answer)).as(id + " is there twice").isNull()));
        return all;
    }
}
