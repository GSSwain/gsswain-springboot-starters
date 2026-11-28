package io.github.gsswain.starters.gradle

import java.math.BigDecimal
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

abstract class SpringBootQualityExtension {
    abstract val lineCoverageMinimum: Property<BigDecimal>
    abstract val branchCoverageMinimum: Property<BigDecimal>
    abstract val mutationThreshold: Property<Int>
    abstract val coverageExclusions: ListProperty<String>
    abstract val pitestExcludedClasses: ListProperty<String>
    abstract val trivyFailOnSeverity: Property<String>
    abstract val trivyRequired: Property<Boolean>
}
