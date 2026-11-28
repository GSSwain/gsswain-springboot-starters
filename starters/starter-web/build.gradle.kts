plugins {
    id("io.github.gsswain.starters.java-library")
    id("com.google.protobuf")
}

description = "Spring MVC starter with HTTP/2 defaults, Protobuf message conversion, RFC 7807 ProblemDetail handling, and WebFlux isolation"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-core")
    api("org.springframework.boot:spring-boot-starter-webmvc")
    api("org.springframework.boot:spring-boot-starter-validation")
    api("com.google.protobuf:protobuf-java")

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    testImplementation("io.github.gsswain.starters:springboot-starter-core-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")

    archTestImplementation("com.tngtech.archunit:archunit-junit6")
    contractTestImplementation("au.com.dius.pact.provider:spring7")
}

sourceSets.named("integrationTest") {
    compileClasspath += sourceSets["test"].output
    runtimeClasspath += sourceSets["test"].output
}

sourceSets.named("contractTest") {
    compileClasspath += sourceSets["test"].output
    runtimeClasspath += sourceSets["test"].output
}
