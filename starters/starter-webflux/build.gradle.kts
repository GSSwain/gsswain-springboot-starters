plugins {
    id("io.github.gsswain.starters.java-library")
    id("com.google.protobuf")
}

description = "Spring WebFlux starter on Reactor Netty with HTTP/2 defaults, offloading Protobuf codecs, automatic context propagation, RFC 7807 error handling, and WebMVC isolation"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-core")
    api("org.springframework.boot:spring-boot-starter-webflux")
    api("org.springframework.boot:spring-boot-starter-validation")
    api("com.google.protobuf:protobuf-java")
    api("io.micrometer:context-propagation")

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    testImplementation("io.github.gsswain.starters:springboot-starter-core-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webflux-test")
    testImplementation("io.projectreactor:reactor-test")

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

tasks.named<Test>("integrationTest") {
    jvmArgs("-Dio.netty.leakDetection.level=PARANOID")
}
