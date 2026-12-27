import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core-dsp"))
    implementation(project(":core-training"))
    implementation(project(":core-media"))

    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(libs.kotlinx.coroutines.swing)

    // Service providers that teach javax.sound.sampled to read compressed
    // formats. Without these the desktop harness could only open WAV/AIFF,
    // which is not how anyone's music library is stored.
    runtimeOnly(libs.mp3spi)
    runtimeOnly(libs.vorbisspi)
    runtimeOnly(libs.jflac)

    testImplementation(libs.junit)
}

// The screens of the Android app need nothing of a phone but what
// `src/test/kotlin/androidx` stands in for. So they are drawn and tested here too.
kotlin.sourceSets.test {
    kotlin.srcDir(rootProject.file("app/src/main/kotlin"))
    kotlin.exclude("**/MainActivity.kt", "**/DeviceAudioEngine.kt", "**/AudioFileDecoder.kt", "**/LocalFileProvider.kt")
}

val osName: String = System.getProperty("os.name")
val isMacOs = osName.startsWith("Mac")

// Packaging deletes everything in its output folder first. macOS gets a folder
// of its own, so that a Mac build never wipes a Windows build kept in dist/.
val packageDir = if (isMacOs) "dist/macos" else "dist"

compose.desktop {
    application {
        mainClass = "com.upmixtrainer.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi, TargetFormat.Dmg)
            packageName = "Acuity"
            packageVersion = rootProject.extra["appVersion"] as String
            description = "Critical listening trainer"
            vendor = "Valentin Schmidtke"

            // Deliberately outside the build directory. Packaging into build/
            // means `gradle clean` deletes the application, so the executable
            // path changes under any shortcut, pinned taskbar entry or open
            // Explorer window. Keeping it in dist/ makes the path stable for
            // the whole life of the checkout.
            outputBaseDir.set(rootProject.layout.projectDirectory.dir(packageDir))

            windows {
                // Multi-resolution icon, generated into resources so the window,
                // the taskbar and the installer all use the same mark.
                iconFile.set(project.file("src/main/resources/icons/Acuity.ico"))
                menu = true
                shortcut = true
                // A stable UUID keeps upgrades replacing the install rather
                // than stacking up beside it.
                upgradeUuid = "8E3A1C52-0B6E-4F2D-9A17-4C0D5E6F7A81"
            }

            // No signing identity: the app carries only the automatic local
            // signature, so macOS warns about copies it marks as downloaded.
            macOS {
                iconFile.set(project.file("src/main/resources/icons/Acuity.icns"))
                bundleID = "com.upmixtrainer.acuity"
                dockName = "Acuity"
                appCategory = "public.app-category.music"
            }
        }
    }
}

/**
 * Prints where the packaged application ended up.
 *
 * The path is fixed, but it is worth stating after a build so nobody has to go
 * looking for it.
 */
val reportDistributionPath by tasks.registering {
    val launcher = when {
        isMacOs -> "Acuity.app"
        osName.startsWith("Windows") -> "Acuity/Acuity.exe"
        else -> "Acuity/bin/Acuity"
    }
    val application = rootProject.layout.projectDirectory
        .dir("$packageDir/main/app")
        .file(launcher)
        .asFile
    doLast {
        logger.lifecycle("Application: $application")
    }
}

tasks.matching { it.name == "createDistributable" }.configureEach {
    finalizedBy(reportDistributionPath)
}

tasks.test {
    useJUnit()
    // Without this every test process is an app in the Dock of a Mac, and a
    // "Quit" there ends it in the middle of its tests.
    systemProperty("java.awt.headless", "true")
    maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 3)
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}



