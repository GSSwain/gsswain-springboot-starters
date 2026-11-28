package io.github.gsswain.samples.mvc.repository;

import io.github.gsswain.samples.mvc.domain.Order;
import io.github.gsswain.samples.mvc.domain.OrderStatus;
import java.sql.Timestamp;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL JDBC repository for persisting and loading {@link Order} records. */
@Repository
public class OrderRepository {

  private final JdbcClient jdbcClient;

  public OrderRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  public Order save(Order order) {
    jdbcClient
        .sql(
            """
            INSERT INTO orders (id, sku, quantity, currency, status, created_at)
            VALUES (:id, :sku, :quantity, :currency, :status, :createdAt)
            """)
        .param("id", order.id())
        .param("sku", order.sku())
        .param("quantity", order.quantity())
        .param("currency", order.currency())
        .param("status", order.status().name())
        .param("createdAt", Timestamp.from(order.createdAt()))
        .update();
    return order;
  }

  public Optional<Order> findById(String id) {
    return jdbcClient
        .sql("SELECT id, sku, quantity, currency, status, created_at FROM orders WHERE id = :id")
        .param("id", id)
        .query((rs, rowNum) ->
            new Order(
                rs.getString("id"),
                rs.getString("sku"),
                rs.getInt("quantity"),
                rs.getString("currency"),
                OrderStatus.valueOf(rs.getString("status")),
                rs.getTimestamp("created_at").toInstant()))
        .optional();
  }
}
