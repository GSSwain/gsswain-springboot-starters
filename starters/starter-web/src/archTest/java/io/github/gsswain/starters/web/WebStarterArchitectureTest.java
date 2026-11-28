package io.github.gsswain.starters.web;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import io.github.gsswain.starters.core.test.arch.CoreArchRules;
import org.springframework.boot.autoconfigure.AutoConfiguration;

@AnalyzeClasses(
    packages = "io.github.gsswain.starters.web",
    importOptions = ImportOption.DoNotIncludeTests.class)
class WebStarterArchitectureTest {

  @ArchTest static final ArchRule noFieldInjection = CoreArchRules.NO_FIELD_INJECTION;

  @ArchTest static final ArchRule noStandardStreams = CoreArchRules.NO_STANDARD_STREAMS;

  @ArchTest static final ArchRule noJavaUtilLogging = CoreArchRules.NO_JAVA_UTIL_LOGGING;

  @ArchTest static final ArchRule noJackson2 = CoreArchRules.NO_JACKSON_2_DATABIND;

  @ArchTest
  static final ArchRule strictIsolationFromWebFluxAndReactorNetty =
      noClasses()
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("org.springframework.web.reactive..", "reactor.netty..")
          .because("starter-web must stay strictly isolated from Spring WebFlux and Reactor Netty");

  @ArchTest
  static final ArchRule autoConfigurationsMustBeAnnotated =
      classes()
          .that()
          .haveSimpleNameEndingWith("AutoConfiguration")
          .should()
          .beAnnotatedWith(AutoConfiguration.class);
}
