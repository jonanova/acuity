plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.ksp) apply false
}

// The packages carry the version that the apps show.
val appInfo = file("core-training/src/main/kotlin/com/upmixtrainer/training/AppInfo.kt")
extra["appVersion"] = Regex("""const val VERSION = "(\d+\.\d+\.\d+)"""").find(appInfo.readText())
    ?.groupValues?.get(1)
    ?: error("No version like 1.2.3 found in $appInfo")
