package io.github.gsswain.starters.postgres;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/** Auto-configuration for {@code springboot-starter-postgres}. */
@AutoConfiguration
@EnableConfigurationProperties(PostgresStarterProperties.class)
@ConditionalOnProperty(
    prefix = "gsswain.postgres",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class PostgresStarterAutoConfiguration {

  /**
   * Registers PostgreSQL timeout and batch rewrite defaults on {@link HikariDataSource} beans.
   *
   * @param properties postgres starter properties
   * @return Hikari defaults post-processor
   */
  @Bean
  @ConditionalOnClass(HikariDataSource.class)
  @ConditionalOnMissingBean
  public static HikariDefaultsBeanPostProcessor hikariDefaultsBeanPostProcessor(
      PostgresStarterProperties properties) {
    return new HikariDefaultsBeanPostProcessor(properties);
  }
}
