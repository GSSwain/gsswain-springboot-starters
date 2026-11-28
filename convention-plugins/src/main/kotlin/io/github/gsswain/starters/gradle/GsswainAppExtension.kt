package io.github.gsswain.starters.gradle

import org.gradle.api.provider.Property

abstract class GsswainAppExtension {
    abstract val autoAddCore: Property<Boolean>
}
