import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    id("org.jetbrains.compose") version "1.8.2"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21"
}

repositories {
    google()
}

kotlin {
    jvmToolchain(11)
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":catalog"))
    implementation(project(":engine"))
    implementation(project(":ui-common"))
    implementation(compose.desktop.currentOs)
    implementation(compose.runtime)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.1")
    implementation("org.slf4j:slf4j-simple:2.0.16")
    implementation("me.friwi:jcefmaven:152.0.6")

    testImplementation(kotlin("test"))
}

compose.desktop {
    application {
        mainClass = "com.tvflix.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Deb)
            packageName = "tv-flix"
            packageVersion = "1.0.0"
            description = "TV-Flix desktop client"
            vendor = "TV-Flix"
        }
    }
}

tasks.test {
    useJUnitPlatform()
}
