import org.jetbrains.compose.desktop.application.dsl.TargetFormat

import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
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
            targetFormats(TargetFormat.Deb, TargetFormat.Exe)
            packageName = "tv-flix"
            packageVersion = "1.0.0"
            description = "TV-Flix desktop client"
            vendor = "TV-Flix"
        }
    }
}

val torrServerVersion = "MatriX.145"
val torrServerUrl =
    "https://github.com/YouROK/TorrServer/releases/download/$torrServerVersion/TorrServer-windows-amd64.exe"
val torrServerSha256 = "407532e5da6e7676ad274489b322d28f8f1ae7d2e12032e9d6acfadd9b945006"
val torrServerBinary = layout.buildDirectory.file("torrserver/TorrServer.exe")

val downloadTorrServer = tasks.register("downloadTorrServer") {
    group = "build"
    description = "Downloads and verifies the Windows TorrServer binary."
    outputs.file(torrServerBinary)
    outputs.upToDateWhen { false }

    doLast {
        val binary = torrServerBinary.get().asFile
        if (!binary.isFile) {
            binary.parentFile.mkdirs()
            val temporary = File(binary.parentFile, "${binary.name}.tmp")
            val connection = URI(torrServerUrl).toURL().openConnection().apply {
                connectTimeout = 30_000
                readTimeout = 300_000
            }
            connection.getInputStream().use { input ->
                temporary.outputStream().use { output -> input.copyTo(output) }
            }
            if (sha256(temporary) != torrServerSha256) {
                temporary.delete()
                throw GradleException("TorrServer checksum mismatch")
            }
            Files.move(temporary.toPath(), binary.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        if (sha256(binary) != torrServerSha256) {
            throw GradleException("Delete ${binary.absolutePath}: TorrServer checksum mismatch")
        }
    }
}

if (System.getProperty("os.name").lowercase(Locale.ROOT).contains("windows")) {
    tasks.processResources {
        dependsOn(downloadTorrServer)
        from(torrServerBinary) {
            into("native/$torrServerVersion")
        }
    }
}

fun sha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(1024 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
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
