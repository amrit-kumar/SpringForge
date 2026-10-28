package com.springforge.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.EvaluationResult;
import java.util.List;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * The decisions the starters rest on, checked against their compiled classes on every {@code mvn verify}.
 *
 * <p>Not a test - tests are deferred for this portfolio (ADR-0002). It is a step of the build: a violation fails the
 * build and names the classes responsible. A rule that matches nothing fails too (ArchUnit's default), so an import
 * that silently found no classes cannot pass.
 */
public final class ArchitectureCheck {

    // ADR-0001. A service picks starters one at a time, which only works if taking one never drags in another.
    private static final ArchRule STARTERS_ARE_INDEPENDENT = slices().matching("com.springforge.(*)..")
            .should().notDependOnEachOther()
            .because("each starter must be usable on its own (ADR-0001)");

    // ADR-0003. Any default a starter supplies must step aside for the application's own bean.
    private static final ArchRule AUTO_CONFIGURED_BEANS_BACK_OFF = methods()
            .that().areAnnotatedWith(Bean.class)
            .and().areDeclaredInClassesThat().areAnnotatedWith(AutoConfiguration.class)
            .should().beAnnotatedWith(ConditionalOnMissingBean.class)
            .because("an application must be able to replace any default with a bean of its own (ADR-0003)");

    private ArchitectureCheck() {
    }

    public static void main(String[] args) {
        JavaClasses classes = new ClassFileImporter().importPackages("com.springforge");
        System.out.printf("architecture check over %d classes under com.springforge%n", classes.size());

        boolean failed = false;
        for (ArchRule rule : List.of(STARTERS_ARE_INDEPENDENT, AUTO_CONFIGURED_BEANS_BACK_OFF)) {
            EvaluationResult result = rule.evaluate(classes);
            System.out.printf("  %s  %s%n", result.hasViolation() ? "FAIL" : "PASS", rule.getDescription());
            result.getFailureReport().getDetails().forEach(detail -> System.out.println("        " + detail));
            failed |= result.hasViolation();
        }
        if (failed) {
            // Thrown, not System.exit: exec:java runs inside Maven's own JVM, and an exception fails the build cleanly.
            throw new IllegalStateException("architecture check failed - violations listed above");
        }
    }
}
