package io.github.gsswain.starters.gradle

import org.gradle.api.provider.Property

abstract class SpringBootAppExtension {
    abstract val autoAddCore: Property<Boolean>
}
