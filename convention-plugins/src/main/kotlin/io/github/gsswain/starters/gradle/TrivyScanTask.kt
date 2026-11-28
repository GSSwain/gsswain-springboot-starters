package io.github.gsswain.starters.gradle

import java.io.File
import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import org.gradle.process.ExecOperations

@UntrackedTask(
    because =
        "Trivy scans against external vulnerability databases that update independently of build inputs",
)
abstract class TrivyScanTask @Inject constructor(private val execOperations: ExecOperations) :
    DefaultTask() {

    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sbomFile: RegularFileProperty

    @get:Input abstract val severity: Property<String>

    @get:Input abstract val required: Property<Boolean>

    @get:Input abstract val trivyExecutable: Property<String>

    @TaskAction
    fun scan() {
        val executableName = trivyExecutable.get()
        val resolved = findOnPath(executableName)
        if (resolved == null) {
            val message =
                "Trivy binary '$executableName' not found on PATH. Install Trivy or disable -Pspringboot.trivy.required=true for local runs."
            if (required.get()) {
                throw GradleException(message)
            }
            logger.warn("SKIPPING trivyScan: $message")
            return
        }

        val sbom = sbomFile.orNull?.asFile
        if (sbom == null || !sbom.exists()) {
            throw GradleException(
                "CycloneDX SBOM not found for Trivy scan: ${sbom?.absolutePath ?: "<unset>"}. Run cyclonedxBom first.",
            )
        }

        execOperations.exec {
            commandLine(
                resolved.absolutePath,
                "sbom",
                "--severity",
                severity.get(),
                "--exit-code",
                "1",
                sbom.absolutePath,
            )
        }
    }

    private fun findOnPath(executable: String): File? {
        val direct = File(executable)
        if (direct.isAbsolute && direct.canExecute()) {
            return direct
        }
        val pathEnv = System.getenv("PATH") ?: return null
        return pathEnv
            .split(File.pathSeparator)
            .asSequence()
            .map { File(it, executable) }
            .firstOrNull { it.isFile && it.canExecute() }
    }
}
