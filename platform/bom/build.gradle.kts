import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.TaskAction

plugins {
    base
    `java-platform`
    `maven-publish`
}

group = "io.github.gsswain.starters"
version = (findProperty("releaseVersion") as String?)?.takeIf { it.isNotBlank() } ?: rootProject.version
description = "Unified Bill of Materials (BOM) for gsswain-springboot-starters"

val starterNames =
    listOf("core", "web", "webflux", "webclient", "pubsub", "spanner", "postgres", "redis")

javaPlatform {
    allowDependencies()
}

dependencies {
    // Upstream BOMs imported in strict precedence order
    api(platform(libs.spring.boot.dependencies))
    api(platform(libs.spring.cloud.dependencies))
    api(platform(libs.spring.cloud.gcp.dependencies))
    api(platform(libs.testcontainers.bom))

    constraints {
        // Internal runtime & test starters (always aligned to BOM version)
        starterNames.forEach { name ->
            val runtimePath = ":starters:starter-$name"
            val testPath = ":starters:starter-$name-test"
            if (rootProject.findProject(runtimePath) != null) {
                api(project(runtimePath))
            } else {
                api("io.github.gsswain.starters:springboot-starter-$name:${project.version}")
            }
            if (rootProject.findProject(testPath) != null) {
                api(project(testPath))
            } else {
                api("io.github.gsswain.starters:springboot-starter-$name-test:${project.version}")
            }
        }

        // Curated non-BOM libraries
        api(libs.logstash.logback.encoder)
        api(libs.protobuf.java)
        api(libs.protobuf.java.util)
        api(libs.pact.consumer.junit5)
        api(libs.pact.provider.spring7)
        api(libs.archunit.junit6)
        api(libs.wiremock.jetty12)
        api(libs.datasource.micrometer)
        api(libs.datasource.micrometer.spring.boot)

        // Transitive security remediation constraints (Trivy CVE fixes)
        api(libs.guava)
        api(libs.handlebars)
        api(libs.bouncycastle.bcprov)
        api(libs.bouncycastle.bcpkix)
        api(libs.bouncycastle.bcutil)
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "springboot-starters-bom"
            from(components["javaPlatform"])
            pom {
                name.set("springboot-starters-bom")
                description.set(project.description)
                url.set("https://github.com/gsswain/gsswain-springboot-starters")
            }
        }
    }
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/gsswain/gsswain-springboot-starters")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: findProperty("gpr.user") as String?
                password = System.getenv("GITHUB_TOKEN") ?: findProperty("gpr.key") as String?
            }
        }
    }
}

// Synthetic resolvable configuration verifying every managed upstream BOM & non-BOM library resolves cleanly together
val bomResolutionCheck =
    configurations.create("bomResolutionCheck") {
        isCanBeConsumed = false
        isCanBeResolved = true
        attributes {
            attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
            attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        }
    }

dependencies {
    bomResolutionCheck(platform(project(":platform:bom")))
    bomResolutionCheck("org.springframework.boot:spring-boot-starter-webmvc")
    bomResolutionCheck("org.springframework.boot:spring-boot-starter-webflux")
    bomResolutionCheck("org.springframework.boot:spring-boot-starter-actuator")
    bomResolutionCheck("org.springframework.boot:spring-boot-starter-opentelemetry")
    bomResolutionCheck("org.springframework.boot:spring-boot-starter-data-redis")
    bomResolutionCheck("org.springframework.boot:spring-boot-starter-jdbc")
    bomResolutionCheck("org.springframework.boot:spring-boot-starter-flyway")
    bomResolutionCheck("com.google.cloud:spring-cloud-gcp-starter-pubsub")
    bomResolutionCheck("com.google.cloud:spring-cloud-gcp-starter-data-spanner")
    bomResolutionCheck("com.google.cloud:spring-cloud-gcp-starter-sql-postgresql")
    bomResolutionCheck("net.logstash.logback:logstash-logback-encoder")
    bomResolutionCheck("com.google.protobuf:protobuf-java")
    bomResolutionCheck("com.google.protobuf:protobuf-java-util")
    bomResolutionCheck("org.testcontainers:testcontainers-junit-jupiter")
    bomResolutionCheck("org.testcontainers:testcontainers-postgresql")
    bomResolutionCheck("org.testcontainers:testcontainers-gcloud")
    bomResolutionCheck("au.com.dius.pact.consumer:junit5")
    bomResolutionCheck("au.com.dius.pact.provider:spring7")
    bomResolutionCheck("com.tngtech.archunit:archunit-junit6")
    bomResolutionCheck("org.wiremock:wiremock-jetty12")
    bomResolutionCheck("net.ttddyy.observation:datasource-micrometer")
    bomResolutionCheck("net.ttddyy.observation:datasource-micrometer-spring-boot")
}

abstract class VerifyBomPomTask : DefaultTask() {
    @get:InputFile abstract val pomFile: RegularFileProperty
    @get:Input abstract val expectedVersion: Property<String>
    @get:Input abstract val expectedStarterArtifacts: ListProperty<String>

    @TaskAction
    fun verify() {
        val file: File = pomFile.get().asFile
        if (!file.exists()) {
            throw GradleException("Generated BOM POM not found: ${file.absolutePath}")
        }
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val deps = doc.getElementsByTagName("dependency")
        val managed = mutableMapOf<String, Triple<String, String?, String?>>()
        for (i in 0 until deps.length) {
            val node = deps.item(i)
            val children = node.childNodes
            var g = ""
            var a = ""
            var v = ""
            var type: String? = null
            var scope: String? = null
            for (j in 0 until children.length) {
                val c = children.item(j)
                when (c.nodeName) {
                    "groupId" -> g = c.textContent.trim()
                    "artifactId" -> a = c.textContent.trim()
                    "version" -> v = c.textContent.trim()
                    "type" -> type = c.textContent.trim()
                    "scope" -> scope = c.textContent.trim()
                }
            }
            if (g.isNotEmpty() && a.isNotEmpty()) {
                managed["$g:$a"] = Triple(v, type, scope)
            }
        }

        val requiredBoms =
            listOf(
                "org.springframework.boot:spring-boot-dependencies",
                "org.springframework.cloud:spring-cloud-dependencies",
                "com.google.cloud:spring-cloud-gcp-dependencies",
                "org.testcontainers:testcontainers-bom",
            )
        requiredBoms.forEach { bom ->
            val entry = managed[bom]
                ?: throw GradleException("Missing upstream BOM import in POM: $bom")
            if (entry.second != "pom" || entry.third != "import") {
                throw GradleException("Upstream BOM $bom must have type=pom, scope=import; got $entry")
            }
        }

        val ver = expectedVersion.get()
        expectedStarterArtifacts.get().forEach { artifact ->
            val key = "io.github.gsswain.starters:$artifact"
            val entry = managed[key]
                ?: throw GradleException("Missing internal starter constraint in POM: $key")
            if (entry.first != ver) {
                throw GradleException("Starter $key has version ${entry.first}, expected $ver")
            }
        }

        val requiredManaged =
            listOf(
                "net.logstash.logback:logstash-logback-encoder",
                "com.google.protobuf:protobuf-java",
                "com.google.protobuf:protobuf-java-util",
                "au.com.dius.pact.consumer:junit5",
                "au.com.dius.pact.provider:spring7",
                "com.tngtech.archunit:archunit-junit6",
                "org.wiremock:wiremock-jetty12",
                "net.ttddyy.observation:datasource-micrometer",
                "net.ttddyy.observation:datasource-micrometer-spring-boot",
            )
        requiredManaged.forEach { coord ->
            val entry = managed[coord]
                ?: throw GradleException("Missing curated non-BOM constraint in POM: $coord")
            if (entry.first.isBlank()) {
                throw GradleException("Constraint $coord has blank version in POM")
            }
        }

        val forbidden =
            listOf(
                "junit:junit",
                "com.fasterxml.jackson.core:jackson-databind",
                "org.testcontainers:postgresql",
                "org.testcontainers:gcloud",
            )
        forbidden.forEach { bad ->
            if (managed.containsKey(bad)) {
                throw GradleException("Forbidden legacy coordinate present in BOM POM: $bad")
            }
        }

        logger.lifecycle(
            "BOM POM verified: ${managed.size} managed entries, 4 upstream BOMs, ${expectedStarterArtifacts.get().size} internal starters @ $ver",
        )
    }
}

val generatePom = tasks.named("generatePomFileForMavenPublication")

val verifyBomPom =
    tasks.register<VerifyBomPomTask>("verifyBomPom") {
        dependsOn(generatePom)
        pomFile.set(layout.buildDirectory.file("publications/maven/pom-default.xml"))
        expectedVersion.set(project.version.toString())
        expectedStarterArtifacts.set(
            starterNames.flatMap { listOf("springboot-starter-$it", "springboot-starter-$it-test") },
        )
    }

val verifyBomResolution =
    tasks.register("verifyBomResolution") {
        val resolvedIds =
            bomResolutionCheck.incoming.resolutionResult.rootComponent.map { root ->
                val seen = mutableSetOf<String>()
                fun walk(c: org.gradle.api.artifacts.result.ResolvedComponentResult) {
                    val id = c.moduleVersion?.let { "${it.group}:${it.name}:${it.version}" } ?: return
                    if (seen.add(id)) {
                        c.dependencies
                            .filterIsInstance<org.gradle.api.artifacts.result.ResolvedDependencyResult>()
                            .forEach { walk(it.selected) }
                    }
                }
                walk(root)
                seen.toList().sorted()
            }
        inputs.property("resolvedIds", resolvedIds)
        doLast {
            val ids = resolvedIds.get()
            val protobufs = ids.filter { it.startsWith("com.google.protobuf:protobuf-java:") }
            if (protobufs.size != 1 || !protobufs.first().substringAfterLast(":").startsWith("4.")) {
                throw GradleException("Expected single Protobuf 4.x artifact, resolved: $protobufs")
            }
            val junit4 = ids.filter { it.startsWith("junit:junit:") }
            if (junit4.isNotEmpty()) {
                throw GradleException("Unexpected JUnit 4 on managed BOM classpath: $junit4")
            }
            logger.lifecycle(
                "BOM resolution verified (${ids.size} resolved modules; protobuf=${protobufs.first()})",
            )
        }
    }

tasks.named("check") {
    dependsOn(verifyBomPom, verifyBomResolution)
}
