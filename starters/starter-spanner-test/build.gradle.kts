plugins {
    id("io.github.gsswain.starters.java-library")
}

description =
    "Testcontainers 2.x test starter for Google Cloud Spanner Emulator auto-configuration and instance/database/DDL bootstrapping"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-spanner")
    api("io.github.gsswain.starters:springboot-starter-core-test")
    api("org.springframework.boot:spring-boot-testcontainers")
    api("org.testcontainers:testcontainers-gcloud")

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    archTestImplementation("io.github.gsswain.starters:springboot-starter-core-test")
}
