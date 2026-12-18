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

compose.desktop {
    application {
        mainClass = "com.upmixtrainer.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "Acuity"
            packageVersion = "1.0.0"
            description = "Critical listening trainer"
            vendor = "Valentin Schmidtke"

            // Deliberately outside the build directory. Packaging into build/
            // means `gradle clean` deletes the application, so the executable
            // path changes under any shortcut, pinned taskbar entry or open
            // Explorer window. Keeping it in dist/ makes the path stable for
            // the whole life of the checkout.
            outputBaseDir.set(rootProject.layout.projectDirectory.dir("dist"))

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
    val appDir = rootProject.layout.projectDirectory
        .dir("dist/main/app/Acuity")
        .asFile
    doLast {
        logger.lifecycle("Application: ${appDir.resolve("Acuity.exe")}")
    }
}

tasks.matching { it.name == "createDistributable" }.configureEach {
    finalizedBy(reportDistributionPath)
}

tasks.test {
    useJUnit()
    testLogging {
        events("passed", "skipped", "failed")
    }
}



