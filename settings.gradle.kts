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

rootProject.name = "iran-plate-reader"
include(":app")
include(":core:model")
include(":core:common")
include(":core:export")
include(":core:database")
include(":core:media")
include(":core:ocr")
include(":core:fusion")
include(":core:pipeline")
include(":feature:review")
