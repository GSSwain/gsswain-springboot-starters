package io.github.gsswain.starters.redis.lettuce;

import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import io.lettuce.core.RedisCredentials;
import io.lettuce.core.RedisCredentialsProvider;
import java.io.IOException;
import java.util.Objects;
import reactor.core.publisher.Mono;

/**
 * Lettuce {@link RedisCredentialsProvider} supplying short-lived GCP IAM OAuth2 access tokens for
 * Cloud Memorystore for Redis IAM authentication. Never logs token values.
 */
public final class GcpIamRedisCredentialsProvider implements RedisCredentialsProvider {

  private final GoogleCredentials credentials;
  private final String username;

  /**
   * Creates a credentials provider backed by {@link GoogleCredentials}.
   *
   * @param credentials GCP credentials used to refresh OAuth2 access tokens
   * @param username Redis ACL username (typically {@code default})
   */
  public GcpIamRedisCredentialsProvider(GoogleCredentials credentials, String username) {
    this.credentials = Objects.requireNonNull(credentials, "credentials must not be null");
    this.username = Objects.requireNonNull(username, "username must not be null");
  }

  @Override
  public Mono<RedisCredentials> resolveCredentials() {
    return Mono.fromCallable(this::fetchCredentials);
  }

  private RedisCredentials fetchCredentials() {
    try {
      credentials.refreshIfExpired();
      AccessToken token = credentials.getAccessToken();
      if (token == null || token.getTokenValue() == null || token.getTokenValue().isBlank()) {
        throw new IllegalStateException("GCP IAM access token for Redis was empty");
      }
      return RedisCredentials.just(username, token.getTokenValue());
    } catch (IOException ex) {
      throw new IllegalStateException("Failed to refresh GCP IAM credentials for Redis", ex);
    }
  }
}
