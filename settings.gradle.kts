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

rootProject.name = "WillDesign"

include(":app")
include(":core:model", ":core:domain", ":core:designsystem", ":core:config")
include(":core:data", ":core:database", ":core:network")
include(":asset", ":render")
include(":feature:catalog", ":feature:detail", ":feature:viewer")
