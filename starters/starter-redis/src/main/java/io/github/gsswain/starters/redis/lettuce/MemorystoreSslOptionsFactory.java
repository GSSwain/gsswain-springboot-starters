package io.github.gsswain.starters.redis.lettuce;

import io.github.gsswain.starters.redis.RedisStarterProperties;
import io.lettuce.core.SslOptions;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.Collection;
import java.util.Objects;
import javax.net.ssl.TrustManagerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

/**
 * Builds Lettuce {@link SslOptions} with optional Google Cloud Memorystore server CA PEM truststore
 * loading.
 */
public final class MemorystoreSslOptionsFactory {

  private final ResourceLoader resourceLoader;

  /**
   * Creates a factory using the active Spring {@link ResourceLoader}.
   *
   * @param resourceLoader Spring resource loader
   */
  public MemorystoreSslOptionsFactory(ResourceLoader resourceLoader) {
    this.resourceLoader = Objects.requireNonNull(resourceLoader, "resourceLoader must not be null");
  }

  /**
   * Builds {@link SslOptions} for Memorystore TLS connections.
   *
   * @param tls TLS configuration properties
   * @return configured Lettuce {@link SslOptions}
   */
  public SslOptions create(RedisStarterProperties.Tls tls) {
    Objects.requireNonNull(tls, "tls must not be null");
    SslOptions.Builder builder = SslOptions.builder().jdkSslProvider();
    if (tls.caCertificate() == null || tls.caCertificate().isBlank()) {
      return builder.build();
    }

    Resource resource = resourceLoader.getResource(tls.caCertificate());
    if (!resource.exists()) {
      throw new IllegalStateException(
          "Memorystore Redis CA certificate resource does not exist: " + tls.caCertificate());
    }

    try (InputStream in = resource.getInputStream()) {
      byte[] pemBytes = in.readAllBytes();
      CertificateFactory factory = CertificateFactory.getInstance("X.509");
      Collection<? extends Certificate> certs =
          factory.generateCertificates(new ByteArrayInputStream(pemBytes));
      if (certs.isEmpty()) {
        throw new IllegalStateException(
            "Memorystore Redis CA certificate resource contains no X.509 certificates: "
                + tls.caCertificate());
      }

      KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
      trustStore.load(null, null);
      int idx = 0;
      for (Certificate cert : certs) {
        trustStore.setCertificateEntry("memorystore-ca-" + idx++, cert);
      }

      TrustManagerFactory tmf =
          TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
      tmf.init(trustStore);
      return builder.trustManager(tmf).build();
    } catch (IllegalStateException ex) {
      throw ex;
    } catch (IOException | java.security.GeneralSecurityException ex) {
      throw new IllegalStateException(
          "Failed to load Memorystore Redis CA certificate from: " + tls.caCertificate(), ex);
    }
  }
}
