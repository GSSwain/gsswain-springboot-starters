package io.github.gsswain.starters.webflux.test;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.Message;
import java.util.Objects;
import java.util.function.Consumer;
import org.springframework.http.MediaType;
import org.springframework.http.codec.protobuf.ProtobufDecoder;
import org.springframework.http.codec.protobuf.ProtobufEncoder;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.client.ExchangeStrategies;

/**
 * {@link WebTestClient} helpers for configuring reactive Protocol Buffers codecs and asserting
 * binary {@code application/x-protobuf} responses.
 */
public final class ProtobufWebTestClientSupport {

  public static final MediaType APPLICATION_X_PROTOBUF =
      MediaType.parseMediaType("application/x-protobuf");
  public static final MediaType APPLICATION_PROTOBUF =
      MediaType.parseMediaType("application/protobuf");

  private ProtobufWebTestClientSupport() {}

  /**
   * Mutates {@code client} to register {@link ProtobufEncoder} and {@link ProtobufDecoder} in its
   * {@link ExchangeStrategies}.
   *
   * @param client base WebTestClient
   * @return mutated WebTestClient with Protobuf codecs
   */
  public static WebTestClient withProtobufCodecs(WebTestClient client) {
    Objects.requireNonNull(client, "client must not be null");
    ExchangeStrategies strategies =
        ExchangeStrategies.builder()
            .codecs(codecs -> {
              codecs.customCodecs().register(new ProtobufEncoder());
              codecs.customCodecs().register(new ProtobufDecoder());
            })
            .build();
    return client.mutate().exchangeStrategies(strategies).build();
  }

  /**
   * Sends a {@code POST} request carrying a binary Protobuf body with {@code Content-Type} and
   * {@code Accept} set to {@code application/x-protobuf}.
   *
   * @param client WebTestClient (configured with Protobuf codecs)
   * @param uri target URI
   * @param body Protobuf message payload
   * @return response assertion spec
   */
  public static WebTestClient.ResponseSpec postProtobuf(
      WebTestClient client, String uri, Message body) {
    Objects.requireNonNull(client, "client must not be null");
    Objects.requireNonNull(uri, "uri must not be null");
    Objects.requireNonNull(body, "body must not be null");
    return client
        .post()
        .uri(uri)
        .contentType(APPLICATION_X_PROTOBUF)
        .accept(APPLICATION_X_PROTOBUF)
        .bodyValue(body)
        .exchange();
  }

  /**
   * Asserts that the response carries a Protobuf media type, decodes the payload as {@code
   * messageType}, and invokes {@code assertions}.
   *
   * @param responseSpec WebTestClient response spec
   * @param messageType expected Protobuf message class
   * @param assertions assertion callback
   * @param <T> Protobuf message type
   */
  public static <T extends Message> void expectProtobuf(
      WebTestClient.ResponseSpec responseSpec, Class<T> messageType, Consumer<T> assertions) {
    Objects.requireNonNull(responseSpec, "responseSpec must not be null");
    Objects.requireNonNull(messageType, "messageType must not be null");
    Objects.requireNonNull(assertions, "assertions must not be null");
    responseSpec
        .expectHeader()
        .valueMatches("Content-Type", ".*protobuf.*")
        .expectBody(messageType)
        .value(assertions);
  }

  /**
   * Asserts that the response decodes to a Protobuf message equal to {@code expected}.
   *
   * @param responseSpec WebTestClient response spec
   * @param expected expected Protobuf message
   * @param <T> Protobuf message type
   */
  @SuppressWarnings("unchecked")
  public static <T extends Message> void expectProtobufEquals(
      WebTestClient.ResponseSpec responseSpec, T expected) {
    Objects.requireNonNull(expected, "expected must not be null");
    expectProtobuf(
        responseSpec,
        (Class<T>) expected.getClass(),
        actual -> assertThat(actual).isEqualTo(expected));
  }
}
