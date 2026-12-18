pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
    }
}

rootProject.name = "UpmixTrainer"

// Pure-JVM modules. These build and test without an Android SDK, which keeps the
// DSP and training logic verifiable in CI and on developer machines without Studio.
include(":core-dsp")
include(":core-training")
include(":core-media")

// The Windows/macOS/Linux harness. It reuses the core modules unchanged, so the
// DSP and training behaviour tested here is the same code that ships on Android.
include(":desktop")

// The Android application module can only be configured when an Android SDK is
// present. Including it unconditionally would break `gradle :core-dsp:test` on a
// machine that only has a JDK, so we gate it on the SDK location.
val androidSdkAvailable: Boolean = run {
    val fromEnv = System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
    val localProps = file("local.properties")
    val fromProps = if (localProps.exists()) {
        java.util.Properties().apply { localProps.inputStream().use { load(it) } }
            .getProperty("sdk.dir")
    } else {
        null
    }
    val dir = fromProps ?: fromEnv
    dir != null && file(dir).isDirectory
}

if (androidSdkAvailable) {
    include(":app")
} else {
    logger.lifecycle(
        "Android SDK not found: skipping :app. Set sdk.dir in local.properties or ANDROID_HOME " +
            "to build the Android application module."
    )
}
