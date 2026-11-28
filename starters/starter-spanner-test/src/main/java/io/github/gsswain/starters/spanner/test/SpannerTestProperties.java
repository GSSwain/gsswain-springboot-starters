package io.github.gsswain.starters.spanner.test;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for {@code springboot-starter-spanner-test}.
 *
 * @param enabled master switch enabling or disabling Spanner emulator Testcontainers auto-wiring
 * @param image Docker image name for the Cloud Spanner emulator
 * @param projectId synthetic GCP project ID used against the emulator
 * @param instanceId Cloud Spanner instance ID created in the emulator
 * @param database Cloud Spanner database ID created in the emulator
 * @param ddlLocations Spring resource patterns locating DDL scripts to execute on bootstrap
 * @param reuse whether Testcontainers container reuse is enabled
 */
@ConfigurationProperties(prefix = "gsswain.spanner.test")
public record SpannerTestProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue("gcr.io/cloud-spanner-emulator/emulator:1.5.29") String image,
    @DefaultValue("test-project") String projectId,
    @DefaultValue("test-instance") String instanceId,
    @DefaultValue("test-db") String database,
    @DefaultValue("classpath*:db/spanner/*.sql") List<String> ddlLocations,
    @DefaultValue("false") boolean reuse) {

  public static final String DEFAULT_IMAGE = "gcr.io/cloud-spanner-emulator/emulator:1.5.29";
  public static final String DEFAULT_PROJECT_ID = "test-project";
  public static final String DEFAULT_INSTANCE_ID = "test-instance";
  public static final String DEFAULT_DATABASE = "test-db";
  public static final String DEFAULT_DDL_LOCATION = "classpath*:db/spanner/*.sql";

  public SpannerTestProperties {
    if (image == null || image.isBlank()) {
      image = DEFAULT_IMAGE;
    }
    if (projectId == null || projectId.isBlank()) {
      projectId = DEFAULT_PROJECT_ID;
    }
    if (instanceId == null || instanceId.isBlank()) {
      instanceId = DEFAULT_INSTANCE_ID;
    }
    if (database == null || database.isBlank()) {
      database = DEFAULT_DATABASE;
    }
    ddlLocations =
        (ddlLocations == null || ddlLocations.isEmpty())
            ? List.of(DEFAULT_DDL_LOCATION)
            : List.copyOf(ddlLocations);
  }
}
