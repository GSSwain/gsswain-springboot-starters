plugins {
    id("io.github.gsswain.starters.java-library")
    id("com.google.protobuf")
}

description = "Test starter for springboot-starter-webflux providing Boot 4 WebFlux test slices, WebTestClient Protobuf helpers, and context propagation assertions"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-webflux")
    api("io.github.gsswain.starters:springboot-starter-core-test")
    api("org.springframework.boot:spring-boot-starter-webflux-test")
    api("io.projectreactor:reactor-test")
    api("com.google.protobuf:protobuf-java")
    api("org.testcontainers:testcontainers-junit-jupiter")
}
