pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "MikaAI"
include(
    ":app",
    ":core:mika-core",
    ":core:security",
    ":core:device-profiler",
    ":core:ai-provider",
    ":core:character-engine",
    ":feature:floating-overlay"
)
