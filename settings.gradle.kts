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

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // bank-sms-ir (the SMS parser) is published from GitHub through JitPack.
        maven("https://jitpack.io") {
            content { includeGroup("com.github.Abolfazlrwm") }
        }
    }
}

rootProject.name = "Hesab"
include(":app")
