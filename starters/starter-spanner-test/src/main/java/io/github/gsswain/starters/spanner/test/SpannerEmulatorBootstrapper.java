package io.github.gsswain.starters.spanner.test;

import com.google.cloud.NoCredentials;
import com.google.cloud.spanner.DatabaseAdminClient;
import com.google.cloud.spanner.DatabaseClient;
import com.google.cloud.spanner.ErrorCode;
import com.google.cloud.spanner.InstanceAdminClient;
import com.google.cloud.spanner.InstanceConfigId;
import com.google.cloud.spanner.InstanceId;
import com.google.cloud.spanner.InstanceInfo;
import com.google.cloud.spanner.KeySet;
import com.google.cloud.spanner.Mutation;
import com.google.cloud.spanner.ResultSet;
import com.google.cloud.spanner.Spanner;
import com.google.cloud.spanner.SpannerException;
import com.google.cloud.spanner.SpannerOptions;
import com.google.cloud.spanner.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import org.springframework.core.io.support.ResourcePatternResolver;

/**
 * Idempotently bootstraps a Google Cloud Spanner emulator instance, database, and DDL schema before
 * Spring Data Spanner repositories or tests execute.
 */
public class SpannerEmulatorBootstrapper {

  private static final String EMULATOR_INSTANCE_CONFIG = "emulator-config";

  private final String emulatorGrpcEndpoint;
  private final String projectId;
  private final String instanceId;
  private final String databaseId;
  private final ResourcePatternResolver resourceResolver;

  public SpannerEmulatorBootstrapper(
      String emulatorGrpcEndpoint,
      String projectId,
      String instanceId,
      String databaseId,
      ResourcePatternResolver resourceResolver) {
    this.emulatorGrpcEndpoint =
        Objects.requireNonNull(emulatorGrpcEndpoint, "emulatorGrpcEndpoint must not be null");
    this.projectId = Objects.requireNonNull(projectId, "projectId must not be null");
    this.instanceId = Objects.requireNonNull(instanceId, "instanceId must not be null");
    this.databaseId = Objects.requireNonNull(databaseId, "databaseId must not be null");
    this.resourceResolver =
        Objects.requireNonNull(resourceResolver, "resourceResolver must not be null");
  }

  /**
   * Connects to the running Spanner emulator and idempotently initializes the configured instance,
   * database, and DDL scripts.
   *
   * @param ddlLocations resource patterns for DDL scripts
   */
  public void bootstrap(List<String> ddlLocations) {
    bootstrap(databaseId, ddlLocations);
  }

  /**
   * Connects to the running Spanner emulator and idempotently initializes the instance, the given
   * database ID, and DDL scripts.
   *
   * @param targetDatabase database ID to create or update
   * @param ddlLocations resource patterns for DDL scripts
   */
  public void bootstrap(String targetDatabase, List<String> ddlLocations) {
    String db = (targetDatabase == null || targetDatabase.isBlank()) ? databaseId : targetDatabase;
    List<String> ddlStatements =
        SpannerDdlScriptParser.loadStatements(resourceResolver, ddlLocations);
    SpannerOptions options =
        SpannerOptions.newBuilder()
            .setEmulatorHost(emulatorGrpcEndpoint)
            .setCredentials(NoCredentials.getInstance())
            .setProjectId(projectId)
            .build();
    try (Spanner spanner = options.getService()) {
      bootstrap(spanner, projectId, instanceId, db, ddlStatements);
    }
  }

  /**
   * Idempotently creates the instance, database, and applies DDL statements using an existing
   * {@link Spanner} client.
   *
   * @param spanner Spanner client
   * @param projectId GCP project ID
   * @param instanceId Spanner instance ID
   * @param databaseId Spanner database ID
   * @param ddlStatements ordered DDL statements to apply
   */
  public static void bootstrap(
      Spanner spanner,
      String projectId,
      String instanceId,
      String databaseId,
      List<String> ddlStatements) {
    Objects.requireNonNull(spanner, "spanner must not be null");
    ensureInstance(spanner.getInstanceAdminClient(), projectId, instanceId);
    ensureDatabaseAndDdl(spanner.getDatabaseAdminClient(), instanceId, databaseId, ddlStatements);
  }

  /**
   * Deletes all rows from every user table in the database (excluding {@code INFORMATION_SCHEMA}
   * and {@code SPANNER_SYS}), useful for cleaning state between integration tests.
   *
   * @param databaseClient Spanner database client
   * @return number of tables truncated
   */
  public static int truncateAllTables(DatabaseClient databaseClient) {
    Objects.requireNonNull(databaseClient, "databaseClient must not be null");
    List<String> tables = new ArrayList<>();
    try (ResultSet rs =
        databaseClient
            .singleUse()
            .executeQuery(
                Statement.of(
                    "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_catalog = '' AND table_schema = ''"))) {
      while (rs.next()) {
        tables.add(rs.getString(0));
      }
    }
    if (tables.isEmpty()) {
      return 0;
    }
    List<Mutation> deletes = tables.stream().map(t -> Mutation.delete(t, KeySet.all())).toList();
    databaseClient.write(deletes);
    return tables.size();
  }

  private static void ensureInstance(
      InstanceAdminClient instanceAdminClient, String projectId, String instanceId) {
    try {
      InstanceInfo instanceInfo =
          InstanceInfo.newBuilder(InstanceId.of(projectId, instanceId))
              .setInstanceConfigId(InstanceConfigId.of(projectId, EMULATOR_INSTANCE_CONFIG))
              .setDisplayName(instanceId)
              .setNodeCount(1)
              .build();
      instanceAdminClient.createInstance(instanceInfo).get();
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while creating Spanner emulator instance", ex);
    } catch (ExecutionException ex) {
      if (!isAlreadyExists(ex.getCause())) {
        throw new IllegalStateException(
            "Failed to create Spanner emulator instance: " + instanceId, ex.getCause());
      }
    } catch (RuntimeException ex) {
      if (!isAlreadyExists(ex)) {
        throw ex;
      }
    }
  }

  private static void ensureDatabaseAndDdl(
      DatabaseAdminClient databaseAdminClient,
      String instanceId,
      String databaseId,
      List<String> ddlStatements) {
    List<String> statements = ddlStatements == null ? List.of() : ddlStatements;
    boolean databaseAlreadyExisted = false;
    try {
      databaseAdminClient.createDatabase(instanceId, databaseId, statements).get();
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while creating Spanner emulator database", ex);
    } catch (ExecutionException ex) {
      if (isAlreadyExists(ex.getCause())) {
        databaseAlreadyExisted = true;
      } else {
        throw new IllegalStateException(
            "Failed to create Spanner emulator database: " + databaseId, ex.getCause());
      }
    } catch (RuntimeException ex) {
      if (isAlreadyExists(ex)) {
        databaseAlreadyExisted = true;
      } else {
        throw ex;
      }
    }

    if (databaseAlreadyExisted && !statements.isEmpty()) {
      for (String statement : statements) {
        applyDdlStatementIdempotently(databaseAdminClient, instanceId, databaseId, statement);
      }
    }
  }

  private static void applyDdlStatementIdempotently(
      DatabaseAdminClient databaseAdminClient,
      String instanceId,
      String databaseId,
      String statement) {
    try {
      databaseAdminClient.updateDatabaseDdl(instanceId, databaseId, List.of(statement), null).get();
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while applying Spanner DDL statement", ex);
    } catch (ExecutionException ex) {
      if (!isAlreadyExists(ex.getCause()) && !isDuplicateSchemaError(ex.getCause())) {
        throw new IllegalStateException(
            "Failed to apply Spanner DDL statement: " + statement, ex.getCause());
      }
    } catch (RuntimeException ex) {
      if (!isAlreadyExists(ex) && !isDuplicateSchemaError(ex)) {
        throw ex;
      }
    }
  }

  static boolean isAlreadyExists(Throwable ex) {
    Throwable current = ex;
    while (current != null) {
      if (current instanceof SpannerException se && se.getErrorCode() == ErrorCode.ALREADY_EXISTS) {
        return true;
      }
      String msg = current.getMessage();
      if (msg != null && msg.contains("ALREADY_EXISTS")) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }

  static boolean isDuplicateSchemaError(Throwable ex) {
    Throwable current = ex;
    while (current != null) {
      String msg = current.getMessage();
      if (msg != null
          && (msg.contains("Duplicate name in schema") || msg.contains("already exists"))) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }
}
