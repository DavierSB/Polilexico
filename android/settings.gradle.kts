pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("androidx.*")
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.android.library") {
                useModule("com.android.tools.build:gradle:${requested.version}")
            }
        }
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("androidx.*")
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
            }
        }
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "Lexico"

include(":engine-bridge")
include(":model")
include(":game")
include(":ui:common", ":ui:board")
include(":ui:modes:classic", ":ui:modes:duplicate", ":ui:modes:analysis", ":ui:modes:recall", ":ui:modes:sprint", ":ui:modes:anagram", ":ui:modes:lists", ":ui:modes:polidup")
include(":ui:games")
include(":sounds")
include(":app")
include(":soundboard")
