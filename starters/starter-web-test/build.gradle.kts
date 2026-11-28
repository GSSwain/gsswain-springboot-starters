plugins {
    id("io.github.gsswain.starters.java-library")
    id("com.google.protobuf")
}

description = "Test starter for springboot-starter-web providing Boot 4 WebMVC test slices, MockMvc Protobuf helpers, and ProblemDetail assertions"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-web")
    api("io.github.gsswain.starters:springboot-starter-core-test")
    api("org.springframework.boot:spring-boot-starter-webmvc-test")
    api("com.google.protobuf:protobuf-java")
    api("org.testcontainers:testcontainers-junit-jupiter")
}
