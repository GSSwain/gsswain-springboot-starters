import java.io.File
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.TaskAction

plugins {
    base
    `version-catalog`
    `maven-publish`
}

group = "io.github.gsswain.starters"
version = (findProperty("releaseVersion") as String?)?.takeIf { it.isNotBlank() } ?: rootProject.version
description = "Published Gradle Version Catalog for gsswain-springboot-starters"

val starterNames =
    listOf("core", "web", "webflux", "webclient", "pubsub", "spanner", "postgres", "redis")

catalog {
    versionCatalog {
        from(files("../../gradle/libs.versions.toml"))
        val startersVersion = version("gsswain-starters", project.version.toString())

        starterNames.forEach { name ->
            library("gsswain-starter-$name", "io.github.gsswain.starters", "gsswain-starter-$name")
                .versionRef(startersVersion)
            library(
                    "gsswain-starter-$name-test",
                    "io.github.gsswain.starters",
                    "gsswain-starter-$name-test",
                )
                .versionRef(startersVersion)
        }
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "gsswain-starters-catalog"
            from(components["versionCatalog"])
            pom {
                name.set("gsswain-starters-catalog")
                description.set(project.description)
                url.set("https://github.com/gsswain/gsswain-springboot-starters")
            }
        }
    }
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/gsswain/gsswain-springboot-starters")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: findProperty("gpr.user") as String?
                password = System.getenv("GITHUB_TOKEN") ?: findProperty("gpr.key") as String?
            }
        }
    }
}

abstract class VerifyCatalogTomlTask : DefaultTask() {
    @get:InputFile abstract val catalogFile: RegularFileProperty
    @get:Input abstract val expectedVersion: Property<String>
    @get:Input abstract val expectedStarterArtifacts: ListProperty<String>

    @TaskAction
    fun verify() {
        val file: File = catalogFile.get().asFile
        if (!file.exists()) {
            throw GradleException("Generated catalog TOML not found: ${file.absolutePath}")
        }
        val text = file.readText()
        val expectedVersionLine = "gsswain-starters = \"${expectedVersion.get()}\""
        if (!text.contains(expectedVersionLine)) {
            throw GradleException("Catalog missing expected version entry: $expectedVersionLine")
        }
        expectedStarterArtifacts.get().forEach { artifact ->
            val hasModule = text.contains("io.github.gsswain.starters:$artifact")
            val hasGroupName =
                text.contains("group = \"io.github.gsswain.starters\", name = \"$artifact\"")
            if (!hasModule && !hasGroupName) {
                throw GradleException("Catalog missing starter alias for $artifact")
            }
        }
        logger.lifecycle(
            "Catalog TOML verified: ${expectedStarterArtifacts.get().size} starter aliases @ ${expectedVersion.get()}",
        )
    }
}

val generateCatalog = tasks.named("generateCatalogAsToml")

val verifyCatalogToml =
    tasks.register<VerifyCatalogTomlTask>("verifyCatalogToml") {
        dependsOn(generateCatalog)
        catalogFile.set(layout.buildDirectory.file("version-catalog/libs.versions.toml"))
        expectedVersion.set(project.version.toString())
        expectedStarterArtifacts.set(
            starterNames.flatMap { listOf("gsswain-starter-$it", "gsswain-starter-$it-test") },
        )
    }

tasks.named("check") {
    dependsOn(verifyCatalogToml)
}
