package io.github.gsswain.starters.spanner.test;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * JUnit 6 extension registered by {@link EnableSpannerEmulatorTest} to apply inline {@code
 * ddlLocations} or {@code database} overrides before test execution.
 */
public final class SpannerEmulatorTestExtension implements BeforeAllCallback {

  @Override
  public void beforeAll(ExtensionContext context) {
    Class<?> testClass = context.getRequiredTestClass();
    EnableSpannerEmulatorTest annotation =
        AnnotatedElementUtils.findMergedAnnotation(testClass, EnableSpannerEmulatorTest.class);
    if (annotation == null
        || (annotation.ddlLocations().length == 0 && annotation.database().isBlank())) {
      return;
    }
    ApplicationContext appContext = SpringExtension.getApplicationContext(context);
    SpannerEmulatorBootstrapper bootstrapper =
        appContext.getBean(SpannerEmulatorBootstrapper.class);
    List<String> locations = Arrays.asList(annotation.ddlLocations());
    bootstrapper.bootstrap(annotation.database(), locations);
  }
}
