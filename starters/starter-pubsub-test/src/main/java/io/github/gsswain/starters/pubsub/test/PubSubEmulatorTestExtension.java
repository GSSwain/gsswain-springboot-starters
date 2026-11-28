package io.github.gsswain.starters.pubsub.test;

import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * JUnit 6 extension registered by {@link EnablePubSubEmulatorTest} to bootstrap inline topics and
 * subscriptions declared on the test class.
 */
public final class PubSubEmulatorTestExtension implements BeforeAllCallback {

  @Override
  public void beforeAll(ExtensionContext context) {
    Class<?> testClass = context.getRequiredTestClass();
    EnablePubSubEmulatorTest annotation =
        AnnotatedElementUtils.findMergedAnnotation(testClass, EnablePubSubEmulatorTest.class);
    if (annotation == null
        || (annotation.topics().length == 0 && annotation.subscriptions().length == 0)) {
      return;
    }
    ApplicationContext appContext = SpringExtension.getApplicationContext(context);
    PubSubEmulatorBootstrapper bootstrapper = appContext.getBean(PubSubEmulatorBootstrapper.class);
    Map<String, String> subscriptions =
        PubSubEmulatorBootstrapper.parseSubscriptionSpecs(annotation.subscriptions());
    bootstrapper.bootstrap(Arrays.asList(annotation.topics()), subscriptions);
  }
}
