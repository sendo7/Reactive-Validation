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

rootProject.name = "ReactiveValidationCompose"
include(":app")

// Composite build — shared validation library (auto-substituted by root project name "validation-lib")
includeBuild("../validation-lib")
