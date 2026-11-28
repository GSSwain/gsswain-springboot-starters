package io.github.gsswain.starters.webclient.test;

import com.github.tomakehurst.wiremock.client.WireMock;
import io.github.gsswain.starters.core.test.containers.TestcontainersDefaults;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/**
 * Testcontainers 2.x wrapper around {@code wiremock/wiremock} with HTTP and HTTPS/HTTP2 ports
 * exposed, standardized startup timeouts, and reusable container support.
 */
public class WireMockTestContainer extends GenericContainer<WireMockTestContainer> {

  public static final String DEFAULT_IMAGE = "wiremock/wiremock:3.13.2";
  public static final int HTTP_PORT = 8080;
  public static final int HTTPS_PORT = 8443;

  public WireMockTestContainer() {
    this(DEFAULT_IMAGE, true);
  }

  public WireMockTestContainer(String dockerImageName, boolean reuse) {
    super(dockerImageName);
    withExposedPorts(HTTP_PORT, HTTPS_PORT);
    withCommand("--port", String.valueOf(HTTP_PORT), "--https-port", String.valueOf(HTTPS_PORT));
    waitingFor(Wait.forHttp("/__admin/mappings").forPort(HTTP_PORT).forStatusCode(200));
    TestcontainersDefaults.configure(this, reuse);
  }

  /**
   * Returns the HTTP base URL pointing to the container's mapped WireMock port.
   *
   * @return HTTP base URL (e.g., {@code http://localhost:32768})
   */
  public String baseUrl() {
    return "http://" + getHost() + ":" + getMappedPort(HTTP_PORT);
  }

  /**
   * Returns the HTTPS base URL pointing to the container's mapped WireMock TLS/HTTP2 port.
   *
   * @return HTTPS base URL
   */
  public String httpsBaseUrl() {
    return "https://" + getHost() + ":" + getMappedPort(HTTPS_PORT);
  }

  /**
   * Creates a {@link WireMock} admin client connected to this container.
   *
   * @return WireMock client
   */
  public WireMock createWireMockClient() {
    return new WireMock(getHost(), getMappedPort(HTTP_PORT));
  }
}
