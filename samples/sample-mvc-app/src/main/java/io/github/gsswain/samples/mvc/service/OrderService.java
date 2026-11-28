package io.github.gsswain.samples.mvc.service;

import io.github.gsswain.samples.mvc.cache.OrderCache;
import io.github.gsswain.samples.mvc.client.InventoryClient;
import io.github.gsswain.samples.mvc.domain.Order;
import io.github.gsswain.samples.mvc.domain.OrderNotFoundException;
import io.github.gsswain.samples.mvc.domain.OrderStatus;
import io.github.gsswain.samples.mvc.domain.OrderValidationException;
import io.github.gsswain.samples.mvc.messaging.OrderEventPublisher;
import io.github.gsswain.samples.mvc.repository.OrderRepository;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Application service orchestrating inventory verification, PostgreSQL persistence, Redis caching,
 * and Pub/Sub event publishing for orders.
 */
@Service
public class OrderService {

  private static final Logger log = LoggerFactory.getLogger(OrderService.class);

  private final OrderRepository orderRepository;
  private final OrderCache orderCache;
  private final InventoryClient inventoryClient;
  private final OrderEventPublisher eventPublisher;
  private final Clock clock;

  @Autowired
  public OrderService(
      OrderRepository orderRepository,
      OrderCache orderCache,
      InventoryClient inventoryClient,
      OrderEventPublisher eventPublisher) {
    this(orderRepository, orderCache, inventoryClient, eventPublisher, Clock.systemUTC());
  }

  public OrderService(
      OrderRepository orderRepository,
      OrderCache orderCache,
      InventoryClient inventoryClient,
      OrderEventPublisher eventPublisher,
      Clock clock) {
    this.orderRepository = orderRepository;
    this.orderCache = orderCache;
    this.inventoryClient = inventoryClient;
    this.eventPublisher = eventPublisher;
    this.clock = clock;
  }

  /**
   * Validates order inputs and downstream inventory availability, persists to PostgreSQL, caches in
   * Redis, and publishes an order-created event to Pub/Sub.
   *
   * @param sku product SKU code
   * @param quantity positive quantity requested
   * @param currency 3-letter ISO currency code
   * @return persisted order
   */
  public Order createOrder(String sku, int quantity, String currency) {
    if (sku == null || sku.isBlank()) {
      throw new OrderValidationException("sku must not be blank");
    }
    if (quantity <= 0) {
      throw new OrderValidationException("quantity must be positive");
    }
    if (currency == null || currency.trim().length() != 3) {
      throw new OrderValidationException("currency must be a 3-letter ISO code");
    }

    String normalizedSku = sku.trim();
    InventoryClient.InventoryStatus inventory =
        inventoryClient.checkInventory(normalizedSku, quantity);
    if (!inventory.available() || inventory.availableQuantity() < quantity) {
      throw new OrderValidationException(
          "Insufficient inventory for SKU "
              + normalizedSku
              + " (requested "
              + quantity
              + ", available "
              + inventory.availableQuantity()
              + ")");
    }

    Order order =
        new Order(
            UUID.randomUUID().toString(),
            normalizedSku,
            quantity,
            currency.trim().toUpperCase(),
            OrderStatus.CONFIRMED,
            clock.instant());
    Order saved = orderRepository.save(order);
    orderCache.put(saved);
    String messageId = eventPublisher.publishOrderCreated(saved);
    log.info(
        "Created order id={} sku={} quantity={} pubsubMessageId={}",
        saved.id(),
        saved.sku(),
        saved.quantity(),
        messageId);
    return saved;
  }

  /**
   * Retrieves an order using Redis read-through caching backed by PostgreSQL.
   *
   * @param id order identifier
   * @return resolved order
   */
  public Order getOrder(String id) {
    if (id == null || id.isBlank()) {
      throw new OrderValidationException("order id must not be blank");
    }
    Optional<Order> cached = orderCache.get(id);
    if (cached.isPresent()) {
      log.info("Order cache hit id={}", id);
      return cached.get();
    }
    Order persisted =
        orderRepository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    orderCache.put(persisted);
    log.info("Order loaded from database id={}", id);
    return persisted;
  }
}
