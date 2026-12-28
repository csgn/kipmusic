// Google'ın Maven Central kopyası. Asıl adres sık istekte 429 verebiliyor.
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
