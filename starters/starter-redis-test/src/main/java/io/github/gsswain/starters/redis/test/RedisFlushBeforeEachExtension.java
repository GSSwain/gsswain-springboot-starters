package io.github.gsswain.starters.redis.test;

import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.test.context.junit.jupiter.SpringExtension;

/**
 * JUnit 6 callback flushing Redis before each test when {@link EnableRedisTest#flushBeforeEach()}
 * is true.
 */
public final class RedisFlushBeforeEachExtension implements BeforeEachCallback {

  @Override
  public void beforeEach(ExtensionContext context) {
    if (!shouldFlush(context.getRequiredTestClass())) {
      return;
    }
    flushIfPresent(SpringExtension.getApplicationContext(context));
  }

  static boolean shouldFlush(Class<?> testClass) {
    EnableRedisTest annotation =
        AnnotatedElementUtils.findMergedAnnotation(testClass, EnableRedisTest.class);
    return annotation != null && annotation.flushBeforeEach();
  }

  static void flushIfPresent(ApplicationContext appContext) {
    if (appContext != null && !appContext.getBeansOfType(RedisTestHelper.class).isEmpty()) {
      appContext.getBean(RedisTestHelper.class).flushAll();
    }
  }
}
