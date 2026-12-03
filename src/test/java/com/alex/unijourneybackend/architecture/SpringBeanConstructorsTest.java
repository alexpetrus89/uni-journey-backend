package com.alex.unijourneybackend.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaConstructor;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

/**
 * A Spring bean with more than one constructor must mark the one to inject with @Autowired:
 * otherwise Spring looks for a no-arg constructor and the context fails at startup
 * ("No default constructor found"), something unit tests never see.
 */
@AnalyzeClasses(packages = "com.alex.unijourneybackend", importOptions = ImportOption.DoNotIncludeTests.class)
class SpringBeanConstructorsTest {

    @ArchTest
    static final ArchRule BEANS_WITH_SEVERAL_CONSTRUCTORS_PICK_ONE = classes()
        .that().areMetaAnnotatedWith(Component.class)
        .and().areNotInterfaces()
        .should(new ArchCondition<JavaClass>("have one constructor, or exactly one marked @Autowired") {
            @Override
            public void check(JavaClass bean, ConditionEvents events) {
                var constructors = bean.getConstructors();
                if (constructors.size() <= 1) return;
                long autowired = constructors.stream().filter(c -> c.isAnnotatedWith(Autowired.class)).count();
                boolean hasNoArg = constructors.stream().map(JavaConstructor::getRawParameterTypes).anyMatch(p -> p.isEmpty());
                if (autowired != 1 && !hasNoArg)
                    events.add(SimpleConditionEvent.violated(bean,
                        bean.getName() + " has " + constructors.size() + " constructors and " + autowired + " marked @Autowired"));
            }
        });
}
