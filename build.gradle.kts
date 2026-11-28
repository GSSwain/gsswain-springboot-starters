plugins {
    alias(libs.plugins.protobuf) apply false
}

val resolvedVersion =
    (findProperty("releaseVersion") as String?)?.takeIf { it.isNotBlank() } ?: version.toString()

val starterArtifactToProjectPath =
    listOf(
            "core",
            "web",
            "webflux",
            "webclient",
            "pubsub",
            "spanner",
            "postgres",
            "redis",
        )
        .flatMap { name ->
            listOf(
                "io.github.gsswain.starters:springboot-starter-$name" to ":starters:starter-$name",
                "io.github.gsswain.starters:springboot-starter-$name-test" to
                    ":starters:starter-$name-test",
            )
        }
        .toMap()

allprojects {
    group = "io.github.gsswain.starters"
    version = resolvedVersion
}

subprojects {
    configurations.configureEach {
        resolutionStrategy.dependencySubstitution {
            starterArtifactToProjectPath.forEach { (coord, targetPath) ->
                if (path != targetPath && rootProject.findProject(targetPath) != null) {
                    substitute(module(coord))
                        .using(project(targetPath))
                        .because("Resolve starter from local monorepo workspace")
                }
            }
        }
    }
}

tasks.register("qualityCheck") {
    group = "verification"
    description = "Runs full quality verification across all included monorepo subprojects."
    subprojects.forEach { sub ->
        dependsOn(
            sub.tasks.matching { it.name == "qualityCheck" || it.name == "check" },
        )
    }
}
