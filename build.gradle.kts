// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.5.0" apply false
    id("com.android.kotlin.multiplatform.library") version "9.5.3" apply false
}
