plugins {
    id("io.github.gsswain.starters.java-library")
}

description =
    "Spring Boot 4 starter for Google Cloud Spanner with session pool & timeout defaults, OpenTelemetry/Micrometer observability, and Actuator health"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-core")
    api("com.google.cloud:spring-cloud-gcp-starter-data-spanner")

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    testImplementation("io.github.gsswain.starters:springboot-starter-core-test")
    integrationTestImplementation("io.github.gsswain.starters:springboot-starter-spanner-test") {
        exclude(group = "io.github.gsswain.starters", module = "springboot-starter-spanner")
    }
    archTestImplementation("io.github.gsswain.starters:springboot-starter-core-test")
}
