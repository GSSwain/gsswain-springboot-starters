package io.github.gsswain.starters.redis;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.StringValue;
import io.github.gsswain.starters.redis.serialization.Jackson3RedisSerializer;
import io.github.gsswain.starters.redis.serialization.ProtobufRedisSerializer;
import io.github.gsswain.starters.redis.test.EnableRedisTest;
import io.github.gsswain.starters.redis.test.RedisTestHelper;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
    classes = RedisStarterIntegrationTest.TestApp.class,
    properties = {
      "gsswain.redis.tls.enabled=true",
      "gsswain.redis.auth.mode=GCP_IAM",
      "gsswain.core.logging.format=CONSOLE"
    })
@EnableRedisTest(flushBeforeEach = true)
class RedisStarterIntegrationTest {

  @SpringBootApplication
  static class TestApp {}

  record CachedItem(String code, int qty) {}

  @Autowired RedisConnectionFactory connectionFactory;
  @Autowired RedisTemplate<String, Object> redisTemplate;
  @Autowired RedisTestHelper redisTestHelper;
  @Autowired MeterRegistry meterRegistry;

  @Test
  void roundTripsJackson3AndProtobufAndEmitsLettuceMetrics() {
    redisTemplate.opsForValue().set("greeting", "hello-memorystore");
    assertThat(redisTemplate.opsForValue().get("greeting")).isEqualTo("hello-memorystore");
    assertThat(redisTestHelper.hasKey("greeting")).isTrue();

    RedisTemplate<String, CachedItem> jsonTemplate = new RedisTemplate<>();
    jsonTemplate.setConnectionFactory(connectionFactory);
    jsonTemplate.setKeySerializer(new StringRedisSerializer());
    jsonTemplate.setValueSerializer(
        new Jackson3RedisSerializer<>(JsonMapper.builder().build(), CachedItem.class));
    jsonTemplate.afterPropertiesSet();
    jsonTemplate.opsForValue().set("item:1", new CachedItem("SKU-1", 4));
    assertThat(jsonTemplate.opsForValue().get("item:1")).isEqualTo(new CachedItem("SKU-1", 4));

    RedisTemplate<String, StringValue> protoTemplate = new RedisTemplate<>();
    protoTemplate.setConnectionFactory(connectionFactory);
    protoTemplate.setKeySerializer(new StringRedisSerializer());
    protoTemplate.setValueSerializer(ProtobufRedisSerializer.of(StringValue.parser()));
    protoTemplate.afterPropertiesSet();
    protoTemplate.opsForValue().set("proto:1", StringValue.of("binary-payload"));
    assertThat(protoTemplate.opsForValue().get("proto:1"))
        .isEqualTo(StringValue.of("binary-payload"));

    redisTestHelper.flushAll();
    assertThat(redisTestHelper.hasKey("greeting")).isFalse();

    assertThat(meterRegistry.getMeters())
        .anySatisfy(meter -> assertThat(meter.getId().getName()).startsWith("lettuce.command."));
  }
}
