package io.github.gsswain.starters.webflux;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import io.github.gsswain.starters.core.test.arch.CoreArchRules;
import org.springframework.boot.autoconfigure.AutoConfiguration;

@AnalyzeClasses(
    packages = "io.github.gsswain.starters.webflux",
    importOptions = ImportOption.DoNotIncludeTests.class)
class WebFluxStarterArchitectureTest {

  @ArchTest static final ArchRule noFieldInjection = CoreArchRules.NO_FIELD_INJECTION;

  @ArchTest static final ArchRule noStandardStreams = CoreArchRules.NO_STANDARD_STREAMS;

  @ArchTest static final ArchRule noJavaUtilLogging = CoreArchRules.NO_JAVA_UTIL_LOGGING;

  @ArchTest static final ArchRule noJackson2 = CoreArchRules.NO_JACKSON_2_DATABIND;

  @ArchTest
  static final ArchRule strictIsolationFromServletWebMvcAndTomcat =
      noClasses()
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework.web.servlet..", "jakarta.servlet..", "org.apache.catalina..")
          .because("starter-webflux must stay strictly isolated from WebMVC, Servlet, and Tomcat");

  @ArchTest
  static final ArchRule noBlockingCallsInMainSources =
      noClasses()
          .should()
          .callMethodWhere(
              com.tngtech.archunit.base.DescribedPredicate.describe(
                  "method is Mono/Flux blocking call",
                  call ->
                      call.getTargetOwner().getName().startsWith("reactor.core.publisher.")
                          && (call.getName().equals("block")
                              || call.getName().equals("blockFirst")
                              || call.getName().equals("blockLast"))));

  @ArchTest
  static final ArchRule autoConfigurationsMustBeAnnotated =
      classes()
          .that()
          .haveSimpleNameEndingWith("AutoConfiguration")
          .should()
          .beAnnotatedWith(AutoConfiguration.class);
}
