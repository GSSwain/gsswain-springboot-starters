import java.util.Properties
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
    `maven-publish`
}

val rootProps =
    Properties().apply {
        val propsFile = file("../gradle.properties")
        if (propsFile.exists()) {
            propsFile.inputStream().use { load(it) }
        }
    }

val resolvedVersion =
    (findProperty("releaseVersion") as String?)?.takeIf { it.isNotBlank() }
        ?: rootProps.getProperty("version", "spring-bootV4.1.3_26112026_0-SNAPSHOT")

group = "io.github.gsswain.starters"
version = resolvedVersion
description = "Gradle convention plugins for gsswain-springboot-starters"

java {
    toolchain {
        val requestedJava = (findProperty("springboot.javaVersion") as String?)?.toIntOrNull() ?: 25
        languageVersion.set(JavaLanguageVersion.of(requestedJava))
    }
}

dependencies {
    implementation(libs.spring.boot.gradle.plugin)
    implementation(libs.protobuf.gradle.plugin)
    implementation(libs.spotless.gradle.plugin)
    implementation(libs.pitest.gradle.plugin)
    implementation(libs.cyclonedx.gradle.plugin)

    testImplementation(gradleTestKit())
    testImplementation(platform(libs.spring.boot.dependencies))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

abstract class GenerateVersionPropertiesTask : DefaultTask() {
    @get:Input abstract val entries: MapProperty<String, String>
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val target = outputDir.file("META-INF/springboot-starters-version.properties").get().asFile
        target.parentFile.mkdirs()
        val content =
            entries.get().toSortedMap().entries.joinToString("\n", postfix = "\n") { (k, v) ->
                "$k=$v"
            }
        target.writeText(content)
    }
}

val generateVersionProperties =
    tasks.register<GenerateVersionPropertiesTask>("generateVersionProperties") {
        outputDir.set(layout.buildDirectory.dir("generated/resources/version-properties"))
        entries.set(
            mapOf(
                "version" to project.version.toString(),
                "javaVersion" to libs.versions.java.get(),
                "jacocoVersion" to libs.versions.jacoco.get(),
                "pitestVersion" to libs.versions.pitest.asProvider().get(),
                "pitestJunit5PluginVersion" to libs.versions.pitest.junit5.plugin.get(),
                "protobufVersion" to libs.versions.protobuf.asProvider().get(),
                "trivyVersion" to libs.versions.trivy.get(),
            ),
        )
    }

sourceSets.main {
    resources.srcDir(generateVersionProperties)
}

gradlePlugin {
    plugins {
        create("quality") {
            id = "io.github.gsswain.starters.quality"
            implementationClass = "io.github.gsswain.starters.gradle.QualityConventionPlugin"
            displayName = "Spring Boot Quality Convention Plugin"
            description = "Configures test suites, Spotless, JaCoCo, PITest, CycloneDX, and Trivy."
        }
        create("javaLibrary") {
            id = "io.github.gsswain.starters.java-library"
            implementationClass = "io.github.gsswain.starters.gradle.JavaLibraryConventionPlugin"
            displayName = "Spring Boot Java Library Convention Plugin"
            description = "Configures Java 25 libraries & Spring Boot 4 starters with BOM import."
        }
        create("springBootApp") {
            id = "io.github.gsswain.starters.spring-boot-app"
            implementationClass = "io.github.gsswain.starters.gradle.SpringBootAppConventionPlugin"
            displayName = "Spring Boot App Convention Plugin"
            description = "Single-version consumer plugin auto-importing springboot-starters-bom."
        }
    }
}

publishing {
    publications {
        withType<MavenPublication>().configureEach {
            if (name == "pluginMaven") {
                artifactId = "springboot-starters-convention-plugins"
            }
            pom {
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

tasks.test {
    useJUnitPlatform()
    systemProperty("springboot.plugin.version", project.version.toString())
    systemProperty("springboot.root.dir", rootDir.parentFile.absolutePath)
}
