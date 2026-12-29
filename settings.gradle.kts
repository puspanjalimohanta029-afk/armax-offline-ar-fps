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

rootProject.name = "Armax"

include(":app")
include(":core")
include(":vision")
include(":render")
include(":network")
include(":radar")
include(":gameplay")
include(":economy")
include(":ui")
