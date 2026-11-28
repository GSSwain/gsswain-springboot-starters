package io.github.gsswain.starters.webclient;

import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Factory for constructing named {@link WebClient} and {@link RestClient} instances configured from
 * global {@code gsswain.webclient.*} defaults plus optional {@code
 * gsswain.webclient.clients.<name>.*} overrides.
 */
public interface GsswainHttpClientFactory {

  /**
   * Builds a reactive {@link WebClient} for {@code clientName}.
   *
   * @param clientName logical downstream client name
   * @return configured WebClient
   */
  WebClient webClient(String clientName);

  /**
   * Builds a blocking {@link RestClient} for {@code clientName}.
   *
   * @param clientName logical downstream client name
   * @return configured RestClient
   */
  RestClient restClient(String clientName);
}
