plugins {
    id("io.github.gsswain.starters.java-library")
}

description = "Testcontainers 2.0 PostgreSQL @ServiceConnection test starter with Cloud SQL auto-disable"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-postgres")
    api("io.github.gsswain.starters:springboot-starter-core-test")
    api("org.springframework.boot:spring-boot-testcontainers")
    api("org.springframework.boot:spring-boot-starter-jdbc-test")
    api("org.testcontainers:testcontainers-postgresql")

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
}
