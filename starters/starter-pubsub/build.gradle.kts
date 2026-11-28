plugins {
    id("io.github.gsswain.starters.java-library")
}

description =
    "Spring Boot 4 starter for Google Cloud Pub/Sub with W3C trace propagation, Jackson 3 & Protobuf payload serializers, and Actuator health"

dependencies {
    api("io.github.gsswain.starters:gsswain-starter-core")
    api("com.google.cloud:spring-cloud-gcp-starter-pubsub")
    api("com.google.protobuf:protobuf-java")
    api("tools.jackson.core:jackson-databind")

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    testImplementation("io.github.gsswain.starters:gsswain-starter-core-test")
    integrationTestImplementation("io.github.gsswain.starters:gsswain-starter-pubsub-test") {
        exclude(group = "io.github.gsswain.starters", module = "gsswain-starter-pubsub")
    }
    archTestImplementation("io.github.gsswain.starters:gsswain-starter-core-test")
}
