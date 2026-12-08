package com.nexus.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.springframework.web.bind.annotation.RestController;

import com.google.api.core.ApiFuture;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Architecture conformance (Milestone 3): these rules check, on every build, that the code
 * still follows the architecture from Milestone 2 (ADR-001 layered style, ADR-003, ADR-004).
 * If someone breaks a rule, `mvn test` / test.cmd fails, so the architecture cannot erode silently.
 *
 * Layers (ADR-001) and where they live in the code:
 *   Presentation  : classes annotated @RestController (+ com.nexus.web error handling, static/ pages)
 *   Business      : com.nexus.services (non-controller classes), com.nexus.pricing.{manager,strategies,
 *                   decorators,singleton}, com.nexus.shipping.{bridge,factory,adapter}, com.nexus.security
 *   Persistence   : com.nexus.persistence (FirestoreGateway, FirebaseService)
 *   Domain models : com.nexus.models, com.nexus.pricing.models
 */
@AnalyzeClasses(packages = "com.nexus", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureRulesTest {

    // ---------------------------------------------------------------- ADR-001: layers

    /** Persistence is the bottom layer: it must not know about controllers, web or security. */
    @ArchTest
    static final ArchRule persistence_does_not_depend_on_upper_layers =
            noClasses().that().resideInAPackage("com.nexus.persistence..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.nexus.web..", "com.nexus.security..", "com.nexus.services..",
                            "com.nexus.pricing..", "com.nexus.shipping..")
                    .orShould().dependOnClassesThat().areAnnotatedWith(RestController.class)
                    .because("ADR-001: lower layers must not depend on upper layers");

    /** Controllers are the top of the stack: no other class may call a controller. */
    @ArchTest
    static final ArchRule nobody_depends_on_controllers =
            noClasses().that().areNotAnnotatedWith(RestController.class)
                    .and().areNotMemberClasses()
                    .should().dependOnClassesThat().areAnnotatedWith(RestController.class)
                    .because("ADR-001: only the presentation layer handles HTTP; business code must not call controllers");

    /** Domain models and the pricing patterns stay plain Java: no Spring, no Firebase, no persistence. */
    @ArchTest
    static final ArchRule domain_is_framework_free =
            noClasses().that().resideInAnyPackage(
                            "com.nexus.models..", "com.nexus.pricing.models..", "com.nexus.pricing.strategies..",
                            "com.nexus.pricing.decorators..", "com.nexus.pricing.singleton..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework..", "com.google..", "com.nexus.persistence..",
                            "com.nexus.security..", "com.nexus.web..")
                    .because("ADR-001: domain logic (Strategy, Decorator, Singleton, models) must be testable without frameworks");

    /** No package cycles between the main parts of the system. */
    @ArchTest
    static final ArchRule no_cycles_between_top_level_packages =
            slices().matching("com.nexus.(*)..")
                    .should().beFreeOfCycles()
                    .because("cycles between components make them impossible to change or deploy separately");

    // ---------------------------------------------------------------- ADR-003: Firestore only via the gateway

    /** Only the persistence layer may initialise or reach Firebase directly. */
    @ArchTest
    static final ArchRule only_persistence_touches_firebase_setup =
            noClasses().that().resideOutsideOfPackage("com.nexus.persistence..")
                    .should().dependOnClassesThat().resideInAnyPackage("com.google.firebase..", "com.google.auth..")
                    .orShould().dependOnClassesThat().haveFullyQualifiedName("com.nexus.persistence.FirebaseService")
                    .because("ADR-003: every Firestore call must go through FirestoreGateway (timeout + retry)");

    /** Nobody outside the gateway may block on a Firestore future (that is how the old 30 s hang happened). */
    @ArchTest
    static final ArchRule only_gateway_waits_for_firestore =
            noClasses().that().resideOutsideOfPackage("com.nexus.persistence..")
                    .should().callMethod(ApiFuture.class, "get")
                    .orShould().callMethod(ApiFuture.class, "get", long.class, TimeUnit.class)
                    .orShould().callMethod(Future.class, "get")
                    .orShould().callMethod(Future.class, "get", long.class, TimeUnit.class)
                    .because("ADR-003: waiting on Firestore without the gateway's 1 s timeout caused 30 s hangs");

    // ---------------------------------------------------------------- ADR-004: security in one place

    /** The logged-in user is read only through com.nexus.security (CurrentUser), never from shared state. */
    @ArchTest
    static final ArchRule security_context_only_in_security_package =
            noClasses().that().resideOutsideOfPackage("com.nexus.security..")
                    .and().doNotHaveSimpleName("AuthController")
                    .should().dependOnClassesThat().haveFullyQualifiedName(
                            "org.springframework.security.core.context.SecurityContextHolder")
                    .because("ADR-004: session handling lives in one place (security package; AuthController only for login)");

    // ---------------------------------------------------------------- known technical debt, kept isolated

    /** The old duplicate order package is dead code; nothing may start depending on it. */
    @ArchTest
    static final ArchRule dead_orders_package_stays_unused =
            noClasses().that().resideOutsideOfPackage("com.nexus.orders..")
                    .should().dependOnClassesThat().resideInAPackage("com.nexus.orders..")
                    .because("com.nexus.orders is unused legacy code (technical debt, to be removed in M4)");
}
