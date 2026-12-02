package com.alex.unijourneybackend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

import com.alex.unijourneybackend.UniJourneyBackendApplication;

/**
 * Spring Modulith: the application modules are the {@code @ApplicationModule} packages under
 * {@code modules/}. The module graph must be acyclic and modules may use each other only through
 * {@code @NamedInterface} packages.
 */
class ModularityTests {

    /**
     * Modulith reads {@code spring.modulith.detection-strategy} by applying application.properties,
     * imports included: without these the mandatory Vault import would need a running Vault.
     */
    private static final Map<String, String> OFFLINE_CONFIG = Map.of(
        "spring.cloud.vault.enabled", "false",
        "spring.config.on-not-found", "ignore");

    static final ApplicationModules MODULES = withSystemProperties(OFFLINE_CONFIG,
        () -> ApplicationModules.of(UniJourneyBackendApplication.class));

    @Test
    void detectsTheFeatureModules() {
        assertThat(MODULES.stream().map(ApplicationModule::getIdentifier).map(Object::toString))
            .contains("modules.user", "modules.student", "modules.examination_appeal", "modules.registration")
            .noneMatch(id -> id.contains("common") || id.contains("infrastructure"));
    }

    @Test
    void verifiesTheModularStructure() {
        MODULES.verify();
    }

    /** Diagrams and module canvases in target/spring-modulith-docs. */
    @Test
    void writesDocumentation() {
        new Documenter(MODULES)
            .writeModulesAsPlantUml()
            .writeIndividualModulesAsPlantUml()
            .writeModuleCanvases();
    }

    private static <T> T withSystemProperties(Map<String, String> properties, java.util.function.Supplier<T> action) {
        Map<String, String> previous = new java.util.HashMap<>();
        properties.forEach((key, value) -> {
            previous.put(key, System.getProperty(key));
            System.setProperty(key, value);
        });
        try {
            return action.get();
        } finally {
            previous.forEach((key, value) -> {
                if (value == null) System.clearProperty(key);
                else System.setProperty(key, value);
            });
        }
    }
}
