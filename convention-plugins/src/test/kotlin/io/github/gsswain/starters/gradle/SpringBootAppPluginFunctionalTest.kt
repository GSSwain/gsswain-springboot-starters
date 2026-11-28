package io.github.gsswain.starters.gradle

import java.io.File
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class SpringBootAppPluginFunctionalTest {

    @TempDir lateinit var projectDir: File

    @Test
    fun `single-version consumer resolves Boot 4 and BOM dependencies without versions and supports configuration cache`() {
        File(projectDir, "settings.gradle.kts").writeText("""rootProject.name = "consumer-app"""")
        File(projectDir, "build.gradle.kts")
            .writeText(
                """
                plugins {
                    id("io.github.gsswain.starters.spring-boot-app")
                }

                group = "com.example"
                version = "1.0.0"

                repositories {
                    mavenLocal()
                    mavenCentral()
                }

                springbootApp {
                    autoAddCore.set(false)
                }

                dependencies {
                    implementation("org.springframework.boot:spring-boot-starter-webmvc")
                    implementation("net.logstash.logback:logstash-logback-encoder")
                    implementation("com.google.protobuf:protobuf-java")
                    testImplementation("org.springframework.boot:spring-boot-starter-test")
                    archTestImplementation("com.tngtech.archunit:archunit-junit6")
                }
                """
                    .trimIndent(),
            )

        val srcDir = File(projectDir, "src/main/java/com/example")
        srcDir.mkdirs()
        File(srcDir, "Greeter.java")
            .writeText(
                """
                package com.example;

                public class Greeter {
                  public String greet(String name) {
                    return "Hello, " + (name == null || name.isBlank() ? "world" : name);
                  }
                }
                """
                    .trimIndent() + "\n",
            )

        val testDir = File(projectDir, "src/test/java/com/example")
        testDir.mkdirs()
        File(testDir, "GreeterTest.java")
            .writeText(
                """
                package com.example;

                import static org.junit.jupiter.api.Assertions.assertEquals;

                import org.junit.jupiter.api.Test;

                class GreeterTest {
                  @Test
                  void greetsNamedAndBlankInputs() {
                    Greeter greeter = new Greeter();
                    assertEquals("Hello, Ada", greeter.greet("Ada"));
                    assertEquals("Hello, world", greeter.greet(""));
                    assertEquals("Hello, world", greeter.greet(null));
                  }
                }
                """
                    .trimIndent() + "\n",
            )

        val result =
            GradleRunner.create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments("check", "--configuration-cache")
                .build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":test")?.outcome)
        assertEquals(TaskOutcome.SUCCESS, result.task(":spotlessCheck")?.outcome)
        assertEquals(TaskOutcome.SUCCESS, result.task(":jacocoTestCoverageVerification")?.outcome)
        assertTrue(
            result.output.contains("Configuration cache entry stored") ||
                result.output.contains("Reusing configuration cache"),
        )
    }

    @Test
    fun `bundled protobuf plugin compiles proto schema with zero version declarations`() {
        File(projectDir, "settings.gradle.kts").writeText("""rootProject.name = "proto-consumer"""")
        File(projectDir, "build.gradle.kts")
            .writeText(
                """
                plugins {
                    id("io.github.gsswain.starters.spring-boot-app")
                    id("com.google.protobuf")
                }

                group = "com.example"
                version = "1.0.0"

                repositories {
                    mavenLocal()
                    mavenCentral()
                }

                springbootApp {
                    autoAddCore.set(false)
                }

                dependencies {
                    implementation("com.google.protobuf:protobuf-java")
                }
                """
                    .trimIndent(),
            )

        val protoDir = File(projectDir, "src/main/proto")
        protoDir.mkdirs()
        File(protoDir, "hello.proto")
            .writeText(
                """
                syntax = "proto3";
                package com.example.proto;
                option java_multiple_files = true;
                message HelloMessage {
                  string text = 1;
                }
                """
                    .trimIndent() + "\n",
            )

        val result =
            GradleRunner.create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments("generateProto", "compileJava")
                .build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":generateProto")?.outcome)
        assertEquals(TaskOutcome.SUCCESS, result.task(":compileJava")?.outcome)
    }
}
