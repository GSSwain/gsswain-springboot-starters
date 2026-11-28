# `springboot-starter-webflux-test`

Companion test starter for [`springboot-starter-webflux`](../starter-webflux/README.md) bundling Spring Boot 4's modular `spring-boot-starter-webflux-test`, `reactor-test` (`StepVerifier`), `WebTestClient` Protocol Buffers helpers, RFC 7807 assertions, Reactor context-propagation assertions, and Testcontainers 2.x JUnit 6 support.

## Coordinates & Usage

```kotlin
dependencies {
    testImplementation("io.github.gsswain.starters:springboot-starter-webflux-test")
}
```

## What's Included

- Transitive `springboot-starter-webflux`, `springboot-starter-core-test`, `spring-boot-starter-webflux-test` (JUnit 6, `@WebFluxTest`, `WebTestClient`, `@MockitoBean`), `io.projectreactor:reactor-test`, `protobuf-java`, and `org.testcontainers:testcontainers-junit-jupiter`.

## Test Helpers & Annotations (`io.github.gsswain.starters.webflux.test`)

| Helper / Annotation | Purpose |
|---|---|
| `ProtobufWebTestClientSupport` | `withProtobufCodecs(WebTestClient)`, `postProtobuf(WebTestClient, String, Message)`, `expectProtobuf(ResponseSpec, Class<T>, Consumer<T>)`, `expectProtobufEquals(ResponseSpec, T)`. |
| `ProblemDetailWebTestClientAssertions` | `expectProblemDetail(ResponseSpec, HttpStatus)` and `assertHasTraceId(JsonNode)` backed by Jackson 3 (`tools.jackson.*`). |
| `ReactiveContextPropagationAssertions` | `assertMdcPreservedAcrossHop(String, String, Mono<String>)` and `requireValidTraceparentAndExtractTraceId(String)`. |
| `@WebFluxIntegrationTest` | Meta-annotation combining `@SpringBootTest(webEnvironment = RANDOM_PORT)` and Boot 4's `@AutoConfigureWebTestClient` (`org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient`). |

### Example

```java
@WebFluxIntegrationTest
class EventControllerTest {

  @Autowired WebTestClient webTestClient;

  @Test
  void exchangesProtobufReactively() {
    WebTestClient protoClient = ProtobufWebTestClientSupport.withProtobufCodecs(webTestClient);
    ProtobufWebTestClientSupport.expectProtobufEquals(
        ProtobufWebTestClientSupport.postProtobuf(protoClient, "/api/events", request),
        expected);
  }
}
```

## Verification

```bash
./gradlew :starters:starter-webflux-test:qualityCheck
```
