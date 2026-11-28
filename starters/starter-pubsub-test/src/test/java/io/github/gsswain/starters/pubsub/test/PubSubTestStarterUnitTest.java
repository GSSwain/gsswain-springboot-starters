package io.github.gsswain.starters.pubsub.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.cloud.spring.pubsub.PubSubAdmin;
import com.google.pubsub.v1.Subscription;
import com.google.pubsub.v1.Topic;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.gcloud.PubSubEmulatorContainer;

class PubSubTestStarterUnitTest {

  @Test
  void propertiesApplyDefaultsAndImmutableCopies() {
    var props = new PubSubTestProperties(true, " ", "", false, null, null);
    assertThat(props.image()).isEqualTo(PubSubTestProperties.DEFAULT_IMAGE);
    assertThat(props.projectId()).isEqualTo(PubSubTestProperties.DEFAULT_PROJECT_ID);
    assertThat(props.topics()).isEmpty();
    assertThat(props.subscriptions()).isEmpty();

    var custom =
        new PubSubTestProperties(true, "img:1", "my-proj", true, List.of("t1"), Map.of("s1", "t1"));
    assertThat(custom.image()).isEqualTo("img:1");
    assertThat(custom.projectId()).isEqualTo("my-proj");
    assertThat(custom.reuse()).isTrue();
    assertThat(custom.topics()).containsExactly("t1");
    assertThat(custom.subscriptions()).containsEntry("s1", "t1");

    var postProcessor = new PubSubEmulatorDefaultsEnvironmentPostProcessor();
    assertThat(postProcessor.getOrder())
        .isEqualTo(org.springframework.core.Ordered.LOWEST_PRECEDENCE);
    var env = new org.springframework.mock.env.MockEnvironment();
    postProcessor.postProcessEnvironment(env, new org.springframework.boot.SpringApplication());
    assertThat(env.getProperty("spring.cloud.gcp.pubsub.emulator-host"))
        .isEqualTo(PubSubEmulatorDefaultsEnvironmentPostProcessor.PLACEHOLDER_HOST);

    var disabledEnv =
        new org.springframework.mock.env.MockEnvironment()
            .withProperty("gsswain.pubsub.test.enabled", "false");
    postProcessor.postProcessEnvironment(
        disabledEnv, new org.springframework.boot.SpringApplication());
    assertThat(
            disabledEnv
                .getPropertySources()
                .contains(PubSubEmulatorDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
        .isFalse();
  }

  @Test
  void containerHolderCreatesConfiguredContainerAndRejectsBlankImage() {
    PubSubEmulatorContainer container =
        PubSubEmulatorContainerHolder.createContainer(PubSubTestProperties.DEFAULT_IMAGE, true);
    assertThat(container.getDockerImageName()).contains("google-cloud-cli:emulators");
    assertThat(container.isShouldBeReused()).isTrue();

    assertThatThrownBy(() -> PubSubEmulatorContainerHolder.createContainer("  ", false))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void bootstrapperCreatesMissingResourcesAndIsIdempotent() {
    var admin = mock(PubSubAdmin.class);
    var props =
        new PubSubTestProperties(
            true, null, null, false, List.of("t1"), Map.of("s1", "t1", "s2", "t2"));
    when(admin.getTopic("t1")).thenReturn(null).thenReturn(Topic.getDefaultInstance());
    when(admin.getTopic("t2")).thenReturn(null);
    when(admin.getSubscription("s1")).thenReturn(null);
    when(admin.getSubscription("s2")).thenReturn(Subscription.getDefaultInstance());

    var bootstrapper = new PubSubEmulatorBootstrapper(admin, props);
    bootstrapper.afterPropertiesSet();

    verify(admin).createTopic("t1");
    verify(admin).createTopic("t2");
    verify(admin).createSubscription("s1", "t1");
    verify(admin, never()).createSubscription("s2", "t2");
  }

  @Test
  void bootstrapperSwallowsAlreadyExistsAndRethrowsUnexpectedErrors() {
    var admin = mock(PubSubAdmin.class);
    var props = new PubSubTestProperties(true, null, null, false, List.of(), Map.of());
    var bootstrapper = new PubSubEmulatorBootstrapper(admin, props);

    when(admin.getTopic("dup")).thenReturn(null);
    doThrow(new RuntimeException("ALREADY_EXISTS: topic dup")).when(admin).createTopic("dup");
    bootstrapper.ensureTopic("dup");

    when(admin.getTopic("dup-sub-topic")).thenReturn(Topic.getDefaultInstance());
    when(admin.getSubscription("dup-sub")).thenReturn(null);
    doThrow(new RuntimeException("ALREADY_EXISTS: sub"))
        .when(admin)
        .createSubscription("dup-sub", "dup-sub-topic");
    bootstrapper.ensureSubscription("dup-sub", "dup-sub-topic");

    when(admin.getTopic("bad")).thenReturn(null);
    doThrow(new IllegalStateException("network down")).when(admin).createTopic("bad");
    assertThatThrownBy(() -> bootstrapper.ensureTopic("bad"))
        .isInstanceOf(IllegalStateException.class);

    assertThatThrownBy(() -> bootstrapper.ensureTopic(" "))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(
            PubSubEmulatorBootstrapper.isAlreadyExists(
                new RuntimeException(new RuntimeException("ALREADY_EXISTS"))))
        .isTrue();
    assertThat(PubSubEmulatorBootstrapper.isAlreadyExists(new IllegalStateException("other")))
        .isFalse();
  }

  @Test
  void parseSubscriptionSpecsValidatesFormat() {
    assertThat(PubSubEmulatorBootstrapper.parseSubscriptionSpecs(null)).isEmpty();
    assertThat(
            PubSubEmulatorBootstrapper.parseSubscriptionSpecs(new String[] {"s1:t1", " s2 : t2 "}))
        .containsEntry("s1", "t1")
        .containsEntry("s2", "t2");

    assertThatThrownBy(() -> PubSubEmulatorBootstrapper.parseSubscriptionSpecs(new String[] {""}))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> PubSubEmulatorBootstrapper.parseSubscriptionSpecs(new String[] {"missing-colon"}))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> PubSubEmulatorBootstrapper.parseSubscriptionSpecs(new String[] {"a:b:c"}))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> PubSubEmulatorBootstrapper.parseSubscriptionSpecs(new String[] {" :t1"}))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void autoConfigurationRegistersDynamicPropertiesAndBacksOffWhenDisabled() {
    var mockContainer = mock(PubSubEmulatorContainer.class);
    when(mockContainer.getEmulatorEndpoint()).thenReturn("localhost:8085");

    var runner =
        new ApplicationContextRunner()
            .withConfiguration(
                AutoConfigurations.of(
                    PubSubTestcontainersAutoConfiguration.class,
                    PubSubEmulatorBootstrapperAutoConfiguration.class))
            .withBean(PubSubEmulatorContainer.class, () -> mockContainer)
            .withBean(PubSubAdmin.class, () -> mock(PubSubAdmin.class));

    runner
        .withPropertyValues("gsswain.pubsub.test.project-id=demo-proj")
        .run(context -> {
          assertThat(context).hasSingleBean(DynamicPropertyRegistrar.class);
          assertThat(context).hasSingleBean(PubSubEmulatorBootstrapper.class);

          Map<String, Object> registered = new LinkedHashMap<>();
          DynamicPropertyRegistry registry =
              (String name, Supplier<Object> valueSupplier) ->
                  registered.put(name, valueSupplier.get());
          context.getBean(DynamicPropertyRegistrar.class).accept(registry);

          assertThat(registered)
              .containsEntry("spring.cloud.gcp.pubsub.emulator-host", "localhost:8085")
              .containsEntry("spring.cloud.gcp.project-id", "demo-proj")
              .containsEntry("spring.cloud.gcp.credentials.enabled", "false");
        });

    new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(PubSubTestcontainersAutoConfiguration.class))
        .withPropertyValues("gsswain.pubsub.test.enabled=false")
        .run(context ->
            assertThat(context).doesNotHaveBean(PubSubTestcontainersAutoConfiguration.class));
  }

  @Test
  void extensionNoOpsWhenAnnotationMissingOrEmpty() {
    var extension = new PubSubEmulatorTestExtension();
    var ctx = mock(ExtensionContext.class);
    when(ctx.getRequiredTestClass()).thenReturn((Class) Object.class);
    extension.beforeAll(ctx);

    @EnablePubSubEmulatorTest
    class EmptyAnnotated {}

    when(ctx.getRequiredTestClass()).thenReturn((Class) EmptyAnnotated.class);
    extension.beforeAll(ctx);
  }
}
