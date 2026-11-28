package io.github.gsswain.starters.webclient.test;

import com.github.tomakehurst.wiremock.client.WireMock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;

/**
 * JUnit 6 extension backing {@link EnableWireMockContainer}. Starts a {@link WireMockTestContainer}
 * before tests, binds {@code gsswain.webclient.clients.<name>.base-url} system properties, resets
 * stubs/requests before each test, and resolves {@link WireMock} and {@link WireMockTestContainer}
 * parameters.
 */
public class WireMockContainerExtension
    implements BeforeAllCallback, BeforeEachCallback, AfterAllCallback, ParameterResolver {

  private static final ExtensionContext.Namespace NAMESPACE =
      ExtensionContext.Namespace.create(WireMockContainerExtension.class);
  private static final String KEY_CONTAINER = "container";
  private static final String KEY_CLIENT = "client";
  private static final String KEY_PREVIOUS_PROPS = "previousProps";

  private final BiFunction<String, Boolean, WireMockTestContainer> containerFactory;

  public WireMockContainerExtension() {
    this(WireMockTestContainer::new);
  }

  WireMockContainerExtension(BiFunction<String, Boolean, WireMockTestContainer> containerFactory) {
    this.containerFactory = containerFactory;
  }

  @Override
  public void beforeAll(ExtensionContext context) {
    Optional<EnableWireMockContainer> annotation =
        context.getTestClass().map(cls -> cls.getAnnotation(EnableWireMockContainer.class));
    String image =
        annotation.map(EnableWireMockContainer::image).orElse(WireMockTestContainer.DEFAULT_IMAGE);
    boolean reuse = annotation.map(EnableWireMockContainer::reuse).orElse(true);
    String[] clientNames =
        annotation.map(EnableWireMockContainer::clientNames).orElse(new String[0]);

    WireMockTestContainer container = containerFactory.apply(image, reuse);
    container.start();
    WireMock client = container.createWireMockClient();

    Map<String, String> previousProps = new LinkedHashMap<>();
    String baseUrl = container.baseUrl();
    for (String name : clientNames) {
      String prop = propertyKey(name);
      previousProps.put(prop, System.getProperty(prop));
      System.setProperty(prop, baseUrl);
    }

    ExtensionContext.Store store = context.getStore(NAMESPACE);
    store.put(KEY_CONTAINER, container);
    store.put(KEY_CLIENT, client);
    store.put(KEY_PREVIOUS_PROPS, previousProps);
  }

  @Override
  public void beforeEach(ExtensionContext context) {
    WireMock client = context.getStore(NAMESPACE).get(KEY_CLIENT, WireMock.class);
    if (client != null) {
      client.resetMappings();
      client.resetRequests();
    }
  }

  @Override
  @SuppressWarnings("unchecked")
  public void afterAll(ExtensionContext context) {
    ExtensionContext.Store store = context.getStore(NAMESPACE);
    Map<String, String> previousProps = store.remove(KEY_PREVIOUS_PROPS, Map.class);
    if (previousProps != null) {
      previousProps.forEach((key, prev) -> {
        if (prev == null) {
          System.clearProperty(key);
        } else {
          System.setProperty(key, prev);
        }
      });
    }
    WireMockTestContainer container = store.remove(KEY_CONTAINER, WireMockTestContainer.class);
    if (container != null && !container.isShouldBeReused()) {
      container.stop();
    }
  }

  @Override
  public boolean supportsParameter(
      ParameterContext parameterContext, ExtensionContext extensionContext) {
    Class<?> type = parameterContext.getParameter().getType();
    return type == WireMock.class || type == WireMockTestContainer.class;
  }

  @Override
  public Object resolveParameter(
      ParameterContext parameterContext, ExtensionContext extensionContext) {
    Class<?> type = parameterContext.getParameter().getType();
    ExtensionContext.Store store = extensionContext.getStore(NAMESPACE);
    if (type == WireMock.class) {
      return store.get(KEY_CLIENT, WireMock.class);
    }
    return store.get(KEY_CONTAINER, WireMockTestContainer.class);
  }

  static String propertyKey(String clientName) {
    return "gsswain.webclient.clients." + clientName + ".base-url";
  }
}
