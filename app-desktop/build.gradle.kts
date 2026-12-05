import org.jetbrains.compose.desktop.application.dsl.TargetFormat

import java.util.Locale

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

tasks.register<Exec>("packageSteamDeck") {
    group = "distribution"
    description = "Builds a portable Steam Deck archive with Java and TorrServer."
    dependsOn("createDistributable")

    val stagingDir = layout.buildDirectory.dir("steam-deck/tv-flix")
    val archive = layout.buildDirectory.file("steam-deck/tv-flix-steam-deck-x86_64.tar.gz")

    doFirst {
        if (!System.getProperty("os.name").lowercase(Locale.ROOT).contains("linux") ||
            System.getProperty("os.arch") != "amd64"
        ) {
            throw GradleException("Steam Deck package must be built on Linux x86_64")
        }
        delete(stagingDir, layout.buildDirectory.dir("steam-deck/tv-flix-steam-deck-x86_64.tar.gz"))
        copy {
            from(layout.buildDirectory.dir("compose/binaries/main/app/tv-flix"))
            into(stagingDir)
        }
        copy {
            from(rootProject.file("bin/TorrServer")) { into("bin") }
            from(file("steam-deck"))
            into(stagingDir)
            filePermissions { unix(0b111101101) }
        }
    }
    workingDir = layout.buildDirectory.dir("steam-deck").get().asFile
    commandLine("tar", "-czf", archive.get().asFile.absolutePath, "tv-flix")
    outputs.file(archive)
    outputs.upToDateWhen { false }
}

tasks.register<Copy>("packageUbuntu") {
    group = "distribution"
    description = "Builds a portable Ubuntu archive with Java and TorrServer."
    dependsOn("packageSteamDeck")

    from(layout.buildDirectory.file("steam-deck/tv-flix-steam-deck-x86_64.tar.gz")) {
        rename { "tv-flix-ubuntu-x86_64.tar.gz" }
    }
    into(layout.buildDirectory.dir("ubuntu"))
    outputs.upToDateWhen { false }
}
