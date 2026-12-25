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

// The whole upstream SimpMusic build, with its own version catalog. Only the Full flavor consumes it.
includeBuild("third_party/SimpMusic") {
    dependencySubstitution {
        listOf("composeApp", "data", "domain", "common", "media3", "ktorExt", "kotlinYtmusicScraper").forEach {
            substitute(module("simpmusic:$it")).using(project(":$it"))
        }
    }
}
include(
    ":app",
    ":simpmusic-common",
    ":simpmusic-scraper",
)
project(":simpmusic-common").projectDir = file("integration/simpmusic-common")
project(":simpmusic-scraper").projectDir = file("integration/simpmusic-scraper")
