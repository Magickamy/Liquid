plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
}

kotlin {
    android {
        namespace = "com.maxrave.common"
        compileSdk { version = release(37) { minorApiLevel = 2 } }
        minSdk = 24
    }
    sourceSets {
        commonMain {
            kotlin.srcDir(rootProject.file("third_party/SimpMusic/core/common/src/commonMain/kotlin"))
            kotlin.include("**/Config.kt", "**/Logger.kt")
            dependencies {
                implementation("co.touchlab:kermit:2.2.1")
                implementation("co.touchlab:kermit-io:2.2.1")
                implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")
            }
        }
    }
}
