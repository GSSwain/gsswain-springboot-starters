plugins {
    id("io.github.gsswain.starters.java-library")
}

description = "Google Cloud SQL PostgreSQL JDBC starter with HikariCP, Flyway, and Micrometer/OpenTelemetry observability"

dependencies {
    api("io.github.gsswain.starters:springboot-starter-core")
    api("org.springframework.boot:spring-boot-starter-jdbc")
    api("org.springframework.boot:spring-boot-starter-flyway")
    api("org.flywaydb:flyway-database-postgresql")
    api("org.postgresql:postgresql")
    api("com.google.cloud:spring-cloud-gcp-starter-sql-postgresql")
    api("net.ttddyy.observation:datasource-micrometer-spring-boot")

    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")

    testImplementation("io.github.gsswain.starters:springboot-starter-core-test")
    integrationTestImplementation("io.github.gsswain.starters:springboot-starter-postgres-test") {
        exclude(group = "io.github.gsswain.starters", module = "springboot-starter-postgres")
    }
    archTestImplementation("com.tngtech.archunit:archunit-junit6")
}
