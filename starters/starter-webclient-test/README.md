# `springboot-starter-webclient-test`

Companion test starter for [`springboot-starter-webclient`](../starter-webclient/README.md) providing a Testcontainers 2.0.5 WireMock Docker container (`wiremock/wiremock:3.13.2` + `org.wiremock:wiremock-jetty12:3.13.2`), a JUnit 6 extension with automatic client base-URL property binding, and binary Protobuf + W3C `traceparent` verification helpers.

## Coordinates & Usage

```kotlin
dependencies {
    testImplementation("io.github.gsswain.starters:springboot-starter-webclient-test")
}
```

## What's Included

- Transitive `springboot-starter-webclient`, `springboot-starter-core-test`, `org.testcontainers:testcontainers-junit-jupiter`, `org.wiremock:wiremock-jetty12`, and `com.google.protobuf:protobuf-java`.

## Test Helpers & Annotations (`io.github.gsswain.starters.webclient.test`)

| Helper / Annotation | Purpose |
|---|---|
| `WireMockTestContainer` | Testcontainers 2.x `GenericContainer` running `wiremock/wiremock:3.13.2` with HTTP (`8080`) & HTTPS/HTTP2 (`8443`) ports, `TestcontainersDefaults` timeouts/reuse, `baseUrl()`, `httpsBaseUrl()`, and `createWireMockClient()`. |
| `@EnableWireMockContainer` | JUnit 6 annotation (`clientNames`, `reuse`, `image`) backed by `WireMockContainerExtension`: starts/reuses the container, resets stubs & requests before each test, binds `gsswain.webclient.clients.<name>.base-url` system properties, and injects `WireMock` / `WireMockTestContainer` parameters. |
| `ProtobufWireMockSupport` | `protobufResponse(Message)`, `protobufResponse(int, Message)`, `matchingProtobufBody(Message)`, and `verifyW3cTraceparentHeader(WireMock, String)` (validates W3C Trace Context via `TracingTestSupport`). |

### Example

```java
@EnableWireMockContainer(clientNames = {"inventory"})
class InventoryClientIntegrationTest {

  @Test
  void verifiesProtobufAndW3cTraceparent(WireMock wireMock, WireMockTestContainer container) {
    wireMock.register(
        post(urlEqualTo("/inventory/check"))
            .withRequestBody(ProtobufWireMockSupport.matchingProtobufBody(request))
            .willReturn(ProtobufWireMockSupport.protobufResponse(response)));

    // Execute WebClient or RestClient call against GsswainHttpClientFactory...
    ProtobufWireMockSupport.verifyW3cTraceparentHeader(wireMock, "/inventory/check");
  }
}
```

## Verification

```bash
./gradlew :starters:starter-webclient-test:qualityCheck
```
