// Top-level build file. Plugins resolve once here; the app module applies them.
// AGP 9 has built-in Kotlin, so org.jetbrains.kotlin.android is intentionally absent.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
