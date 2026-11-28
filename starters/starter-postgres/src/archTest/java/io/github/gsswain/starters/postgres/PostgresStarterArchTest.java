package io.github.gsswain.starters.postgres;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import io.github.gsswain.starters.core.test.arch.CoreArchRules;

@AnalyzeClasses(
    packages = "io.github.gsswain.starters.postgres",
    importOptions = ImportOption.DoNotIncludeTests.class)
class PostgresStarterArchTest {

  @ArchTest static final ArchRule noFieldInjection = CoreArchRules.NO_FIELD_INJECTION;

  @ArchTest static final ArchRule noStandardStreams = CoreArchRules.NO_STANDARD_STREAMS;

  @ArchTest static final ArchRule noJavaUtilLogging = CoreArchRules.NO_JAVA_UTIL_LOGGING;

  @ArchTest static final ArchRule noJackson2 = CoreArchRules.NO_JACKSON_2_DATABIND;

  @ArchTest
  static final ArchRule noR2dbcOrJunit4 =
      noClasses()
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("io.r2dbc..", "junit..", "org.junit.rules..");
}
