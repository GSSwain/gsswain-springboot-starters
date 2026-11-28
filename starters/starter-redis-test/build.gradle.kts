plugins {
    id("io.github.gsswain.starters.java-library")
}

description = "Testcontainers 2.0 Redis @ServiceConnection test starter with Memorystore TLS/IAM auto-disable"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-redis")
    api("io.github.gsswain.starters:springboot-starter-core-test")
    api("org.springframework.boot:spring-boot-testcontainers")
    api("org.testcontainers:testcontainers")

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
}
