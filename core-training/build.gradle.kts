plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":core-dsp"))
    api(project(":core-media"))
    api(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
}

tasks.test {
    useJUnit()
    // Read by ReleaseHistoryTest. Without this, a change to it alone would not
    // run the tests again.
    inputs.file(rootProject.file("CHANGELOG.md"))
    testLogging {
        events("passed", "skipped", "failed")
    }
}
