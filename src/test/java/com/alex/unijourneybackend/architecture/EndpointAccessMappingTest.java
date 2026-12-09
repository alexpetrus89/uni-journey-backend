package com.alex.unijourneybackend.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.server.PathContainer;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.pattern.PathPatternParser;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Security denies every request not listed in {@code paths-by-role-mappings.json}
 * ({@code anyRequest().denyAll()}): this test fails the build first, naming every controller
 * endpoint that no pattern of that file covers.
 */
class EndpointAccessMappingTest {

    @Test
    void everyControllerEndpointIsListedInTheRoleMappings() throws IOException {
        List<String> patterns = rolePatterns();

        List<String> unmapped = endpoints().stream()
            .filter(path -> patterns.stream().noneMatch(pattern -> matches(pattern, path)))
            .toList();

        assertThat(unmapped)
            .as("endpoints missing from src/main/resources/path/paths-by-role-mappings.json")
            .isEmpty();
    }

    private static List<String> rolePatterns() throws IOException {
        try (InputStream json = EndpointAccessMappingTest.class.getResourceAsStream("/path/paths-by-role-mappings.json")) {
            // { "unijourney": { "security": { "paths": { "<area>Urls": [...] } } } }
            Map<String, Map<String, Map<String, Map<String, List<String>>>>> root = JsonMapper.builder().build()
                .readValue(json, new TypeReference<>() {});
            Map<String, List<String>> byRole = root.get("unijourney").get("security").get("paths");
            return byRole.values().stream().flatMap((List<String> list) -> list.stream()).toList(); // NOSONAR java:S1612
        }
    }

    /** Every @RequestMapping (incl. @GetMapping & co.) of every @RestController, path variables as "x". */
    private static List<String> endpoints() {
        List<String> paths = new ArrayList<>();
        for (JavaClass javaClass : new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.alex.unijourneybackend")) {
            if (!javaClass.isAnnotatedWith(RestController.class))
                continue;
            Class<?> controller = javaClass.reflect();
            RequestMapping base = AnnotatedElementUtils.findMergedAnnotation(controller, RequestMapping.class);
            for (Method method : controller.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping == null)
                    continue;
                for (String prefix : pathsOf(base))
                    for (String suffix : pathsOf(mapping))
                        paths.add(prefix + suffix);
            }
        }
        // ${server.error.path:...} is resolved at runtime ("/error", which is public)
        return paths.stream()
            .filter(path -> !path.contains("${"))
            .map(path -> path.replaceAll("\\{[^}]+}", "x"))
            .distinct()
            .toList();
    }

    private static String[] pathsOf(RequestMapping mapping) {
        return mapping == null || mapping.path().length == 0 ? new String[] { "" } : mapping.path();
    }

    private static boolean matches(String pattern, String path) {
        return PathPatternParser.defaultInstance.parse(pattern).matches(PathContainer.parsePath(path));
    }
}
