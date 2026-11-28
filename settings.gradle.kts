rootProject.name = "gsswain-springboot-starters"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
    if (file("convention-plugins/settings.gradle.kts").exists()) {
        includeBuild("convention-plugins")
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        mavenCentral()
    }
}

val allSubprojects = listOf(
    "platform:bom",
    "platform:catalog",
    "starters:starter-core",
    "starters:starter-core-test",
    "starters:starter-web",
    "starters:starter-web-test",
    "starters:starter-webflux",
    "starters:starter-webflux-test",
    "starters:starter-webclient",
    "starters:starter-webclient-test",
    "starters:starter-pubsub",
    "starters:starter-pubsub-test",
    "starters:starter-spanner",
    "starters:starter-spanner-test",
    "starters:starter-postgres",
    "starters:starter-postgres-test",
    "starters:starter-redis",
    "starters:starter-redis-test",
    "samples:sample-mvc-app",
    "samples:sample-webflux-app",
)

allSubprojects.forEach { projectPath ->
    val projectDir = file(projectPath.replace(":", "/"))
    if (projectDir.resolve("build.gradle.kts").exists()) {
        include(":$projectPath")
    }
}
