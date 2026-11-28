package io.github.gsswain.starters.webflux;

import java.util.Set;
import org.springframework.http.MediaType;

/**
 * Helper for detecting binary HTTP media types ({@code application/x-protobuf}, {@code
 * application/protobuf}, {@code application/octet-stream}, etc.) that must never be buffered or
 * logged as text by reactive {@code WebFilter}s.
 */
public final class BinarySafeMediaTypes {

  private static final Set<String> BINARY_APPLICATION_SUBTYPES =
      Set.of("x-protobuf", "protobuf", "octet-stream", "grpc", "pdf", "zip");

  private BinarySafeMediaTypes() {}

  /**
   * Returns {@code true} if {@code mediaType} represents a binary payload that should not be
   * buffered or string-logged.
   *
   * @param mediaType HTTP media type (nullable)
   * @return {@code true} for binary media types
   */
  public static boolean isBinary(MediaType mediaType) {
    if (mediaType == null) {
      return false;
    }
    String type = mediaType.getType();
    if ("image".equalsIgnoreCase(type)
        || "audio".equalsIgnoreCase(type)
        || "video".equalsIgnoreCase(type)) {
      return true;
    }
    if ("application".equalsIgnoreCase(type)) {
      String subtype = mediaType.getSubtype().toLowerCase();
      return BINARY_APPLICATION_SUBTYPES.contains(subtype) || subtype.endsWith("+protobuf");
    }
    return false;
  }

  /**
   * Determines whether body logging should be skipped for the given media type under the active
   * {@link WebFluxStarterProperties}.
   *
   * @param mediaType request or response media type
   * @param properties WebFlux starter properties
   * @return {@code true} if body logging must be skipped
   */
  public static boolean shouldSkipBodyLogging(
      MediaType mediaType, WebFluxStarterProperties properties) {
    return properties != null && properties.logging().skipBinaryPayloads() && isBinary(mediaType);
  }
}
