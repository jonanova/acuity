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

// When the process of the tests ends early without an error, Gradle calls the
// run successful, and keeps it for the next time. Only the tests that were under
// way tell: they count as skipped. So no test here may skip itself.
subprojects {
    tasks.withType<Test>().configureEach {
        val module = project.name
        afterSuite(KotlinClosure2({ suite: TestDescriptor, result: TestResult ->
            if (suite.parent == null && result.skippedTestCount > 0) {
                throw GradleException("$module: ${result.skippedTestCount} tests did not run to their end")
            }
        }))
    }
}
