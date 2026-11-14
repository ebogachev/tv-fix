pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

rootProject.name = "tv-flix"

include(":shared")
include(":catalog")
include(":engine")
include(":ui-common")
include(":app-desktop")

// Android SDK is not installed in this environment. Uncomment after installing SDK 35.
include(":app-android")
