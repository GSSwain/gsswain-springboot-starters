package io.github.gsswain.starters.redis;

import io.github.gsswain.starters.redis.lettuce.LettuceDefaultsCustomizer;
import io.github.gsswain.starters.redis.lettuce.MemorystoreSslOptionsFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.data.redis.autoconfigure.LettuceClientConfigurationBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ResourceLoader;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** Auto-configuration for {@code springboot-starter-redis}. */
@AutoConfiguration(
    beforeName = {
      "org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration",
      "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration"
    })
@ConditionalOnClass(RedisTemplate.class)
@EnableConfigurationProperties(RedisStarterProperties.class)
@ConditionalOnProperty(
    prefix = "gsswain.redis",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class RedisStarterAutoConfiguration {

  /**
   * Registers the Memorystore TLS {@link MemorystoreSslOptionsFactory}.
   *
   * @param resourceLoader Spring resource loader
   * @return SSL options factory
   */
  @Bean
  @ConditionalOnMissingBean
  public MemorystoreSslOptionsFactory memorystoreSslOptionsFactory(ResourceLoader resourceLoader) {
    return new MemorystoreSslOptionsFactory(resourceLoader);
  }

  /**
   * Registers hardened Lettuce timeouts and optional Memorystore TLS customizer.
   *
   * @param properties redis starter properties
   * @param sslOptionsFactory Memorystore SSL options factory
   * @return Lettuce builder customizer
   */
  @Bean
  @ConditionalOnMissingBean(name = "gsswainLettuceDefaultsCustomizer")
  public LettuceClientConfigurationBuilderCustomizer gsswainLettuceDefaultsCustomizer(
      RedisStarterProperties properties, MemorystoreSslOptionsFactory sslOptionsFactory) {
    return new LettuceDefaultsCustomizer(properties, sslOptionsFactory);
  }

  /**
   * Registers a Jackson 3 (or String) {@link RedisTemplate} avoiding JDK serialization.
   *
   * @param connectionFactory active Redis connection factory
   * @param properties redis starter properties
   * @param objectMapperProvider optional Jackson 3 object mapper
   * @return configured RedisTemplate
   */
  @Bean(name = "redisTemplate")
  @ConditionalOnMissingBean(name = "redisTemplate")
  public RedisTemplate<String, Object> gsswainRedisTemplate(
      RedisConnectionFactory connectionFactory,
      RedisStarterProperties properties,
      ObjectProvider<ObjectMapper> objectMapperProvider) {
    RedisTemplate<String, Object> template = new RedisTemplate<>();
    template.setConnectionFactory(connectionFactory);

    StringRedisSerializer keySerializer = new StringRedisSerializer();
    RedisSerializer<?> valueSerializer = resolveValueSerializer(properties, objectMapperProvider);

    template.setKeySerializer(keySerializer);
    template.setHashKeySerializer(keySerializer);
    template.setValueSerializer(valueSerializer);
    template.setHashValueSerializer(valueSerializer);
    template.afterPropertiesSet();
    return template;
  }

  /**
   * Registers a {@link RedisCacheConfiguration} with TTL, key prefix, and Jackson 3 serialization.
   *
   * @param properties redis starter properties
   * @param environment Spring environment (for default app-name key prefix)
   * @param objectMapperProvider optional Jackson 3 object mapper
   * @return Redis cache configuration
   */
  @Bean
  @ConditionalOnClass(RedisCacheConfiguration.class)
  @ConditionalOnMissingBean
  public RedisCacheConfiguration gsswainRedisCacheConfiguration(
      RedisStarterProperties properties,
      Environment environment,
      ObjectProvider<ObjectMapper> objectMapperProvider) {
    String prefix = properties.cache().keyPrefix();
    if (prefix == null || prefix.isBlank()) {
      prefix = environment.getProperty("spring.application.name", "app") + ":";
    }
    @SuppressWarnings("unchecked")
    RedisSerializer<Object> valueSerializer =
        (RedisSerializer<Object>) resolveValueSerializer(properties, objectMapperProvider);

    RedisCacheConfiguration config =
        RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(properties.cache().defaultTtl())
            .prefixCacheNameWith(prefix)
            .serializeKeysWith(
                RedisSerializationContext.SerializationPair.fromSerializer(
                    new StringRedisSerializer()))
            .serializeValuesWith(
                RedisSerializationContext.SerializationPair.fromSerializer(valueSerializer));

    if (!properties.cache().cacheNullValues()) {
      config = config.disableCachingNullValues();
    }
    return config;
  }

  private RedisSerializer<?> resolveValueSerializer(
      RedisStarterProperties properties, ObjectProvider<ObjectMapper> objectMapperProvider) {
    if (properties.serializer().format() == RedisStarterProperties.SerializerFormat.STRING) {
      return new StringRedisSerializer();
    }
    ObjectMapper mapper = objectMapperProvider.getIfAvailable(() -> JsonMapper.builder().build());
    return new GenericJacksonJsonRedisSerializer(mapper);
  }
}
