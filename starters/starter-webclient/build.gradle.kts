plugins {
    id("io.github.gsswain.starters.java-library")
    id("com.google.protobuf")
}

description = "Dual HTTP client starter supporting reactive WebClient (Reactor Netty HTTP/2) and blocking RestClient (JDK 25 HttpClient HTTP/2) with Protobuf codecs and W3C OTel tracing"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-core")
    api("org.springframework.boot:spring-boot-starter-webclient")
    api("org.springframework.boot:spring-boot-starter-restclient")
    api("io.projectreactor.netty:reactor-netty-http")
    api("com.google.protobuf:protobuf-java")

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    testImplementation("io.github.gsswain.starters:springboot-starter-core-test")
    testImplementation("io.projectreactor:reactor-test")

    integrationTestImplementation("org.testcontainers:testcontainers-junit-jupiter")
    integrationTestImplementation("org.wiremock:wiremock-jetty12")

    contractTestImplementation("au.com.dius.pact.consumer:junit5")
    archTestImplementation("com.tngtech.archunit:archunit-junit6")
}

sourceSets.named("integrationTest") {
    compileClasspath += sourceSets["test"].output
    runtimeClasspath += sourceSets["test"].output
}

sourceSets.named("contractTest") {
    compileClasspath += sourceSets["test"].output
    runtimeClasspath += sourceSets["test"].output
}
