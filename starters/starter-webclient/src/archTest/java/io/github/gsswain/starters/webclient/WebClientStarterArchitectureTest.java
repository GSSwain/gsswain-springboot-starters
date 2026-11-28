package io.github.gsswain.starters.webclient;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import io.github.gsswain.starters.core.test.arch.CoreArchRules;
import org.springframework.boot.autoconfigure.AutoConfiguration;

@AnalyzeClasses(
    packages = "io.github.gsswain.starters.webclient",
    importOptions = ImportOption.DoNotIncludeTests.class)
class WebClientStarterArchitectureTest {

  @ArchTest static final ArchRule noFieldInjection = CoreArchRules.NO_FIELD_INJECTION;

  @ArchTest static final ArchRule noStandardStreams = CoreArchRules.NO_STANDARD_STREAMS;

  @ArchTest static final ArchRule noJavaUtilLogging = CoreArchRules.NO_JAVA_UTIL_LOGGING;

  @ArchTest static final ArchRule noJackson2 = CoreArchRules.NO_JACKSON_2_DATABIND;

  @ArchTest
  static final ArchRule serverAgnosticNoTomcatOrServletOrWebFluxServer =
      noClasses()
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.apache.catalina..",
              "jakarta.servlet..",
              "org.springframework.web.servlet..",
              "org.springframework.boot.webflux.autoconfigure..")
          .because("starter-webclient must remain strictly server-agnostic");

  @ArchTest
  static final ArchRule autoConfigurationsMustBeAnnotated =
      classes()
          .that()
          .haveSimpleNameEndingWith("AutoConfiguration")
          .should()
          .beAnnotatedWith(AutoConfiguration.class);
}
