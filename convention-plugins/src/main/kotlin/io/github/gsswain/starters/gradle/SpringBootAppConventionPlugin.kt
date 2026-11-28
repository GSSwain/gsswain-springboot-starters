package io.github.gsswain.starters.gradle

import com.google.protobuf.gradle.ProtobufExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.springframework.boot.gradle.dsl.SpringBootExtension

class SpringBootAppConventionPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        project.pluginManager.apply("java")
        project.pluginManager.apply("org.springframework.boot")
        project.pluginManager.apply(QualityConventionPlugin::class.java)

        val extension = project.extensions.create("springbootApp", SpringBootAppExtension::class.java)
        extension.autoAddCore.convention(true)

        configureToolchainAndCompiler(project)
        configureBomAutoImport(project)
        configureProtobufHook(project)
        configureSpringBootDefaults(project)

        project.afterEvaluate {
            if (extension.autoAddCore.get()) {
                project.dependencies.add(
                    "implementation",
                    "io.github.gsswain.starters:springboot-starter-core",
                )
            }
        }
    }

    private fun configureToolchainAndCompiler(project: Project) {
        val requestedJava =
            (project.findProperty("springboot.javaVersion") as String?)?.toIntOrNull()
                ?: PluginVersion.javaVersion()
        project.extensions.configure(JavaPluginExtension::class.java) {
            toolchain.languageVersion.set(JavaLanguageVersion.of(requestedJava))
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
                "implementation",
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
        val hasProtoSources =
            listOf("src/main/proto", "src/test/proto", "src/integrationTest/proto")
                .any { project.file(it).isDirectory }
        if (hasProtoSources) {
            project.pluginManager.apply("com.google.protobuf")
        }
        project.pluginManager.withPlugin("com.google.protobuf") {
            project.extensions.configure(ProtobufExtension::class.java) {
                protoc {
                    artifact = "com.google.protobuf:protoc:${PluginVersion.protobufVersion()}"
                }
            }
        }
    }

    private fun configureSpringBootDefaults(project: Project) {
        project.extensions.configure(SpringBootExtension::class.java) {
            buildInfo()
        }
    }
}
