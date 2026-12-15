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

rootProject.name = "soniq-app"

// Vendored provider-agnostic framework library.
include(":soniq-base")

// YT Music-themed application module (included automatically once created).
if (file("app/build.gradle.kts").isFile) {
    include(":app")
}
