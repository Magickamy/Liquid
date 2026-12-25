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
        maven { url = uri("https://jitpack.io") }
        maven { url = uri("https://raw.githubusercontent.com/bravepipeproject/maven-repo/master/repository") }
    }
}

rootProject.name = "Liquid"
include(
    ":app",
    ":simpmusic-common",
    ":simpmusic-domain",
    ":simpmusic-ktor",
    ":simpmusic-scraper",
)
project(":simpmusic-common").projectDir = file("integration/simpmusic-common")
project(":simpmusic-domain").projectDir = file("integration/simpmusic-domain")
project(":simpmusic-ktor").projectDir = file("integration/simpmusic-ktor")
project(":simpmusic-scraper").projectDir = file("integration/simpmusic-scraper")
