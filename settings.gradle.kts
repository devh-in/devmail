pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Devmail"
include(":app")
include(":core:model")
include(":core:network")
include(":core:designsystem", ":core:database", ":core:pgp", ":core:data", ":feature:auth", ":feature:inbox", ":feature:detail", ":feature:compose", ":feature:settings", ":feature:attachment", ":feature:calls", ":feature:chat", ":feature:calendar", ":feature:docs", ":feature:forms", ":feature:drive", ":feature:profile")
