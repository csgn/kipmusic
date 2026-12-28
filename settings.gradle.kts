// Google's copy of Maven Central. The original answers 429 under frequent requests.
val centralMirror = "https://maven-central.storage-download.googleapis.com/maven2/"

pluginManagement {
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        maven(centralMirror)
        mavenCentral()
    }
}

rootProject.name = "kipmusic"
include(":core", ":app")
