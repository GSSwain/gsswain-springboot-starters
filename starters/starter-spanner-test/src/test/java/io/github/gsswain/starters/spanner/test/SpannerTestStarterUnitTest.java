package io.github.gsswain.starters.spanner.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.api.gax.core.CredentialsProvider;
import com.google.api.gax.longrunning.OperationFuture;
import com.google.cloud.NoCredentials;
import com.google.cloud.spanner.Database;
import com.google.cloud.spanner.DatabaseAdminClient;
import com.google.cloud.spanner.DatabaseClient;
import com.google.cloud.spanner.ErrorCode;
import com.google.cloud.spanner.Instance;
import com.google.cloud.spanner.InstanceAdminClient;
import com.google.cloud.spanner.InstanceInfo;
import com.google.cloud.spanner.ReadContext;
import com.google.cloud.spanner.ResultSet;
import com.google.cloud.spanner.Spanner;
import com.google.cloud.spanner.SpannerExceptionFactory;
import com.google.cloud.spanner.Statement;
import com.google.spanner.admin.database.v1.CreateDatabaseMetadata;
import com.google.spanner.admin.database.v1.UpdateDatabaseDdlMetadata;
import com.google.spanner.admin.instance.v1.CreateInstanceMetadata;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.gcloud.SpannerEmulatorContainer;

class SpannerTestStarterUnitTest {

  @Test
  void propertiesApplyDefaultsAndImmutableCopy() {
    var props = new SpannerTestProperties(true, " ", "", " ", null, List.of(), false);
    assertThat(props.image()).isEqualTo(SpannerTestProperties.DEFAULT_IMAGE);
    assertThat(props.projectId()).isEqualTo(SpannerTestProperties.DEFAULT_PROJECT_ID);
    assertThat(props.instanceId()).isEqualTo(SpannerTestProperties.DEFAULT_INSTANCE_ID);
    assertThat(props.database()).isEqualTo(SpannerTestProperties.DEFAULT_DATABASE);
    assertThat(props.ddlLocations()).containsExactly(SpannerTestProperties.DEFAULT_DDL_LOCATION);

    var custom =
        new SpannerTestProperties(
            true,
            "gcr.io/cloud-spanner-emulator/emulator:1.5.28",
            "p1",
            "i1",
            "d1",
            List.of("classpath:custom.sql"),
            true);
    assertThat(custom.image()).isEqualTo("gcr.io/cloud-spanner-emulator/emulator:1.5.28");
    assertThat(custom.projectId()).isEqualTo("p1");
    assertThat(custom.instanceId()).isEqualTo("i1");
    assertThat(custom.database()).isEqualTo("d1");
    assertThat(custom.ddlLocations()).containsExactly("classpath:custom.sql");
    assertThat(custom.reuse()).isTrue();

    SpannerEmulatorContainer container =
        SpannerTestcontainersAutoConfiguration.createContainer(custom);
    assertThat(container.getDockerImageName())
        .isEqualTo("gcr.io/cloud-spanner-emulator/emulator:1.5.28");
    assertThat(container.isShouldBeReused()).isTrue();

    var postProcessor = new SpannerEmulatorDefaultsEnvironmentPostProcessor();
    assertThat(postProcessor.getOrder())
        .isEqualTo(org.springframework.core.Ordered.LOWEST_PRECEDENCE);
    var env = new org.springframework.mock.env.MockEnvironment();
    postProcessor.postProcessEnvironment(env, new org.springframework.boot.SpringApplication());
    assertThat(env.getProperty("spring.cloud.gcp.spanner.emulator.enabled")).isEqualTo("true");

    var disabledEnv =
        new org.springframework.mock.env.MockEnvironment()
            .withProperty("gsswain.spanner.test.enabled", "false");
    postProcessor.postProcessEnvironment(
        disabledEnv, new org.springframework.boot.SpringApplication());
    assertThat(
            disabledEnv
                .getPropertySources()
                .contains(SpannerEmulatorDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
        .isFalse();
  }

  @Test
  @SuppressWarnings("unchecked")
  void bootstrapperCreatesInstanceDatabaseAndHandlesIdempotentReuse() throws Exception {
    Spanner spanner = mock(Spanner.class);
    InstanceAdminClient instanceAdmin = mock(InstanceAdminClient.class);
    DatabaseAdminClient dbAdmin = mock(DatabaseAdminClient.class);
    when(spanner.getInstanceAdminClient()).thenReturn(instanceAdmin);
    when(spanner.getDatabaseAdminClient()).thenReturn(dbAdmin);

    OperationFuture<Instance, CreateInstanceMetadata> instOp = mock(OperationFuture.class);
    OperationFuture<Database, CreateDatabaseMetadata> dbOp = mock(OperationFuture.class);
    when(instanceAdmin.createInstance(any(InstanceInfo.class))).thenReturn(instOp);
    when(dbAdmin.createDatabase(
            eq("inst"), eq("db"), eq(List.of("CREATE TABLE a (id INT64) PRIMARY KEY (id)"))))
        .thenReturn(dbOp);

    SpannerEmulatorBootstrapper.bootstrap(
        spanner, "proj", "inst", "db", List.of("CREATE TABLE a (id INT64) PRIMARY KEY (id)"));

    verify(instOp).get();
    verify(dbOp).get();
    verify(dbAdmin, never()).updateDatabaseDdl(any(), any(), anyList(), any());

    // Simulate existing instance + existing database + already-existing DDL statement
    var alreadyExists =
        SpannerExceptionFactory.newSpannerException(ErrorCode.ALREADY_EXISTS, "exists");
    when(instOp.get()).thenThrow(new ExecutionException(alreadyExists));
    when(dbOp.get()).thenThrow(new ExecutionException(alreadyExists));
    OperationFuture<Void, UpdateDatabaseDdlMetadata> ddlOp = mock(OperationFuture.class);
    when(dbAdmin.updateDatabaseDdl(
            eq("inst"),
            eq("db"),
            eq(List.of("CREATE TABLE a (id INT64) PRIMARY KEY (id)")),
            isNull()))
        .thenReturn(ddlOp);
    when(ddlOp.get())
        .thenThrow(new ExecutionException(new RuntimeException("Duplicate name in schema: a")));

    SpannerEmulatorBootstrapper.bootstrap(
        spanner, "proj", "inst", "db", List.of("CREATE TABLE a (id INT64) PRIMARY KEY (id)"));
    verify(ddlOp).get();

    // RuntimeException ALREADY_EXISTS path on instance, database, and DDL
    when(instanceAdmin.createInstance(any(InstanceInfo.class)))
        .thenThrow(new RuntimeException("ALREADY_EXISTS: inst"));
    when(dbAdmin.createDatabase(eq("inst"), eq("db"), anyList()))
        .thenThrow(new RuntimeException("ALREADY_EXISTS: db"));
    when(dbAdmin.updateDatabaseDdl(eq("inst"), eq("db"), anyList(), isNull()))
        .thenThrow(new RuntimeException("Table already exists"));

    SpannerEmulatorBootstrapper.bootstrap(
        spanner, "proj", "inst", "db", List.of("CREATE TABLE a (id INT64) PRIMARY KEY (id)"));
  }

  @Test
  @SuppressWarnings("unchecked")
  void bootstrapperRethrowsUnexpectedErrorsAndTruncatesTables() throws Exception {
    Spanner spanner = mock(Spanner.class);
    InstanceAdminClient instanceAdmin = mock(InstanceAdminClient.class);
    DatabaseAdminClient dbAdmin = mock(DatabaseAdminClient.class);
    when(spanner.getInstanceAdminClient()).thenReturn(instanceAdmin);
    when(spanner.getDatabaseAdminClient()).thenReturn(dbAdmin);

    OperationFuture<Instance, CreateInstanceMetadata> instOp = mock(OperationFuture.class);
    when(instanceAdmin.createInstance(any(InstanceInfo.class))).thenReturn(instOp);
    when(instOp.get())
        .thenThrow(new ExecutionException(new IllegalStateException("permission denied")));

    assertThatThrownBy(
            () -> SpannerEmulatorBootstrapper.bootstrap(spanner, "proj", "inst", "db", List.of()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Failed to create Spanner emulator instance");

    // Non-already-exists RuntimeException on instance
    when(instanceAdmin.createInstance(any(InstanceInfo.class)))
        .thenThrow(new IllegalStateException("boom-inst"));
    assertThatThrownBy(
            () -> SpannerEmulatorBootstrapper.bootstrap(spanner, "proj", "inst", "db", List.of()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("boom-inst");

    // Database creation failure + DDL update failure
    OperationFuture<Instance, CreateInstanceMetadata> okInstOp = mock(OperationFuture.class);
    when(instanceAdmin.createInstance(any(InstanceInfo.class))).thenReturn(okInstOp);
    when(okInstOp.get()).thenReturn(null);
    OperationFuture<Database, CreateDatabaseMetadata> dbOp = mock(OperationFuture.class);
    when(dbAdmin.createDatabase(eq("inst"), eq("db"), anyList())).thenReturn(dbOp);
    when(dbOp.get()).thenThrow(new ExecutionException(new IllegalStateException("db err")));
    assertThatThrownBy(
            () -> SpannerEmulatorBootstrapper.bootstrap(spanner, "proj", "inst", "db", List.of()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Failed to create Spanner emulator database");

    OperationFuture<Database, CreateDatabaseMetadata> existsDbOp = mock(OperationFuture.class);
    when(dbAdmin.createDatabase(eq("inst"), eq("db"), anyList())).thenReturn(existsDbOp);
    when(existsDbOp.get())
        .thenThrow(new ExecutionException(new RuntimeException("ALREADY_EXISTS")));
    OperationFuture<Void, UpdateDatabaseDdlMetadata> ddlOp = mock(OperationFuture.class);
    when(dbAdmin.updateDatabaseDdl(eq("inst"), eq("db"), anyList(), isNull())).thenReturn(ddlOp);
    when(ddlOp.get()).thenThrow(new ExecutionException(new IllegalStateException("syntax err")));
    assertThatThrownBy(() ->
            SpannerEmulatorBootstrapper.bootstrap(
                spanner, "proj", "inst", "db", List.of("INVALID DDL")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Failed to apply Spanner DDL statement");

    when(dbAdmin.updateDatabaseDdl(eq("inst"), eq("db"), anyList(), isNull()))
        .thenThrow(new IllegalStateException("runtime ddl err"));
    assertThatThrownBy(() ->
            SpannerEmulatorBootstrapper.bootstrap(
                spanner, "proj", "inst", "db", List.of("INVALID DDL")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("runtime ddl err");

    assertThat(
            SpannerEmulatorBootstrapper.isAlreadyExists(
                SpannerExceptionFactory.newSpannerException(ErrorCode.ALREADY_EXISTS, "dup")))
        .isTrue();
    assertThat(SpannerEmulatorBootstrapper.isAlreadyExists(new RuntimeException("other")))
        .isFalse();
    assertThat(
            SpannerEmulatorBootstrapper.isDuplicateSchemaError(
                new RuntimeException("already exists")))
        .isTrue();
    assertThat(
            SpannerEmulatorBootstrapper.isDuplicateSchemaError(
                new RuntimeException("syntax error")))
        .isFalse();

    DatabaseClient dbClient = mock(DatabaseClient.class);
    ReadContext readCtx = mock(ReadContext.class);
    ResultSet rs = mock(ResultSet.class);
    when(dbClient.singleUse()).thenReturn(readCtx);
    when(readCtx.executeQuery(any(Statement.class))).thenReturn(rs);
    when(rs.next()).thenReturn(true, true, false);
    when(rs.getString(0)).thenReturn("orders", "items");

    assertThat(SpannerEmulatorBootstrapper.truncateAllTables(dbClient)).isEqualTo(2);
    verify(dbClient).write(anyList());

    ResultSet emptyRs = mock(ResultSet.class);
    when(readCtx.executeQuery(any(Statement.class))).thenReturn(emptyRs);
    when(emptyRs.next()).thenReturn(false);
    assertThat(SpannerEmulatorBootstrapper.truncateAllTables(dbClient)).isZero();
  }

  @Test
  void autoConfigurationRegistersDynamicPropertiesCredentialsAndBacksOffWhenDisabled()
      throws Exception {
    var mockContainer = mock(SpannerEmulatorContainer.class);
    when(mockContainer.getEmulatorGrpcEndpoint()).thenReturn("localhost:9010");

    new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(SpannerTestcontainersAutoConfiguration.class))
        .withBean(SpannerEmulatorContainer.class, () -> mockContainer)
        .withPropertyValues(
            "gsswain.spanner.test.project-id=p-test",
            "gsswain.spanner.test.instance-id=i-test",
            "gsswain.spanner.test.database=d-test")
        .run(context -> {
          assertThat(context).hasSingleBean(DynamicPropertyRegistrar.class);
          assertThat(context).hasSingleBean(SpannerEmulatorBootstrapper.class);
          assertThat(context).hasSingleBean(CredentialsProvider.class);
          assertThat(context.getBean(CredentialsProvider.class).getCredentials())
              .isEqualTo(NoCredentials.getInstance());

          Map<String, Object> registered = new LinkedHashMap<>();
          DynamicPropertyRegistry registry =
              (String name, Supplier<Object> supplier) -> registered.put(name, supplier.get());
          context.getBean(DynamicPropertyRegistrar.class).accept(registry);

          assertThat(registered)
              .containsEntry("spring.cloud.gcp.spanner.emulator-host", "localhost:9010")
              .containsEntry("spring.cloud.gcp.spanner.emulator.enabled", "true")
              .containsEntry("spring.cloud.gcp.project-id", "p-test")
              .containsEntry("spring.cloud.gcp.spanner.instance-id", "i-test")
              .containsEntry("spring.cloud.gcp.spanner.database", "d-test")
              .containsEntry("spring.cloud.gcp.credentials.enabled", "false");
        });

    new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(SpannerTestcontainersAutoConfiguration.class))
        .withPropertyValues("gsswain.spanner.test.enabled=false")
        .run(context ->
            assertThat(context).doesNotHaveBean(SpannerTestcontainersAutoConfiguration.class));
  }

  @Test
  @SuppressWarnings({"rawtypes", "unchecked"})
  void extensionNoOpsWhenAnnotationMissingOrEmpty() {
    var extension = new SpannerEmulatorTestExtension();
    var ctx = mock(ExtensionContext.class);
    when(ctx.getRequiredTestClass()).thenReturn((Class) Object.class);
    extension.beforeAll(ctx);

    @EnableSpannerEmulatorTest
    class EmptyAnnotated {}

    when(ctx.getRequiredTestClass()).thenReturn((Class) EmptyAnnotated.class);
    extension.beforeAll(ctx);
  }
}
