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
    ":core:mika",
    ":core:ai-providers",
    ":core:memory",
    ":core:voice",
    ":core:character-3d",
    ":core:device-profiler",
    ":core:security",
    ":core:automation",
    ":core:ui-pcb",
    ":feature:gaming-overlay",
    ":feature:game-analysis",
    ":feature:music",
    ":feature:ecosystem"
)
