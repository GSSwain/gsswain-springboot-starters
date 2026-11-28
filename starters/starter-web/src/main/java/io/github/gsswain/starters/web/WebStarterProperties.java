package io.github.gsswain.starters.web;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for {@code springboot-starter-web} under the {@code gsswain.web} prefix.
 *
 * @param http2 HTTP/2 server default settings
 * @param protobuf Protocol Buffers HTTP message converter settings
 * @param problemDetails RFC 7807 / RFC 9457 ProblemDetail error handling settings
 */
@ConfigurationProperties(prefix = "gsswain.web")
public record WebStarterProperties(Http2 http2, Protobuf protobuf, ProblemDetails problemDetails) {

  public static final List<String> DEFAULT_PROTOBUF_MEDIA_TYPES =
      List.of("application/x-protobuf", "application/protobuf");

  public WebStarterProperties {
    http2 = http2 != null ? http2 : new Http2(true);
    protobuf = protobuf != null ? protobuf : new Protobuf(true, DEFAULT_PROTOBUF_MEDIA_TYPES);
    problemDetails =
        problemDetails != null ? problemDetails : new ProblemDetails(true, true, false);
  }

  /**
   * HTTP/2 server defaults.
   *
   * @param enabled whether {@code server.http2.enabled=true} is applied as a default
   */
  public record Http2(boolean enabled) {
    public Http2() {
      this(true);
    }
  }

  /**
   * Protocol Buffers converter configuration.
   *
   * @param enabled whether {@code ProtobufHttpMessageConverter} is auto-configured
   * @param supportedMediaTypes binary Protobuf media types supported by the converter
   */
  public record Protobuf(boolean enabled, List<String> supportedMediaTypes) {
    public Protobuf {
      supportedMediaTypes =
          supportedMediaTypes == null || supportedMediaTypes.isEmpty()
              ? DEFAULT_PROTOBUF_MEDIA_TYPES
              : List.copyOf(supportedMediaTypes);
    }
  }

  /**
   * RFC 7807 / RFC 9457 {@code ProblemDetail} error handling configuration.
   *
   * @param enabled whether global ProblemDetail handling is enabled
   * @param includeTraceId whether active Micrometer traceId is attached to ProblemDetail responses
   * @param includeStacktrace whether internal exception details may be attached (default false)
   */
  public record ProblemDetails(boolean enabled, boolean includeTraceId, boolean includeStacktrace) {
    public ProblemDetails() {
      this(true, true, false);
    }
  }
}
