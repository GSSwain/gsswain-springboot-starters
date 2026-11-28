package io.github.gsswain.samples.webflux;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import io.github.gsswain.starters.core.test.arch.CoreArchRules;

@AnalyzeClasses(
    packages = "io.github.gsswain.samples.webflux",
    importOptions = ImportOption.DoNotIncludeTests.class)
class WebFluxArchitectureTest {

  @ArchTest static final ArchRule noFieldInjection = CoreArchRules.NO_FIELD_INJECTION;

  @ArchTest static final ArchRule noStandardStreams = CoreArchRules.NO_STANDARD_STREAMS;

  @ArchTest static final ArchRule noJavaUtilLogging = CoreArchRules.NO_JAVA_UTIL_LOGGING;

  @ArchTest static final ArchRule noJackson2 = CoreArchRules.NO_JACKSON_2_DATABIND;

  @ArchTest
  static final ArchRule noServletWebMvcOrTomcatDependencies =
      noClasses()
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "jakarta.servlet..", "org.springframework.web.servlet..", "org.apache.catalina..")
          .because("sample-webflux-app must remain strictly isolated from Servlet/WebMVC/Tomcat");

  @ArchTest
  static final ArchRule noBlockingCallsInApiOrServiceLayers =
      noClasses()
          .that()
          .resideInAnyPackage(
              "io.github.gsswain.samples.webflux.api..",
              "io.github.gsswain.samples.webflux.service..")
          .should()
          .callMethodWhere(
              DescribedPredicate.describe(
                  "Mono/Flux blocking call",
                  call ->
                      call.getTargetOwner().getName().startsWith("reactor.core.publisher.")
                          && (call.getName().equals("block")
                              || call.getName().equals("blockFirst")
                              || call.getName().equals("blockLast"))));

  @ArchTest
  static final ArchRule layeredArchitectureIsRespected =
      layeredArchitecture()
          .consideringOnlyDependenciesInLayers()
          .layer("Api")
          .definedBy("..api..")
          .layer("Service")
          .definedBy("..service..")
          .layer("Adapters")
          .definedBy("..repository..", "..client..", "..messaging..")
          .layer("Domain")
          .definedBy("..domain..")
          .whereLayer("Api")
          .mayNotBeAccessedByAnyLayer()
          .whereLayer("Service")
          .mayOnlyBeAccessedByLayers("Api")
          .whereLayer("Adapters")
          .mayOnlyBeAccessedByLayers("Service");
}
