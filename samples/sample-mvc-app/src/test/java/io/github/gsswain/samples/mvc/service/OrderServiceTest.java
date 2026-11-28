package io.github.gsswain.samples.mvc.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.gsswain.samples.mvc.cache.OrderCache;
import io.github.gsswain.samples.mvc.client.InventoryClient;
import io.github.gsswain.samples.mvc.client.InventoryClient.InventoryStatus;
import io.github.gsswain.samples.mvc.domain.Order;
import io.github.gsswain.samples.mvc.domain.OrderNotFoundException;
import io.github.gsswain.samples.mvc.domain.OrderStatus;
import io.github.gsswain.samples.mvc.domain.OrderValidationException;
import io.github.gsswain.samples.mvc.messaging.OrderEventPublisher;
import io.github.gsswain.samples.mvc.repository.OrderRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrderServiceTest {

  private static final Instant FIXED_TIME = Instant.parse("2026-11-26T10:00:00Z");

  private OrderRepository repository;
  private OrderCache cache;
  private InventoryClient inventoryClient;
  private OrderEventPublisher eventPublisher;
  private OrderService service;

  @BeforeEach
  void setUp() {
    repository = mock(OrderRepository.class);
    cache = mock(OrderCache.class);
    inventoryClient = mock(InventoryClient.class);
    eventPublisher = mock(OrderEventPublisher.class);
    service =
        new OrderService(
            repository,
            cache,
            inventoryClient,
            eventPublisher,
            Clock.fixed(FIXED_TIME, ZoneOffset.UTC));
  }

  @Test
  void createsPersistsCachesAndPublishesOrderWhenInventoryIsAvailable() {
    when(inventoryClient.checkInventory("SKU-100", 3))
        .thenReturn(new InventoryStatus("SKU-100", true, 5));
    when(repository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
    when(eventPublisher.publishOrderCreated(any(Order.class))).thenReturn("msg-1");

    Order created = service.createOrder("  SKU-100 ", 3, "aud");

    assertThat(created.id()).isNotBlank();
    assertThat(created.sku()).isEqualTo("SKU-100");
    assertThat(created.quantity()).isEqualTo(3);
    assertThat(created.currency()).isEqualTo("AUD");
    assertThat(created.status()).isEqualTo(OrderStatus.CONFIRMED);
    assertThat(created.createdAt()).isEqualTo(FIXED_TIME);
    verify(repository).save(created);
    verify(cache).put(created);
    verify(eventPublisher).publishOrderCreated(created);
  }

  @Test
  void acceptsExactInventoryMatch() {
    when(inventoryClient.checkInventory("SKU-EXACT", 4))
        .thenReturn(new InventoryStatus("SKU-EXACT", true, 4));
    when(repository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
    when(eventPublisher.publishOrderCreated(any(Order.class))).thenReturn("msg-exact");

    Order created = service.createOrder("SKU-EXACT", 4, "USD");

    assertThat(created.quantity()).isEqualTo(4);
    verify(repository).save(created);
  }

  @Test
  void rejectsOrderWhenInventoryIsUnavailableOrInsufficient() {
    when(inventoryClient.checkInventory("SKU-OUT", 2))
        .thenReturn(new InventoryStatus("SKU-OUT", false, 10));
    assertThatThrownBy(() -> service.createOrder("SKU-OUT", 2, "USD"))
        .isInstanceOf(OrderValidationException.class)
        .hasMessageContaining("Insufficient inventory");

    when(inventoryClient.checkInventory("SKU-LOW", 5))
        .thenReturn(new InventoryStatus("SKU-LOW", true, 4));
    assertThatThrownBy(() -> service.createOrder("SKU-LOW", 5, "USD"))
        .isInstanceOf(OrderValidationException.class)
        .hasMessageContaining("Insufficient inventory");

    verify(repository, never()).save(any());
    verify(cache, never()).put(any());
    verify(eventPublisher, never()).publishOrderCreated(any());
  }

  @Test
  void rejectsInvalidOrderInputs() {
    assertThatThrownBy(() -> service.createOrder(null, 1, "USD"))
        .isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> service.createOrder("   ", 1, "USD"))
        .isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> service.createOrder("SKU-1", 0, "USD"))
        .isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> service.createOrder("SKU-1", -2, "USD"))
        .isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> service.createOrder("SKU-1", 1, null))
        .isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> service.createOrder("SKU-1", 1, "US"))
        .isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> service.getOrder(null)).isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> service.getOrder("  ")).isInstanceOf(OrderValidationException.class);
  }

  @Test
  void returnsCachedOrderWithoutHittingRepository() {
    Order cached = new Order("ord-1", "SKU-1", 2, "USD", OrderStatus.CONFIRMED, FIXED_TIME);
    when(cache.get("ord-1")).thenReturn(Optional.of(cached));

    Order result = service.getOrder("ord-1");

    assertThat(result).isEqualTo(cached);
    verify(repository, never()).findById(any());
  }

  @Test
  void loadsOrderFromRepositoryAndBackfillsCacheOnCacheMiss() {
    Order persisted = new Order("ord-2", "SKU-2", 1, "EUR", OrderStatus.CONFIRMED, FIXED_TIME);
    when(cache.get("ord-2")).thenReturn(Optional.empty());
    when(repository.findById("ord-2")).thenReturn(Optional.of(persisted));

    Order result = service.getOrder("ord-2");

    assertThat(result).isEqualTo(persisted);
    verify(cache).put(persisted);
  }

  @Test
  void throwsNotFoundWhenMissingFromCacheAndRepository() {
    when(cache.get("missing")).thenReturn(Optional.empty());
    when(repository.findById("missing")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.getOrder("missing"))
        .isInstanceOf(OrderNotFoundException.class)
        .hasMessageContaining("missing");
  }

  @Test
  void validatesDomainOrderInvariants() {
    assertThatThrownBy(() -> new Order(" ", "SKU", 1, "USD", OrderStatus.CONFIRMED, FIXED_TIME))
        .isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> new Order(null, "SKU", 1, "USD", OrderStatus.CONFIRMED, FIXED_TIME))
        .isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> new Order("id", " ", 1, "USD", OrderStatus.CONFIRMED, FIXED_TIME))
        .isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> new Order("id", null, 1, "USD", OrderStatus.CONFIRMED, FIXED_TIME))
        .isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> new Order("id", "SKU", 0, "USD", OrderStatus.CONFIRMED, FIXED_TIME))
        .isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> new Order("id", "SKU", 1, "ABCD", OrderStatus.CONFIRMED, FIXED_TIME))
        .isInstanceOf(OrderValidationException.class);
    assertThatThrownBy(() -> new Order("id", "SKU", 1, null, OrderStatus.CONFIRMED, FIXED_TIME))
        .isInstanceOf(OrderValidationException.class);

    Order defaultClockOrder =
        new OrderService(repository, cache, inventoryClient, eventPublisher)
            .getOrder(mockCachedOrder("ord-default").id());
    assertThat(defaultClockOrder.id()).isEqualTo("ord-default");
  }

  private Order mockCachedOrder(String id) {
    Order order = new Order(id, "SKU-D", 1, "USD", OrderStatus.CONFIRMED, FIXED_TIME);
    when(cache.get(id)).thenReturn(Optional.of(order));
    return order;
  }
}
