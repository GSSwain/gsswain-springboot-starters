package io.github.gsswain.starters.gradle

import java.io.File
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class QualityPluginFunctionalTest {

    @TempDir lateinit var projectDir: File

    @Test
    fun `quality plugin enforces Spotless, JaCoCo, PITest on JUnit 6, test suite inheritance, CycloneDX, and Trivy`() {
        File(projectDir, "settings.gradle.kts").writeText("""rootProject.name = "quality-demo"""")
        File(projectDir, "build.gradle.kts")
            .writeText(
                """
                plugins {
                    id("io.github.gsswain.starters.java-library")
                }

                group = "com.example.q"
                version = "1.0.0-test"

                repositories {
                    mavenLocal()
                    mavenCentral()
                }

                dependencies {
                    testImplementation("org.springframework.boot:spring-boot-starter-test")
                    archTestImplementation("com.tngtech.archunit:archunit-junit6")
                }
                """
                    .trimIndent(),
            )

        val mainDir = File(projectDir, "src/main/java/com/example/q")
        mainDir.mkdirs()
        val calcFile = File(mainDir, "Calculator.java")
        // Intentionally badly formatted first to prove Spotless catches it
        calcFile.writeText(
            """
            package com.example.q;
            public class Calculator {
                public int clamp(int value, int min, int max) {
                    if (value < min) { return min; }
                    if (value > max) { return max; }
                    return value;
                }
                public int add(int a, int b) {
                    return a + b;
                }
            }
            """
                .trimIndent() + "\n",
        )

        val testDir = File(projectDir, "src/test/java/com/example/q")
        testDir.mkdirs()
        val calcTestFile = File(testDir, "CalculatorTest.java")
        // Weak test first to prove JaCoCo & PITest fail when coverage/mutation below thresholds
        calcTestFile.writeText(
            """
            package com.example.q;

            import org.junit.jupiter.api.Test;

            class CalculatorTest {
              @Test
              void weakSmoke() {
                new Calculator().clamp(5, 0, 10);
              }
            }
            """
                .trimIndent() + "\n",
        )

        // Integration test uses JUnit 6 inherited from testImplementation with no duplicate dep
        val intDir = File(projectDir, "src/integrationTest/java/com/example/q")
        intDir.mkdirs()
        File(intDir, "CalculatorIntegrationTest.java")
            .writeText(
                """
                package com.example.q;

                import static org.junit.jupiter.api.Assertions.assertEquals;

                import org.junit.jupiter.api.Test;

                class CalculatorIntegrationTest {
                  @Test
                  void runsInIntegrationSuite() {
                    assertEquals(10, new Calculator().clamp(15, 0, 10));
                  }
                }
                """
                    .trimIndent() + "\n",
            )

        // 1. Spotless fails on unformatted Java (spotlessJavaCheck fails)
        val spotlessFail =
            GradleRunner.create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments("spotlessCheck")
                .buildAndFail()
        assertEquals(TaskOutcome.FAILED, spotlessFail.task(":spotlessJavaCheck")?.outcome)

        // 2. JaCoCo fails on weak branch coverage (< 70%)
        val jacocoFail =
            GradleRunner.create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments("jacocoTestCoverageVerification")
                .buildAndFail()
        assertEquals(
            TaskOutcome.FAILED,
            jacocoFail.task(":jacocoTestCoverageVerification")?.outcome,
        )

        // 3. PITest fails on weak assertions (< 60% mutation score on JUnit 6)
        val pitestFail =
            GradleRunner.create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments("pitest")
                .buildAndFail()
        assertEquals(TaskOutcome.FAILED, pitestFail.task(":pitest")?.outcome)
        assertTrue(
            pitestFail.output.contains("Mutation score", ignoreCase = true) ||
                pitestFail.output.contains("below threshold", ignoreCase = true),
            "Expected PITest threshold failure, got:\n${pitestFail.output}",
        )

        // 4. Trivy fails closed when required=true and executable is absent
        val trivyFail =
            GradleRunner.create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "trivyScan",
                    "-Pspringboot.trivy.required=true",
                    "-Pspringboot.trivy.executable=nonexistent-trivy-bin",
                )
                .buildAndFail()
        assertEquals(TaskOutcome.FAILED, trivyFail.task(":trivyScan")?.outcome)

        // Now strengthen tests & format with Spotless
        calcTestFile.writeText(
            """
            package com.example.q;

            import static org.junit.jupiter.api.Assertions.assertEquals;

            import org.junit.jupiter.api.Test;

            class CalculatorTest {
              @Test
              void clampsLowMidHigh() {
                Calculator calc = new Calculator();
                assertEquals(2, calc.clamp(-5, 2, 10));
                assertEquals(2, calc.clamp(2, 2, 10));
                assertEquals(5, calc.clamp(5, 2, 10));
                assertEquals(10, calc.clamp(10, 2, 10));
                assertEquals(10, calc.clamp(20, 2, 10));
                assertEquals(7, calc.add(3, 4));
              }
            }
            """
                .trimIndent() + "\n",
        )

        val applyAndPass =
            GradleRunner.create()
                .withProjectDir(projectDir)
                .withPluginClasspath()
                .withArguments(
                    "spotlessApply",
                    "qualityCheck",
                    "-Pspringboot.trivy.executable=nonexistent-trivy-bin",
                )
                .build()

        assertTrue(
            applyAndPass.task(":spotlessCheck")?.outcome in
                setOf(TaskOutcome.SUCCESS, TaskOutcome.UP_TO_DATE),
        )
        assertEquals(TaskOutcome.SUCCESS, applyAndPass.task(":test")?.outcome)
        assertEquals(TaskOutcome.SUCCESS, applyAndPass.task(":integrationTest")?.outcome)
        assertEquals(TaskOutcome.SUCCESS, applyAndPass.task(":jacocoTestCoverageVerification")?.outcome)
        assertEquals(TaskOutcome.SUCCESS, applyAndPass.task(":pitest")?.outcome)
        assertEquals(TaskOutcome.SUCCESS, applyAndPass.task(":cyclonedxBom")?.outcome)
        assertTrue(File(projectDir, "build/reports/sbom/bom.json").exists())
    }
}
