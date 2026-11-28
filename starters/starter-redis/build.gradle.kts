plugins {
    id("io.github.gsswain.starters.java-library")
}

description = "Google Cloud Memorystore Redis starter using Lettuce, Jackson 3 / Protobuf serializers, and Micrometer/OpenTelemetry observability"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-core")
    api("org.springframework.boot:spring-boot-starter-data-redis")
    api("org.springframework.boot:spring-boot-starter-cache")
    api("com.google.protobuf:protobuf-java")

    compileOnly("com.google.auth:google-auth-library-oauth2-http")
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    testImplementation("io.github.gsswain.starters:springboot-starter-core-test")
    testImplementation("com.google.auth:google-auth-library-oauth2-http")
    integrationTestImplementation("io.github.gsswain.starters:springboot-starter-redis-test") {
        exclude(group = "io.github.gsswain.starters", module = "springboot-starter-redis")
    }
    archTestImplementation("com.tngtech.archunit:archunit-junit6")
}
