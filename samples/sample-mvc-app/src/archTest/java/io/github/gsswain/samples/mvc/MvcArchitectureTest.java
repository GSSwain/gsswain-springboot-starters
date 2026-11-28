package io.github.gsswain.samples.mvc;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import io.github.gsswain.starters.core.test.arch.CoreArchRules;
import org.junit.jupiter.api.Test;

class MvcArchitectureTest {

  private static final ImportOption EXCLUDE_PROTO =
      location -> !location.contains("/proto/") && !location.contains("OrderProto");

  private static final JavaClasses APP_CLASSES =
      new ClassFileImporter()
          .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
          .withImportOption(EXCLUDE_PROTO)
          .importPackages("io.github.gsswain.samples.mvc");

  @Test
  void enforcesCoreArchRules() {
    CoreArchRules.NO_FIELD_INJECTION.check(APP_CLASSES);
    CoreArchRules.NO_STANDARD_STREAMS.check(APP_CLASSES);
    CoreArchRules.NO_JAVA_UTIL_LOGGING.check(APP_CLASSES);
    CoreArchRules.NO_JACKSON_2_DATABIND.check(APP_CLASSES);
  }

  @Test
  void enforcesLayeredArchitecture() {
    layeredArchitecture()
        .consideringOnlyDependenciesInLayers()
        .layer("API")
        .definedBy("io.github.gsswain.samples.mvc.api..")
        .layer("Service")
        .definedBy("io.github.gsswain.samples.mvc.service..")
        .layer("Adapters")
        .definedBy(
            "io.github.gsswain.samples.mvc.repository..",
            "io.github.gsswain.samples.mvc.cache..",
            "io.github.gsswain.samples.mvc.client..",
            "io.github.gsswain.samples.mvc.messaging..")
        .layer("Domain")
        .definedBy("io.github.gsswain.samples.mvc.domain..")
        .whereLayer("API")
        .mayNotBeAccessedByAnyLayer()
        .whereLayer("Service")
        .mayOnlyBeAccessedByLayers("API")
        .whereLayer("Adapters")
        .mayOnlyBeAccessedByLayers("Service")
        .whereLayer("Domain")
        .mayOnlyBeAccessedByLayers("API", "Service", "Adapters")
        .check(APP_CLASSES);
  }

  @Test
  void forbidsWebFluxServerDependenciesAndImports() {
    noClasses()
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
            "org.springframework.web.reactive.function.server..",
            "org.springframework.boot.webflux.autoconfigure..",
            "io.github.gsswain.starters.webflux..")
        .because("sample-mvc-app must remain strictly isolated from WebFlux server stack")
        .check(APP_CLASSES);

    assertThatThrownBy(() ->
            Class.forName(
                "org.springframework.boot.webflux.autoconfigure.WebFluxAutoConfiguration"))
        .isInstanceOf(ClassNotFoundException.class);
  }
}
