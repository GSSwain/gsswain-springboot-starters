plugins {
    id("io.github.gsswain.starters.java-library")
}

description = "Core test starter providing GCP structured log capture, OpenTelemetry tracing test helpers, Testcontainers 2.x defaults, and ArchUnit 1.5 rules"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-core")
    api("org.springframework.boot:spring-boot-starter-test")
    api("org.testcontainers:testcontainers-junit-jupiter")
    api("com.tngtech.archunit:archunit-junit6")
    api("io.opentelemetry:opentelemetry-sdk-testing")
}
