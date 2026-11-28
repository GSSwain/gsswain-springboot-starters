package io.github.gsswain.starters.gradle

import java.util.Properties

internal object PluginVersion {
    private const val RESOURCE_PATH = "META-INF/springboot-starters-version.properties"

    private val properties: Properties by lazy {
        val props = Properties()
        val stream =
            PluginVersion::class.java.classLoader.getResourceAsStream(RESOURCE_PATH)
                ?: error("Missing embedded version metadata resource: $RESOURCE_PATH")
        stream.use { props.load(it) }
        props
    }

    fun current(): String = required("version")

    fun javaVersion(): Int = required("javaVersion").toInt()

    fun jacocoVersion(): String = required("jacocoVersion")

    fun pitestVersion(): String = required("pitestVersion")

    fun pitestJunit5PluginVersion(): String = required("pitestJunit5PluginVersion")

    fun protobufVersion(): String = required("protobufVersion")

    private fun required(key: String): String =
        properties.getProperty(key)?.takeIf { it.isNotBlank() }
            ?: error("Missing key '$key' in $RESOURCE_PATH")
}
