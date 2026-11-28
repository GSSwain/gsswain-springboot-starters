package io.github.gsswain.starters.gradle

import com.google.protobuf.gradle.ProtobufExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion

class JavaLibraryConventionPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        project.pluginManager.apply("java-library")
        project.pluginManager.apply("maven-publish")
        project.pluginManager.apply(QualityConventionPlugin::class.java)

        configureToolchainAndCompiler(project)
        configureBomAutoImport(project)
        configureProtobufHook(project)
        configurePublishing(project)
    }

    private fun configureToolchainAndCompiler(project: Project) {
        val requestedJava =
            (project.findProperty("springboot.javaVersion") as String?)?.toIntOrNull()
                ?: PluginVersion.javaVersion()
        project.extensions.configure(JavaPluginExtension::class.java) {
            toolchain.languageVersion.set(JavaLanguageVersion.of(requestedJava))
            withSourcesJar()
            withJavadocJar()
        }
        project.tasks.withType(JavaCompile::class.java).configureEach {
            options.encoding = "UTF-8"
            options.compilerArgs.add("-parameters")
        }
    }

    private fun configureBomAutoImport(project: Project) {
        val localBom = project.rootProject.findProject(":platform:bom")
        val bomPlatform =
            if (localBom != null) {
                project.dependencies.platform(localBom)
            } else {
                project.dependencies.platform(
                    "io.github.gsswain.starters:springboot-starters-bom:${PluginVersion.current()}",
                )
            }
        listOf(
                "api",
                "compileOnly",
                "annotationProcessor",
                "testImplementation",
                "testAnnotationProcessor",
                "integrationTestImplementation",
                "contractTestImplementation",
                "archTestImplementation",
            )
            .forEach { configName ->
                project.configurations.matching { it.name == configName }.configureEach {
                    project.dependencies.add(configName, bomPlatform)
                }
            }
    }

    private fun configureProtobufHook(project: Project) {
        project.pluginManager.withPlugin("com.google.protobuf") {
            project.extensions.configure(ProtobufExtension::class.java) {
                protoc {
                    artifact = "com.google.protobuf:protoc:${PluginVersion.protobufVersion()}"
                }
            }
        }
    }

    private fun configurePublishing(project: Project) {
        project.extensions.configure(PublishingExtension::class.java) {
            publications.create("maven", MavenPublication::class.java) {
                from(project.components.getByName("java"))
                artifactId =
                    if (project.name.startsWith("starter-")) {
                        "springboot-${project.name}"
                    } else {
                        project.name
                    }
                pom {
                    name.set(artifactId)
                    url.set("https://github.com/gsswain/gsswain-springboot-starters")
                }
            }
            repositories.maven {
                name = "GitHubPackages"
                url =
                    project.uri(
                        "https://maven.pkg.github.com/gsswain/gsswain-springboot-starters",
                    )
                credentials {
                    username =
                        System.getenv("GITHUB_ACTOR") ?: project.findProperty("gpr.user") as String?
                    password =
                        System.getenv("GITHUB_TOKEN") ?: project.findProperty("gpr.key") as String?
                }
            }
        }
    }
}
