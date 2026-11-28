package io.github.gsswain.starters.core.test.containers;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

class TestcontainersDefaultsTest {

  @Test
  void appliesReuseAndReturnsSameContainer() {
    try (GenericContainer<?> container =
        new GenericContainer<>(DockerImageName.parse("alpine:3.20"))) {
      @SuppressWarnings({"rawtypes", "unchecked"})
      GenericContainer<?> configured =
          TestcontainersDefaults.configure((GenericContainer) container, true);
      assertThat(configured).isSameAs(container);
      assertThat(configured.isShouldBeReused()).isTrue();
    }
  }
}
