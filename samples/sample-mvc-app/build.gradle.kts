plugins {
    // External consumers pin a single Boot-aligned version here, e.g.:
    // id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_26112026_1"
    // Inside this monorepo, the version is resolved via includeBuild("convention-plugins").
    id("io.github.gsswain.starters.spring-boot-app")
    id("com.google.protobuf")
}

description =
    "Reference Spring Boot 4 WebMVC + Virtual Threads Order Service proving single-version starter consumption"

dependencies {
    // Zero version numbers — all versions come from springboot-starters-bom auto-imported by the plugin
    implementation("io.github.gsswain.starters:springboot-starter-web")
    implementation("io.github.gsswain.starters:springboot-starter-postgres")
    implementation("io.github.gsswain.starters:springboot-starter-redis")
    implementation("io.github.gsswain.starters:springboot-starter-pubsub")
    implementation("io.github.gsswain.starters:springboot-starter-webclient")

    testImplementation("io.github.gsswain.starters:springboot-starter-web-test")
    testImplementation("io.github.gsswain.starters:springboot-starter-postgres-test")
    testImplementation("io.github.gsswain.starters:springboot-starter-redis-test")
    testImplementation("io.github.gsswain.starters:springboot-starter-pubsub-test")
    testImplementation("io.github.gsswain.starters:springboot-starter-webclient-test")

    contractTestImplementation("au.com.dius.pact.consumer:junit5")
    contractTestImplementation("au.com.dius.pact.provider:spring7")
}

pitest {
    targetClasses.set(setOf("io.github.gsswain.samples.mvc.*"))
}
