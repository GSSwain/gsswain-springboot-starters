package io.github.gsswain.starters.gradle

import com.diffplug.gradle.spotless.SpotlessExtension
import info.solidsoft.gradle.pitest.PitestPluginExtension
import java.math.BigDecimal
import org.cyclonedx.gradle.CyclonedxAggregateTask
import org.cyclonedx.gradle.CyclonedxDirectTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.RegularFile
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.plugins.jvm.JvmTestSuite
import org.gradle.testing.base.TestingExtension
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport

class QualityConventionPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        project.pluginManager.apply("jvm-test-suite")
        project.pluginManager.apply("jacoco")
        project.pluginManager.apply("com.diffplug.spotless")
        project.pluginManager.apply("info.solidsoft.pitest")
        project.pluginManager.apply("org.cyclonedx.bom")

        val extension = createExtension(project)
        configureTestSuites(project)
        configureSpotless(project)
        configureJacoco(project, extension)
        configurePitest(project, extension)
        configureCycloneDxAndTrivy(project, extension)
        configureLifecycleTasks(project)
    }

    private fun createExtension(project: Project): SpringBootQualityExtension {
        val ext = project.extensions.create("springbootQuality", SpringBootQualityExtension::class.java)
        ext.lineCoverageMinimum.convention(BigDecimal("0.80"))
        ext.branchCoverageMinimum.convention(BigDecimal("0.70"))
        ext.mutationThreshold.convention(60)
        ext.coverageExclusions.convention(
            listOf(
                "**/proto/**",
                "**/*Proto.class",
                "**/*Proto$*.class",
                "**/*OuterClass*.class",
                "**/*Application.class",
            ),
        )
        ext.pitestExcludedClasses.convention(
            listOf(
                "*.proto.*",
                "*Proto",
                "*Proto$*",
                "*OuterClass*",
                "*Application",
            ),
        )
        ext.trivyFailOnSeverity.convention("HIGH,CRITICAL")
        val trivyReq =
            (project.findProperty("springboot.trivy.required") as String?)?.toBooleanStrictOrNull()
                ?: false
        ext.trivyRequired.convention(trivyReq)
        return ext
    }

    private fun configureTestSuites(project: Project) {
        val javaExt = project.extensions.getByType(JavaPluginExtension::class.java)
        val mainSourceSet = javaExt.sourceSets.getByName("main")

        project.extensions.configure(TestingExtension::class.java) {
            val testSuite =
                suites.named("test", JvmTestSuite::class.java) {
                    useJUnitJupiter()
                }

            listOf("integrationTest", "contractTest", "archTest").forEach { suiteName ->
                suites.register(suiteName, JvmTestSuite::class.java) {
                    useJUnitJupiter()
                    sources {
                        compileClasspath += mainSourceSet.output
                        runtimeClasspath += mainSourceSet.output
                    }
                    targets.all {
                        testTask.configure {
                            shouldRunAfter(testSuite)
                        }
                    }
                }
            }
        }

        // Align JUnit 6 launcher across all test suites and share testImplementation/testRuntimeOnly
        project.dependencies.add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher")
        val testImpl = project.configurations.named("testImplementation")
        val testRuntime = project.configurations.named("testRuntimeOnly")
        val mainCompile = project.configurations.named("compileClasspath")
        val mainRuntime = project.configurations.named("runtimeClasspath")

        listOf("integrationTest", "contractTest", "archTest").forEach { suiteName ->
            project.configurations.named("${suiteName}Implementation").configure {
                extendsFrom(testImpl.get())
            }
            project.configurations.named("${suiteName}RuntimeOnly").configure {
                extendsFrom(testRuntime.get())
            }
            project.configurations.named("${suiteName}CompileClasspath").configure {
                extendsFrom(mainCompile.get())
            }
            project.configurations.named("${suiteName}RuntimeClasspath").configure {
                extendsFrom(mainRuntime.get())
            }
        }
    }

    private fun configureSpotless(project: Project) {
        project.extensions.configure(SpotlessExtension::class.java) {
            java {
                target("src/*/java/**/*.java")
                targetExclude("**/build/generated/**")
                googleJavaFormat()
                removeUnusedImports()
                trimTrailingWhitespace()
                endWithNewline()
            }
        }
    }

    private fun configureJacoco(project: Project, extension: SpringBootQualityExtension) {
        project.extensions.configure(JacocoPluginExtension::class.java) {
            toolVersion = PluginVersion.jacocoVersion()
        }

        val javaExt = project.extensions.getByType(JavaPluginExtension::class.java)
        val mainClassesDirs = javaExt.sourceSets.getByName("main").output.classesDirs

        project.tasks.named("jacocoTestReport", JacocoReport::class.java) {
            dependsOn(project.tasks.named("test"))
            reports {
                xml.required.set(true)
                html.required.set(true)
            }
        }

        project.tasks.named(
            "jacocoTestCoverageVerification",
            JacocoCoverageVerification::class.java,
        ) {
            dependsOn(project.tasks.named("test"))
        }

        project.afterEvaluate {
            val excludes = extension.coverageExclusions.get()
            val filteredDirs =
                mainClassesDirs.files.map { dir -> project.fileTree(dir) { exclude(excludes) } }

            project.tasks.named("jacocoTestReport", JacocoReport::class.java) {
                classDirectories.setFrom(filteredDirs)
            }

            project.tasks.named(
                "jacocoTestCoverageVerification",
                JacocoCoverageVerification::class.java,
            ) {
                classDirectories.setFrom(filteredDirs)
                violationRules {
                    rule {
                        limit {
                            counter = "LINE"
                            value = "COVEREDRATIO"
                            minimum = extension.lineCoverageMinimum.get()
                        }
                        limit {
                            counter = "BRANCH"
                            value = "COVEREDRATIO"
                            minimum = extension.branchCoverageMinimum.get()
                        }
                    }
                }
            }
        }
    }

    private fun configurePitest(project: Project, extension: SpringBootQualityExtension) {
        project.extensions.configure(PitestPluginExtension::class.java) {
            pitestVersion.set(PluginVersion.pitestVersion())
            junit5PluginVersion.set(PluginVersion.pitestJunit5PluginVersion())
            useClasspathFile.set(true)
            outputFormats.set(listOf("HTML", "XML"))
            targetClasses.convention(
                project.provider {
                    val g = project.group.toString()
                    if (g.isNotBlank()) setOf("$g.*") else setOf("*")
                },
            )
            mutationThreshold.set(extension.mutationThreshold)
            excludedClasses.set(extension.pitestExcludedClasses)
            failWhenNoMutations.set(false)
        }
    }

    private fun configureCycloneDxAndTrivy(project: Project, extension: SpringBootQualityExtension) {
        val sbomJson = project.layout.buildDirectory.file("reports/sbom/bom.json")

        project.tasks.withType(CyclonedxDirectTask::class.java).configureEach {
            jsonOutput.set(sbomJson)
            xmlOutput.convention(null as RegularFile?)
        }
        project.tasks.withType(CyclonedxAggregateTask::class.java).configureEach {
            jsonOutput.set(sbomJson)
            xmlOutput.convention(null as RegularFile?)
        }

        val trivyExe =
            (project.findProperty("springboot.trivy.executable") as String?)?.takeIf {
                it.isNotBlank()
            } ?: "trivy"

        project.tasks.register("trivyScan", TrivyScanTask::class.java) {
            group = "verification"
            description = "Scans the generated CycloneDX SBOM with Trivy."
            dependsOn(project.tasks.named("cyclonedxBom"))
            sbomFile.set(sbomJson)
            severity.set(extension.trivyFailOnSeverity)
            required.set(extension.trivyRequired)
            trivyExecutable.set(trivyExe)
        }
    }

    private fun configureLifecycleTasks(project: Project) {
        project.tasks.named("check") {
            dependsOn(
                project.tasks.named("spotlessCheck"),
                project.tasks.named("test"),
                project.tasks.named("archTest"),
                project.tasks.named("jacocoTestReport"),
                project.tasks.named("jacocoTestCoverageVerification"),
            )
        }

        project.tasks.register("qualityCheck") {
            group = "verification"
            description =
                "Runs full CI quality gate: check, integrationTest, contractTest, pitest, cyclonedxBom, trivyScan."
            dependsOn(
                project.tasks.named("check"),
                project.tasks.named("integrationTest"),
                project.tasks.named("contractTest"),
                project.tasks.named("pitest"),
                project.tasks.named("cyclonedxBom"),
                project.tasks.named("trivyScan"),
            )
        }
    }
}
