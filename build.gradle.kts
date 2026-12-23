// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.firebase.crashlytics) apply false
    // AGP 9 compiles Kotlin with the Kotlin Gradle plugin on this classpath; without it, AGP's own
    // 2.2.10 is used, which can't read libraries built with newer Kotlin (Firebase BoM 35 needs 2.4)
    alias(libs.plugins.kotlin.android) apply false
}
