package io.github.gsswain.starters.redis.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.context.ApplicationContext;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisServerCommands;

class RedisFlushBeforeEachExtensionTest {

  static class UnannotatedTest {}

  @EnableRedisTest(flushBeforeEach = false)
  static class FlushDisabledTest {}

  @EnableRedisTest(flushBeforeEach = true)
  static class FlushEnabledTest {}

  @Test
  @SuppressWarnings({"rawtypes", "unchecked"})
  void evaluatesAnnotationAndFlushesWhenHelperPresent() {
    assertThat(RedisFlushBeforeEachExtension.shouldFlush(UnannotatedTest.class)).isFalse();
    assertThat(RedisFlushBeforeEachExtension.shouldFlush(FlushDisabledTest.class)).isFalse();
    assertThat(RedisFlushBeforeEachExtension.shouldFlush(FlushEnabledTest.class)).isTrue();

    RedisFlushBeforeEachExtension ext = new RedisFlushBeforeEachExtension();
    ExtensionContext ctx = mock(ExtensionContext.class);
    when(ctx.getRequiredTestClass()).thenReturn((Class) FlushDisabledTest.class);
    ext.beforeEach(ctx);

    RedisFlushBeforeEachExtension.flushIfPresent(null);

    ApplicationContext emptyCtx = mock(ApplicationContext.class);
    when(emptyCtx.getBeansOfType(RedisTestHelper.class)).thenReturn(Map.of());
    RedisFlushBeforeEachExtension.flushIfPresent(emptyCtx);

    RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
    RedisConnection conn = mock(RedisConnection.class);
    RedisServerCommands serverCmds = mock(RedisServerCommands.class);
    when(factory.getConnection()).thenReturn(conn);
    when(conn.serverCommands()).thenReturn(serverCmds);
    RedisTestHelper helper = new RedisTestHelper(factory);

    ApplicationContext activeCtx = mock(ApplicationContext.class);
    when(activeCtx.getBeansOfType(RedisTestHelper.class)).thenReturn(Map.of("h", helper));
    when(activeCtx.getBean(RedisTestHelper.class)).thenReturn(helper);
    RedisFlushBeforeEachExtension.flushIfPresent(activeCtx);
    verify(serverCmds).flushAll();
  }
}
