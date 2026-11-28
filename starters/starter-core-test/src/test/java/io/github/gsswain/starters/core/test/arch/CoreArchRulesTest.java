package io.github.gsswain.starters.core.test.arch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

class CoreArchRulesTest {

  @Test
  void coreArchRulesPassAgainstStarterCoreTestClasses() {
    JavaClasses classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("io.github.gsswain.starters.core.test");

    CoreArchRules.NO_FIELD_INJECTION.check(classes);
    CoreArchRules.NO_STANDARD_STREAMS.check(classes);
    CoreArchRules.NO_JAVA_UTIL_LOGGING.check(classes);
    CoreArchRules.NO_JACKSON_2_DATABIND.check(classes);
  }
}
