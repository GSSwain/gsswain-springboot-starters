package io.github.gsswain.samples.mvc.cache;

import io.github.gsswain.samples.mvc.domain.Order;
import io.github.gsswain.samples.mvc.domain.OrderStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Redis read-through cache for {@link Order} records backed by {@code springboot-starter-redis}.
 */
@Component
public class OrderCache {

  static final String KEY_PREFIX = "order:";

  private final RedisTemplate<String, Object> redisTemplate;
  private final Duration ttl;

  public OrderCache(
      RedisTemplate<String, Object> redisTemplate,
      @Value("${app.cache.order-ttl:5m}") Duration ttl) {
    this.redisTemplate = redisTemplate;
    this.ttl = ttl;
  }

  public void put(Order order) {
    Map<String, Object> entry = new LinkedHashMap<>();
    entry.put("id", order.id());
    entry.put("sku", order.sku());
    entry.put("quantity", order.quantity());
    entry.put("currency", order.currency());
    entry.put("status", order.status().name());
    entry.put("createdAt", order.createdAt().toString());
    redisTemplate.opsForValue().set(KEY_PREFIX + order.id(), entry, ttl);
  }

  public Optional<Order> get(String orderId) {
    Object raw = redisTemplate.opsForValue().get(KEY_PREFIX + orderId);
    if (raw instanceof Order order) {
      return Optional.of(order);
    }
    if (raw instanceof Map<?, ?> map && map.get("id") != null) {
      return Optional.of(
          new Order(
              String.valueOf(map.get("id")),
              String.valueOf(map.get("sku")),
              ((Number) map.get("quantity")).intValue(),
              String.valueOf(map.get("currency")),
              OrderStatus.valueOf(String.valueOf(map.get("status"))),
              Instant.parse(String.valueOf(map.get("createdAt")))));
    }
    return Optional.empty();
  }

  public void evict(String orderId) {
    redisTemplate.delete(KEY_PREFIX + orderId);
  }
}
