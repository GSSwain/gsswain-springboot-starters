package io.github.gsswain.starters.gradle

import java.io.File
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class JavaLibraryPluginFunctionalTest {

    @TempDir lateinit var projectDir: File

    @Test
    fun `java-library plugin imports BOM, names starter artifact, and generates sources and javadoc jars`() {
        File(projectDir, "settings.gradle.kts").writeText("""rootProject.name = "starter-demo"""")
        File(projectDir, "build.gradle.kts")
            .writeText(
                """
                plugins {
                    id("io.github.gsswain.starters.java-library")
                }

                group = "io.github.gsswain.starters"
                version = "1.0.0-test"

                repositories {
                    mavenLocal()
                    mavenCentral()
                }

                dependencies {
                    api("org.springframework.boot:spring-boot-autoconfigure")
                    testImplementation("org.springframework.boot:spring-boot-starter-test")
                }
                """
                    .trimIndent(),
            )

        val srcDir = File(projectDir, "src/main/java/com/example/demo")
        srcDir.mkdirs()
        File(srcDir, "Adder.java")
            .writeText(
                """
                package com.example.demo;

                /** Simple adder library class. */
                public class Adder {
                  /** Adds two ints. */
                  public int add(int a, int b) {
                    return a + b;
                  }
                }
                """
                    .trimIndent() + "\n",
            )

        val testDir = File(projectDir, "src/test/java/com/example/demo")
        testDir.mkdirs()
        File(testDir, "AdderTest.java")
            .writeText(
                """
                package com.example.demo;

                import static org.junit.jupiter.api.Assertions.assertEquals;

                import org.junit.jupiter.api.Test;

                class AdderTest {
                  @Test
                  void addsNumbers() {
                    assertEquals(5, new Adder().add(2, 3));
                  }
                }
                """
                    .trimIndent() + "\n",
            )

        val result =
            GradleRunner.create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments("build", "generatePomFileForMavenPublication")
                .build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":sourcesJar")?.outcome)
        assertEquals(TaskOutcome.SUCCESS, result.task(":javadocJar")?.outcome)
        val pomText = File(projectDir, "build/publications/maven/pom-default.xml").readText()
        assertTrue(pomText.contains("<artifactId>springboot-starter-demo</artifactId>"))
    }
}
