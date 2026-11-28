plugins {
    id("io.github.gsswain.starters.java-library")
}

description = "Core Spring Boot 4 starter providing GCP Cloud Logging, OpenTelemetry tracing, Actuator probes, and Virtual Threads"

dependencies {
    api("org.springframework.boot:spring-boot-autoconfigure")
    api("org.springframework.boot:spring-boot-starter-actuator")
    api("org.springframework.boot:spring-boot-starter-opentelemetry")
    api("io.micrometer:micrometer-tracing-bridge-otel")
    api("io.opentelemetry:opentelemetry-exporter-otlp")
    api("io.micrometer:micrometer-registry-prometheus")
    api("net.logstash.logback:logstash-logback-encoder")

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    archTestImplementation("com.tngtech.archunit:archunit-junit6")
}
