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

rootProject.name = "HoraireDesMarees"

// :core = logique métier pure Kotlin (testable sur JVM), :app = application Wear OS.
include(":core")
// Permet de compiler/tester uniquement :core sans SDK Android : ./gradlew -PcoreOnly :core:test
if (!providers.gradleProperty("coreOnly").isPresent) {
    include(":app")
}
