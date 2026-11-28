package io.github.gsswain.starters.pubsub.test;

import com.google.api.gax.core.CredentialsProvider;
import com.google.api.gax.core.NoCredentialsProvider;
import com.google.cloud.spring.autoconfigure.core.GcpContextAutoConfiguration;
import com.google.cloud.spring.autoconfigure.pubsub.GcpPubSubAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.gcloud.PubSubEmulatorContainer;

/**
 * Spring Boot 4 test auto-configuration that starts a Testcontainers 2.x {@link
 * PubSubEmulatorContainer}, provides no-op credentials, and wires Spring Cloud GCP emulator
 * properties via {@link DynamicPropertyRegistrar}.
 */
@AutoConfiguration(before = {GcpContextAutoConfiguration.class, GcpPubSubAutoConfiguration.class})
@ConditionalOnClass(PubSubEmulatorContainer.class)
@ConditionalOnProperty(
    prefix = "gsswain.pubsub.test",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(PubSubTestProperties.class)
public class PubSubTestcontainersAutoConfiguration {

  @Bean(destroyMethod = "stop")
  @ConditionalOnMissingBean
  public PubSubEmulatorContainer pubSubEmulatorContainer(PubSubTestProperties properties) {
    return PubSubEmulatorContainerHolder.startContainer(properties.image(), properties.reuse());
  }

  @Bean
  @ConditionalOnMissingBean
  public CredentialsProvider pubSubEmulatorCredentialsProvider() {
    return NoCredentialsProvider.create();
  }

  @Bean
  @ConditionalOnMissingBean(name = "pubSubEmulatorProperties")
  public DynamicPropertyRegistrar pubSubEmulatorProperties(
      PubSubEmulatorContainer container, PubSubTestProperties properties) {
    return registry -> {
      registry.add("spring.cloud.gcp.pubsub.emulator-host", container::getEmulatorEndpoint);
      registry.add("spring.cloud.gcp.project-id", properties::projectId);
      registry.add("spring.cloud.gcp.credentials.enabled", () -> "false");
    };
  }
}
