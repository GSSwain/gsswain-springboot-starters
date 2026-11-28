plugins {
    id("io.github.gsswain.starters.java-library")
    id("com.google.protobuf")
}

description = "Test starter for springboot-starter-webclient providing WireMock Testcontainers 2.x container, JUnit 6 extension, and Protobuf/W3C tracing helpers"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-webclient")
    api("io.github.gsswain.starters:springboot-starter-core-test")
    api("org.testcontainers:testcontainers-junit-jupiter")
    api("org.wiremock:wiremock-jetty12")
    api("com.google.protobuf:protobuf-java")

    testImplementation("io.projectreactor:reactor-test")
}

sourceSets.named("integrationTest") {
    compileClasspath += sourceSets["test"].output
    runtimeClasspath += sourceSets["test"].output
}
