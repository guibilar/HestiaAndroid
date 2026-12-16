pluginManagement {
    // The convention plugins (T30).
    includeBuild("build-logic")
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

rootProject.name = "HestiaAndroid"
include(
    ":core:common", ":core:network", ":core:finance", ":core:today", ":core:documents", ":core:tasks", ":core:home", ":core:people", ":core:journal", ":core:calendar", ":core:ui",
    ":feature:finance", ":feature:documents", ":feature:tasks", ":feature:home", ":feature:people", ":feature:journal", ":feature:timeline", ":feature:search", ":feature:inbox", ":feature:calendar", ":app",
)
