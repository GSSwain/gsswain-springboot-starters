package io.github.gsswain.starters.postgres;

import com.zaxxer.hikari.HikariDataSource;
import java.util.Objects;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;

/**
 * Applies PostgreSQL server-side {@code statement_timeout}, {@code lock_timeout}, {@code
 * reWriteBatchedInserts=true}, and {@code ApplicationName} to {@link HikariDataSource} instances.
 */
public final class HikariDefaultsBeanPostProcessor implements BeanPostProcessor {

  private final PostgresStarterProperties properties;

  /**
   * Creates a new post-processor using starter properties.
   *
   * @param properties postgres starter properties
   */
  public HikariDefaultsBeanPostProcessor(PostgresStarterProperties properties) {
    this.properties = Objects.requireNonNull(properties, "properties must not be null");
  }

  @Override
  public Object postProcessBeforeInitialization(Object bean, String beanName)
      throws BeansException {
    if (bean instanceof HikariDataSource hikari) {
      var timeouts = properties.timeouts();
      String options =
          "-c statement_timeout=%d -c lock_timeout=%d"
              .formatted(timeouts.statementTimeout().toMillis(), timeouts.lockTimeout().toMillis());
      hikari.addDataSourceProperty("options", options);
      hikari.addDataSourceProperty("reWriteBatchedInserts", "true");
      if (hikari.getPoolName() != null && !hikari.getPoolName().isBlank()) {
        hikari.addDataSourceProperty("ApplicationName", hikari.getPoolName());
      }
    }
    return bean;
  }
}
