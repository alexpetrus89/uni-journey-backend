package com.alex.unijourneybackend.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.resilience.annotation.Retryable;

import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

/**
 * Layering rules of the hexagonal architecture (see CLAUDE.md).
 * <p>
 * Handlers return domain objects or application read models, never web DTOs
 * ({@link #APPLICATION_DOES_NOT_DEPEND_ON_WEB}).
 */
@AnalyzeClasses(packages = "com.alex.unijourneybackend", importOptions = ImportOption.DoNotIncludeTests.class)
class HexagonalArchitectureTest {

    private static final String[] DOMAIN = {
        "com.alex.unijourneybackend.modules..domain..",
        "com.alex.unijourneybackend.common.domain..",
        "com.alex.unijourneybackend.common.events.domain.."
    };

    private static final String[] APPLICATION = {
        "com.alex.unijourneybackend.modules..application..",
        "com.alex.unijourneybackend.common.application..",
        "com.alex.unijourneybackend.common.events.application.."
    };

    @ArchTest
    static final ArchRule DOMAIN_IS_FRAMEWORK_FREE = noClasses()
        .that().resideInAnyPackage(DOMAIN)
        // package-info only carries Spring Modulith metadata (@NamedInterface), not domain code
        .and().doNotHaveSimpleName("package-info")
        .should().dependOnClassesThat().resideInAnyPackage(
            "org.springframework..",
            "jakarta.persistence..",
            "jakarta.validation..",
            "org.hibernate..",
            "tools.jackson..",
            "com.fasterxml.jackson..")
        .because("the domain is plain Java: no Spring, JPA, Bean Validation or Jackson");

    @ArchTest
    static final ArchRule DOMAIN_DOES_NOT_DEPEND_ON_OUTER_LAYERS = noClasses()
        .that().resideInAnyPackage(DOMAIN)
        .should().dependOnClassesThat().resideInAnyPackage(
            "com.alex.unijourneybackend.modules..application..",
            "com.alex.unijourneybackend.modules..infrastructure..",
            "com.alex.unijourneybackend.modules..web..",
            "com.alex.unijourneybackend.common.application..",
            "com.alex.unijourneybackend.common.infrastructure..",
            "com.alex.unijourneybackend.common.web..",
            "com.alex.unijourneybackend.infrastructure..")
        .because("dependencies point towards the domain, never the other way round");

    @ArchTest
    static final ArchRule APPLICATION_DOES_NOT_DEPEND_ON_INFRASTRUCTURE = noClasses()
        .that().resideInAnyPackage(APPLICATION)
        .should().dependOnClassesThat().resideInAnyPackage(
            "com.alex.unijourneybackend.modules..infrastructure..",
            "com.alex.unijourneybackend.common.infrastructure..",
            "com.alex.unijourneybackend.infrastructure..",
            "jakarta.persistence..",
            "org.springframework.data.jpa..")
        .because("the application layer reaches the outside world only through ports (application/port/out)");

    @ArchTest
    static final ArchRule APPLICATION_DOES_NOT_DEPEND_ON_WEB = noClasses()
        .that().resideInAnyPackage(APPLICATION)
        .should().dependOnClassesThat().resideInAnyPackage(
            "com.alex.unijourneybackend.modules..web..",
            "com.alex.unijourneybackend.common.web..")
        .because("handlers and application services return domain models or read models, not REST DTOs");

    @ArchTest
    static final ArchRule MODULE_CONTROLLERS_ONLY_USE_THE_BUS = noClasses()
        .that().resideInAPackage("com.alex.unijourneybackend.modules..web..")
        .and().resideOutsideOfPackage("com.alex.unijourneybackend.modules.auth.web..")
        .and().areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
        .should().dependOnClassesThat().resideInAnyPackage(
            "com.alex.unijourneybackend.modules..application.service..",
            "com.alex.unijourneybackend.modules..application.port..",
            "com.alex.unijourneybackend.modules..domain.service..",
            "com.alex.unijourneybackend.modules..infrastructure..",
            "org.springframework.data..")
        .because("controllers go through CommandBus/QueryBus, never through services or repositories "
            + "(auth is exempt: its controller drives the Spring Security login flow, not a use case)");

    @ArchTest
    static final ArchRule COMMON_IS_SHARED_KERNEL = noClasses()
        .that().resideInAPackage("com.alex.unijourneybackend.common..")
        .should().dependOnClassesThat().resideInAnyPackage(
            "com.alex.unijourneybackend.modules..",
            "com.alex.unijourneybackend.infrastructure..")
        .because("common holds shared building blocks per layer and must not know any feature module");

    @ArchTest
    static final ArchRule JPA_ENTITIES_LIVE_IN_INFRASTRUCTURE = classes()
        .that().areAnnotatedWith(jakarta.persistence.Entity.class)
        .or().areAnnotatedWith(jakarta.persistence.Embeddable.class)
        .or().areAnnotatedWith(jakarta.persistence.MappedSuperclass.class)
        .should().resideInAnyPackage("..infrastructure..")
        .because("JPA entities are details of the persistence adapter");

    @ArchTest
    static final ArchRule COMMAND_AND_QUERY_HANDLERS_LIVE_IN_APPLICATION = classes()
        .that().implement(com.alex.unijourneybackend.common.application.bus.command.CommandHandler.class)
        .or().implement(com.alex.unijourneybackend.common.application.bus.query.QueryHandler.class)
        .should().resideInAnyPackage("..application..")
        .because("a handler is an application-layer use case");

    @ArchTest
    static final ArchRule RETRY_ONLY_TRANSIENT_PERSISTENCE_FAILURES = methods()
        .that().areAnnotatedWith(Retryable.class)
        .should(retryOnlyDataAccessServiceException())
        .because("only transient persistence failures (503) are retried; a 409 must reach the client");

    private static ArchCondition<JavaMethod> retryOnlyDataAccessServiceException() {
        return new ArchCondition<>("retry only DataAccessServiceException") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                Retryable retryable = method.getAnnotationOfType(Retryable.class);
                List<Class<?>> included = new ArrayList<>(Arrays.asList(retryable.includes()));
                included.addAll(Arrays.asList(retryable.value()));
                boolean ok = included.equals(List.of(DataAccessServiceException.class));
                events.add(new SimpleConditionEvent(method, ok,
                    method.getFullName() + " retries " + included + " instead of only DataAccessServiceException"));
            }
        };
    }
}
