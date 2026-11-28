plugins {
    id("io.github.gsswain.starters.spring-boot-app")
    id("com.google.protobuf")
}

description = "Sample reactive Event Ledger Service proving single-version zero-dependency-version consumption of gsswain-springboot-starters on WebFlux, Spanner, Pub/Sub, and WebClient"

dependencies {
    implementation("io.github.gsswain.starters:springboot-starter-webflux")
    implementation("io.github.gsswain.starters:springboot-starter-spanner")
    implementation("io.github.gsswain.starters:springboot-starter-pubsub")
    implementation("io.github.gsswain.starters:springboot-starter-webclient")

    testImplementation("io.github.gsswain.starters:springboot-starter-webflux-test")
    testImplementation("io.github.gsswain.starters:springboot-starter-spanner-test")
    testImplementation("io.github.gsswain.starters:springboot-starter-pubsub-test")
    testImplementation("io.github.gsswain.starters:springboot-starter-webclient-test")

    contractTestImplementation("au.com.dius.pact.consumer:junit5")
    contractTestImplementation("au.com.dius.pact.provider:spring7")
}

pitest {
    targetClasses.set(setOf("io.github.gsswain.samples.webflux.*"))
}
