package io.github.gsswain.starters.core.test.arch;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

import com.tngtech.archunit.lang.ArchRule;

/** Reusable ArchUnit 1.5.0 ({@code archunit-junit6}) baseline rules for starters and apps. */
public final class CoreArchRules {

  private CoreArchRules() {}

  /** Disallows {@code @Autowired} / {@code @Inject} field injection in favor of constructor DI. */
  public static final ArchRule NO_FIELD_INJECTION = NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

  /** Disallows writing to {@code System.out} or {@code System.err}. */
  public static final ArchRule NO_STANDARD_STREAMS = NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

  /** Disallows {@code java.util.logging} in favor of SLF4J / Logback. */
  public static final ArchRule NO_JAVA_UTIL_LOGGING = NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

  /** Disallows Jackson 2 {@code com.fasterxml.jackson.databind} imports on Spring Boot 4. */
  public static final ArchRule NO_JACKSON_2_DATABIND =
      noClasses()
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("com.fasterxml.jackson.databind..")
          .because("Spring Boot 4 uses Jackson 3 (tools.jackson.*)");
}
