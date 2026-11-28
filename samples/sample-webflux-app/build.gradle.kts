plugins {
    id("io.github.gsswain.starters.spring-boot-app")
    id("com.google.protobuf")
}

description = "Sample reactive Event Ledger Service proving single-version zero-dependency-version consumption of gsswain-springboot-starters on WebFlux, Spanner, Pub/Sub, and WebClient"

dependencies {
    implementation("io.github.gsswain.starters:gsswain-starter-webflux")
    implementation("io.github.gsswain.starters:gsswain-starter-spanner")
    implementation("io.github.gsswain.starters:gsswain-starter-pubsub")
    implementation("io.github.gsswain.starters:gsswain-starter-webclient")

    testImplementation("io.github.gsswain.starters:gsswain-starter-webflux-test")
    testImplementation("io.github.gsswain.starters:gsswain-starter-spanner-test")
    testImplementation("io.github.gsswain.starters:gsswain-starter-pubsub-test")
    testImplementation("io.github.gsswain.starters:gsswain-starter-webclient-test")

    contractTestImplementation("au.com.dius.pact.consumer:junit5")
    contractTestImplementation("au.com.dius.pact.provider:spring7")
}

pitest {
    targetClasses.set(setOf("io.github.gsswain.samples.webflux.*"))
}
