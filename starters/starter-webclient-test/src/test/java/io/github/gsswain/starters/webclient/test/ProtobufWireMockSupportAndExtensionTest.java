package io.github.gsswain.starters.webclient.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.http.ResponseDefinition;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import io.github.gsswain.starters.webclient.test.proto.WebClientTestFixture;
import java.lang.reflect.Parameter;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;

class ProtobufWireMockSupportAndExtensionTest {

  @Test
  void buildsProtobufResponsesMatchersAndVerifiesTraceparent() {
    WebClientTestFixture msg =
        WebClientTestFixture.newBuilder().setId("1").setPayload("hello").build();

    ResponseDefinition resp = ProtobufWireMockSupport.protobufResponse(msg).build();
    assertThat(resp.getStatus()).isEqualTo(200);
    assertThat(resp.getHeaders().getContentTypeHeader().firstValue())
        .isEqualTo("application/x-protobuf");
    assertThat(resp.getByteBody()).isEqualTo(msg.toByteArray());

    ResponseDefinition created = ProtobufWireMockSupport.protobufResponse(201, msg).build();
    assertThat(created.getStatus()).isEqualTo(201);

    assertThat(
            ProtobufWireMockSupport.matchingProtobufBody(msg)
                .match(msg.toByteArray())
                .isExactMatch())
        .isTrue();

    WireMock wireMock = mock(WireMock.class);
    LoggedRequest validReq = mock(LoggedRequest.class);
    when(validReq.getHeader("traceparent"))
        .thenReturn("00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");
    when(wireMock.find(any())).thenReturn(List.of(validReq));

    String traceparent = ProtobufWireMockSupport.verifyW3cTraceparentHeader(wireMock, "/api/test");
    assertThat(traceparent).isEqualTo("00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");

    when(wireMock.find(any())).thenReturn(List.of());
    assertThatThrownBy(() -> ProtobufWireMockSupport.verifyW3cTraceparentHeader(wireMock, "/empty"))
        .isInstanceOf(AssertionError.class);

    LoggedRequest invalidReq = mock(LoggedRequest.class);
    when(invalidReq.getHeader("traceparent")).thenReturn("not-valid");
    when(wireMock.find(any())).thenReturn(List.of(invalidReq));
    assertThatThrownBy(() -> ProtobufWireMockSupport.verifyW3cTraceparentHeader(wireMock, "/bad"))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void containerConfigurationAndExtensionLifecycleManagePropertiesAndParameters() throws Exception {
    WireMockTestContainer container = new WireMockTestContainer();
    assertThat(container.getDockerImageName()).isEqualTo(WireMockTestContainer.DEFAULT_IMAGE);
    assertThat(container.getExposedPorts())
        .containsExactlyInAnyOrder(
            WireMockTestContainer.HTTP_PORT, WireMockTestContainer.HTTPS_PORT);
    assertThat(container.isShouldBeReused()).isTrue();

    WireMockTestContainer mockContainer = mock(WireMockTestContainer.class);
    WireMock mockClient = mock(WireMock.class);
    when(mockContainer.baseUrl()).thenReturn("http://localhost:18080");
    when(mockContainer.createWireMockClient()).thenReturn(mockClient);
    when(mockContainer.isShouldBeReused()).thenReturn(false);

    WireMockContainerExtension extension =
        new WireMockContainerExtension((image, reuse) -> mockContainer);

    ExtensionContext.Store store = mockStore();
    ExtensionContext extCtx = mock(ExtensionContext.class);
    when(extCtx.getTestClass()).thenReturn(Optional.of(AnnotatedSample.class));
    when(extCtx.getStore(any())).thenReturn(store);

    String propKey = WireMockContainerExtension.propertyKey("orders");
    System.setProperty(propKey, "http://previous");
    try {
      extension.beforeAll(extCtx);
      verify(mockContainer).start();
      assertThat(System.getProperty(propKey)).isEqualTo("http://localhost:18080");

      extension.beforeEach(extCtx);
      verify(mockClient).resetMappings();
      verify(mockClient).resetRequests();

      Parameter wmParam =
          AnnotatedSample.class.getDeclaredMethod(
                  "sampleMethod", WireMock.class, WireMockTestContainer.class, String.class)
              .getParameters()[0];
      Parameter containerParam =
          AnnotatedSample.class.getDeclaredMethod(
                  "sampleMethod", WireMock.class, WireMockTestContainer.class, String.class)
              .getParameters()[1];
      Parameter otherParam =
          AnnotatedSample.class.getDeclaredMethod(
                  "sampleMethod", WireMock.class, WireMockTestContainer.class, String.class)
              .getParameters()[2];

      ParameterContext p1 = mock(ParameterContext.class);
      when(p1.getParameter()).thenReturn(wmParam);
      ParameterContext p2 = mock(ParameterContext.class);
      when(p2.getParameter()).thenReturn(containerParam);
      ParameterContext p3 = mock(ParameterContext.class);
      when(p3.getParameter()).thenReturn(otherParam);

      assertThat(extension.supportsParameter(p1, extCtx)).isTrue();
      assertThat(extension.supportsParameter(p2, extCtx)).isTrue();
      assertThat(extension.supportsParameter(p3, extCtx)).isFalse();
      assertThat(extension.resolveParameter(p1, extCtx)).isSameAs(mockClient);
      assertThat(extension.resolveParameter(p2, extCtx)).isSameAs(mockContainer);

      extension.afterAll(extCtx);
      verify(mockContainer).stop();
      assertThat(System.getProperty(propKey)).isEqualTo("http://previous");
    } finally {
      System.clearProperty(propKey);
    }

    // Reused container should NOT be stopped on afterAll
    WireMockTestContainer reused = mock(WireMockTestContainer.class);
    when(reused.baseUrl()).thenReturn("http://localhost:18081");
    when(reused.createWireMockClient()).thenReturn(mockClient);
    when(reused.isShouldBeReused()).thenReturn(true);
    WireMockContainerExtension reusedExt = new WireMockContainerExtension((i, r) -> reused);
    ExtensionContext.Store store2 = mockStore();
    ExtensionContext extCtx2 = mock(ExtensionContext.class);
    when(extCtx2.getTestClass()).thenReturn(Optional.of(AnnotatedSample.class));
    when(extCtx2.getStore(any())).thenReturn(store2);

    reusedExt.beforeAll(extCtx2);
    reusedExt.afterAll(extCtx2);
    verify(reused, never()).stop();
    assertThat(System.getProperty(propKey)).isNull();
  }

  @EnableWireMockContainer(
      clientNames = {"orders"},
      reuse = false)
  static class AnnotatedSample {
    void sampleMethod(WireMock wm, WireMockTestContainer container, String other) {}
  }

  private static ExtensionContext.Store mockStore() {
    java.util.Map<Object, Object> map = new java.util.HashMap<>();
    ExtensionContext.Store store = mock(ExtensionContext.Store.class);
    org.mockito.Mockito.doAnswer(
            inv -> {
              map.put(inv.getArgument(0), inv.getArgument(1));
              return null;
            })
        .when(store)
        .put(any(), any());
    when(store.get(any(), any(Class.class)))
        .thenAnswer(inv -> {
          Class<?> type = inv.getArgument(1);
          return type.cast(map.get(inv.getArgument(0)));
        });
    when(store.remove(any(), any(Class.class)))
        .thenAnswer(inv -> {
          Class<?> type = inv.getArgument(1);
          return type.cast(map.remove(inv.getArgument(0)));
        });
    return store;
  }
}
