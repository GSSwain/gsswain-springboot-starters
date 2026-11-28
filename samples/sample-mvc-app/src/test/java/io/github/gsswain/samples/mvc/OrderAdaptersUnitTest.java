package io.github.gsswain.samples.mvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.gsswain.samples.mvc.cache.OrderCache;
import io.github.gsswain.samples.mvc.client.InventoryClient;
import io.github.gsswain.samples.mvc.client.InventoryClient.InventoryStatus;
import io.github.gsswain.samples.mvc.domain.Order;
import io.github.gsswain.samples.mvc.domain.OrderStatus;
import io.github.gsswain.samples.mvc.messaging.OrderEventPublisher;
import io.github.gsswain.samples.mvc.messaging.OrderEventPublisher.OrderCreatedPayload;
import io.github.gsswain.samples.mvc.repository.OrderRepository;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubPublisher;
import io.github.gsswain.starters.webclient.GsswainHttpClientFactory;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class OrderAdaptersUnitTest {

  private static final Instant NOW = Instant.parse("2026-11-26T10:15:00Z");
  private static final Order SAMPLE =
      new Order("ord-10", "SKU-ABC", 3, "USD", OrderStatus.CONFIRMED, NOW);

  @Test
  @SuppressWarnings("unchecked")
  void orderCachePutsGetsAndEvictsOrders() {
    RedisTemplate<String, Object> template = mock(RedisTemplate.class);
    ValueOperations<String, Object> ops = mock(ValueOperations.class);
    when(template.opsForValue()).thenReturn(ops);
    OrderCache cache = new OrderCache(template, Duration.ofMinutes(5));

    cache.put(SAMPLE);
    ArgumentCaptor<Map<String, Object>> mapCaptor = ArgumentCaptor.forClass(Map.class);
    verify(ops).set(eq("order:ord-10"), mapCaptor.capture(), eq(Duration.ofMinutes(5)));
    assertThat(mapCaptor.getValue())
        .containsEntry("id", "ord-10")
        .containsEntry("sku", "SKU-ABC")
        .containsEntry("quantity", 3)
        .containsEntry("currency", "USD")
        .containsEntry("status", "CONFIRMED")
        .containsEntry("createdAt", NOW.toString());

    when(ops.get("order:ord-10")).thenReturn(mapCaptor.getValue());
    assertThat(cache.get("ord-10")).contains(SAMPLE);

    when(ops.get("order:direct")).thenReturn(SAMPLE);
    assertThat(cache.get("direct")).contains(SAMPLE);

    when(ops.get("order:empty-map")).thenReturn(Map.of());
    assertThat(cache.get("empty-map")).isEmpty();

    when(ops.get("order:missing")).thenReturn(null);
    assertThat(cache.get("missing")).isEmpty();

    cache.evict("ord-10");
    verify(template).delete("order:ord-10");
  }

  @Test
  void inventoryClientCallsDownstreamAndHandlesEmptyBody() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://inventory.local");
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    RestClient restClient = builder.build();

    GsswainHttpClientFactory factory = mock(GsswainHttpClientFactory.class);
    when(factory.restClient(InventoryClient.CLIENT_NAME)).thenReturn(restClient);
    InventoryClient client = new InventoryClient(factory);

    server
        .expect(requestTo("http://inventory.local/api/v1/inventory/SKU-1?quantity=2"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(
            withSuccess(
                """
                {"sku":"SKU-1","available":true,"availableQuantity":9}
                """,
                MediaType.APPLICATION_JSON));

    InventoryStatus status = client.checkInventory("SKU-1", 2);
    assertThat(status).isEqualTo(new InventoryStatus("SKU-1", true, 9));

    server.reset();
    server
        .expect(requestTo("http://inventory.local/api/v1/inventory/SKU-EMPTY?quantity=1"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess("", MediaType.APPLICATION_JSON));

    assertThatThrownBy(() -> client.checkInventory("SKU-EMPTY", 1))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("empty response");
    server.verify();
  }

  @Test
  void orderEventPublisherPublishesAndWrapsFailures() {
    TracedPubSubPublisher tracedPublisher = mock(TracedPubSubPublisher.class);
    OrderEventPublisher publisher = new OrderEventPublisher(tracedPublisher, "orders-events");

    when(tracedPublisher.publish(eq("orders-events"), any(OrderCreatedPayload.class)))
        .thenReturn(CompletableFuture.completedFuture("pubsub-42"));

    assertThat(publisher.publishOrderCreated(SAMPLE)).isEqualTo("pubsub-42");

    when(tracedPublisher.publish(eq("orders-events"), any(OrderCreatedPayload.class)))
        .thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

    assertThatThrownBy(() -> publisher.publishOrderCreated(SAMPLE))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("ord-10");
  }

  @Test
  @SuppressWarnings("unchecked")
  void orderRepositorySavesAndMapsRows() throws Exception {
    JdbcClient jdbcClient = mock(JdbcClient.class);
    JdbcClient.StatementSpec statementSpec = mock(JdbcClient.StatementSpec.class);
    JdbcClient.MappedQuerySpec<Order> mappedSpec = mock(JdbcClient.MappedQuerySpec.class);

    when(jdbcClient.sql(anyString())).thenReturn(statementSpec);
    when(statementSpec.param(anyString(), any())).thenReturn(statementSpec);
    when(statementSpec.update()).thenReturn(1);
    when(statementSpec.query(any(RowMapper.class)))
        .thenAnswer(inv -> {
          RowMapper<Order> mapper = inv.getArgument(0);
          ResultSet rs = mock(ResultSet.class);
          when(rs.getString("id")).thenReturn("ord-10");
          when(rs.getString("sku")).thenReturn("SKU-ABC");
          when(rs.getInt("quantity")).thenReturn(3);
          when(rs.getString("currency")).thenReturn("USD");
          when(rs.getString("status")).thenReturn("CONFIRMED");
          when(rs.getTimestamp("created_at")).thenReturn(Timestamp.from(NOW));
          Order mapped = mapper.mapRow(rs, 0);
          when(mappedSpec.optional()).thenReturn(Optional.of(mapped));
          return mappedSpec;
        });

    OrderRepository repository = new OrderRepository(jdbcClient);
    assertThat(repository.save(SAMPLE)).isEqualTo(SAMPLE);
    assertThat(repository.findById("ord-10")).contains(SAMPLE);
    verify(statementSpec).update();
  }
}
