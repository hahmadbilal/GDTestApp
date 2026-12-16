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
rootProject.name = "gdpromo-native"
include(":model", ":domain", ":data", ":sdk")
// Spike criterion 2 only: a Java app built with and without the core, minified by R8, to measure added size.
include(":sizeprobe", ":nativehost")
