# `springboot-starter-webclient`

Server-agnostic dual outbound HTTP client starter on **Spring Boot 4.1.3** supporting **both** reactive `WebClient` (Reactor Netty HTTP/2) and blocking `RestClient` (JDK 25 `HttpClient` HTTP/2, Virtual Thread friendly) with binary Protocol Buffers codecs, W3C `traceparent` observation propagation, bounded timeouts/pools, and named client overrides.

## Coordinates & Usage

Apply the single-version convention plugin and declare the starter with **no version**:

```kotlin
plugins {
    id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_<ddMMYYYY>_<buildNumber>"
}

dependencies {
    implementation("io.github.gsswain.starters:springboot-starter-webclient")
    testImplementation("io.github.gsswain.starters:springboot-starter-webclient-test")
}
```

## What's Included

- Transitive `springboot-starter-core`, `spring-boot-starter-webclient`, `spring-boot-starter-restclient`, `io.projectreactor.netty:reactor-netty-http`, and `com.google.protobuf:protobuf-java:4.36.2`.
- **Zero web-server bleed:** Pulls neither Tomcat/WebMVC nor WebFlux server auto-configurations — safe in Servlet apps (`starter-web`), Reactive apps (`starter-webflux`), and non-web workers alike (enforced by ArchUnit `WebClientStarterArchitectureTest`).
- **Reactive `WebClient` (`ReactiveWebClientAutoConfiguration`):** Configures Reactor Netty `ConnectionProvider`, `ChannelOption.CONNECT_TIMEOUT_MILLIS`, Netty `ReadTimeoutHandler`/`WriteTimeoutHandler`, `responseTimeout`, HTTP/2 protocol negotiation (`H2` + `H2C` + `HTTP11`, or prior-knowledge `H2C` when opted in), `ProtobufDecoder`/`ProtobufEncoder` with `maxInMemorySize` cap, and `ObservationRegistry` W3C trace propagation.
- **Blocking `RestClient` (`BlockingRestClientAutoConfiguration`):** Configures JDK 25 `java.net.http.HttpClient` (`Version.HTTP_2`) + `JdkClientHttpRequestFactory` with connect/read timeouts, `ClientBinaryProtobufHttpMessageConverter` (supporting both `application/x-protobuf` and `application/protobuf` with exact `Content-Length` for HTTP/2 `h2c` POST compatibility), and `ObservationRegistry` W3C trace propagation.
- **Named client factory (`GsswainHttpClientFactory`):** Creates isolated `WebClient` and `RestClient` instances by logical client name (`gsswain.webclient.clients.<name>.*`) without mutating shared builders.

## Configuration Properties (`gsswain.webclient.*`)

| Property | Default | Description |
|---|---|---|
| `gsswain.webclient.http2.enabled` | `true` | Enables HTTP/2 negotiation on both `WebClient` and `RestClient`. |
| `gsswain.webclient.http2.h2c-prior-knowledge` | `false` | Forces cleartext `H2C` prior knowledge on Reactor Netty when `true`. |
| `gsswain.webclient.timeouts.connect` | `3s` | TCP connect timeout (must be strictly positive). |
| `gsswain.webclient.timeouts.read` | `10s` | Socket read timeout (must be strictly positive). |
| `gsswain.webclient.timeouts.write` | `10s` | Socket write timeout (must be strictly positive). |
| `gsswain.webclient.timeouts.response` | `15s` | End-to-end Reactor Netty response timeout (must be strictly positive). |
| `gsswain.webclient.pool.max-connections` | `500` | Reactor Netty max pooled connections. |
| `gsswain.webclient.pool.max-idle-time` | `20s` | Max idle connection lifetime in pool. |
| `gsswain.webclient.pool.max-life-time` | `5m` | Max total connection lifetime in pool. |
| `gsswain.webclient.pool.pending-acquire-timeout` | `5s` | Max wait to acquire a connection from pool. |
| `gsswain.webclient.protobuf.enabled` | `true` | Registers Protobuf codecs/converters on both clients. |
| `gsswain.webclient.protobuf.max-in-memory-size` | `2MB` | Max buffered response payload for `WebClient`. |
| `gsswain.webclient.observability.enabled` | `true` | Attaches Micrometer `ObservationRegistry` and W3C `traceparent` headers. |
| `gsswain.webclient.clients.<name>.base-url` | *(none)* | Per-client base URL for `GsswainHttpClientFactory`. |
| `gsswain.webclient.clients.<name>.timeouts.*` | *(inherits global)* | Per-client timeout overrides. |
| `gsswain.webclient.clients.<name>.http2.*` | *(inherits global)* | Per-client HTTP/2 overrides. |

## Auto-Configured Beans & Override Hooks

| Auto-Configuration | Bean | Class |
|---|---|---|
| `ReactiveWebClientAutoConfiguration` | `gsswainReactorClientHttpConnector` | `org.springframework.http.client.reactive.ReactorClientHttpConnector` |
| `ReactiveWebClientAutoConfiguration` | `gsswainWebClientCustomizer` | `org.springframework.boot.webclient.WebClientCustomizer` |
| `BlockingRestClientAutoConfiguration` | `gsswainJdkClientHttpRequestFactory` | `org.springframework.http.client.JdkClientHttpRequestFactory` |
| `BlockingRestClientAutoConfiguration` | `gsswainRestClientCustomizer` | `org.springframework.boot.restclient.RestClientCustomizer` |
| `GsswainClientFactoryAutoConfiguration` | `gsswainHttpClientFactory` | `io.github.gsswain.starters.webclient.GsswainHttpClientFactory` |

## Verification

```bash
./gradlew :starters:starter-webclient:qualityCheck
```
