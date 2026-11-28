package io.github.gsswain.starters.spanner.test;

import com.google.api.gax.core.CredentialsProvider;
import com.google.cloud.NoCredentials;
import com.google.cloud.spring.autoconfigure.core.GcpContextAutoConfiguration;
import com.google.cloud.spring.autoconfigure.spanner.GcpSpannerAutoConfiguration;
import io.github.gsswain.starters.core.test.containers.TestcontainersDefaults;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.gcloud.SpannerEmulatorContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Spring Boot 4 test auto-configuration that starts a Testcontainers 2.x {@link
 * SpannerEmulatorContainer}, eagerly bootstraps the instance, database, and DDL scripts, provides
 * {@link NoCredentials} so Application Default Credentials are never required in tests, and wires
 * Spring Cloud GCP Spanner emulator properties via {@link DynamicPropertyRegistrar}.
 */
@AutoConfiguration(before = {GcpContextAutoConfiguration.class, GcpSpannerAutoConfiguration.class})
@ConditionalOnClass(SpannerEmulatorContainer.class)
@ConditionalOnProperty(
    prefix = "gsswain.spanner.test",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(SpannerTestProperties.class)
public class SpannerTestcontainersAutoConfiguration {

  static SpannerEmulatorContainer createContainer(SpannerTestProperties properties) {
    return TestcontainersDefaults.configure(
        new SpannerEmulatorContainer(DockerImageName.parse(properties.image())),
        properties.reuse());
  }

  @Bean(destroyMethod = "stop")
  @ConditionalOnMissingBean
  public SpannerEmulatorContainer spannerEmulatorContainer(
      SpannerTestProperties properties, ResourcePatternResolver resourceResolver) {
    SpannerEmulatorContainer container = createContainer(properties);
    container.start();

    SpannerEmulatorBootstrapper bootstrapper =
        new SpannerEmulatorBootstrapper(
            container.getEmulatorGrpcEndpoint(),
            properties.projectId(),
            properties.instanceId(),
            properties.database(),
            resourceResolver);
    bootstrapper.bootstrap(properties.ddlLocations());
    return container;
  }

  @Bean
  @ConditionalOnMissingBean
  public CredentialsProvider spannerEmulatorCredentialsProvider() {
    return NoCredentials::getInstance;
  }

  @Bean
  @ConditionalOnMissingBean
  public SpannerEmulatorBootstrapper spannerEmulatorBootstrapper(
      SpannerEmulatorContainer container,
      SpannerTestProperties properties,
      ResourcePatternResolver resourceResolver) {
    return new SpannerEmulatorBootstrapper(
        container.getEmulatorGrpcEndpoint(),
        properties.projectId(),
        properties.instanceId(),
        properties.database(),
        resourceResolver);
  }

  @Bean
  @ConditionalOnMissingBean(name = "spannerEmulatorProperties")
  public DynamicPropertyRegistrar spannerEmulatorProperties(
      SpannerEmulatorContainer container, SpannerTestProperties properties) {
    return registry -> {
      registry.add("spring.cloud.gcp.spanner.emulator-host", container::getEmulatorGrpcEndpoint);
      registry.add("spring.cloud.gcp.spanner.emulator.enabled", () -> "true");
      registry.add("spring.cloud.gcp.project-id", properties::projectId);
      registry.add("spring.cloud.gcp.spanner.instance-id", properties::instanceId);
      registry.add("spring.cloud.gcp.spanner.database", properties::database);
      registry.add("spring.cloud.gcp.credentials.enabled", () -> "false");
    };
  }
}
