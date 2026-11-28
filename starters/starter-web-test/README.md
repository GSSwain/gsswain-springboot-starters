# `springboot-starter-web-test`

Companion test starter for [`springboot-starter-web`](../starter-web/README.md) bundling Spring Boot 4's modular `spring-boot-starter-webmvc-test`, `MockMvc` Protocol Buffers helpers, RFC 7807 `ProblemDetail` matchers, and Testcontainers 2.x JUnit 6 support.

## Coordinates & Usage

```kotlin
dependencies {
    testImplementation("io.github.gsswain.starters:springboot-starter-web-test")
}
```

## What's Included

- Transitive `springboot-starter-web`, `springboot-starter-core-test`, `spring-boot-starter-webmvc-test` (JUnit 6, `@WebMvcTest` under `org.springframework.boot.webmvc.test.autoconfigure`, `MockMvc` / `MockMvcTester`, `@MockitoBean`), `protobuf-java`, and `org.testcontainers:testcontainers-junit-jupiter`.

## Test Helpers & Annotations (`io.github.gsswain.starters.web.test`)

| Helper / Annotation | Purpose |
|---|---|
| `ProtobufMockMvcSupport` | `protobufBody(Message)`, `acceptProtobuf()`, `protobufContent(Class<T>, Consumer<T>)`, `protobufEquals(Message)` for `application/x-protobuf` / `application/protobuf` MockMvc tests. |
| `ProblemDetailResultMatchers` | `isProblemDetail(HttpStatus)`, `hasTraceId()`, `hasFieldError(String)` asserting RFC 7807 JSON via Jackson 3 (`tools.jackson.*`). |
| `@WebIntegrationTest` | Meta-annotation combining `@SpringBootTest(webEnvironment = RANDOM_PORT)` and `@AutoConfigureMockMvc` (`org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`). |

### Example

```java
@WebIntegrationTest
class OrderControllerTest {

  @Autowired MockMvc mockMvc;

  @Test
  void echoesProtobufOrder() throws Exception {
    mockMvc.perform(post("/api/orders").with(ProtobufMockMvcSupport.protobufBody(request)))
        .andExpect(status().isOk())
        .andExpect(ProtobufMockMvcSupport.protobufEquals(expected));
  }
}
```

## Verification

```bash
./gradlew :starters:starter-web-test:qualityCheck
```
