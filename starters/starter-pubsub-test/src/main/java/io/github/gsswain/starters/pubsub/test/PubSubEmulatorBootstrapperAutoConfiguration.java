package io.github.gsswain.starters.pubsub.test;

import com.google.cloud.spring.autoconfigure.pubsub.GcpPubSubAutoConfiguration;
import com.google.cloud.spring.pubsub.PubSubAdmin;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * Spring Boot 4 test auto-configuration that registers {@link PubSubEmulatorBootstrapper} after
 * {@link GcpPubSubAutoConfiguration} creates {@link PubSubAdmin}.
 */
@AutoConfiguration(after = GcpPubSubAutoConfiguration.class)
@ConditionalOnClass(PubSubAdmin.class)
@ConditionalOnProperty(
    prefix = "gsswain.pubsub.test",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(PubSubTestProperties.class)
public class PubSubEmulatorBootstrapperAutoConfiguration {

  @Bean
  @ConditionalOnBean(PubSubAdmin.class)
  @ConditionalOnMissingBean
  public PubSubEmulatorBootstrapper pubSubEmulatorBootstrapper(
      PubSubAdmin pubSubAdmin, PubSubTestProperties properties) {
    return new PubSubEmulatorBootstrapper(pubSubAdmin, properties);
  }
}
