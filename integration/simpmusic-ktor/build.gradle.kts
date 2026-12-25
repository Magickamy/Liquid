plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
}

kotlin {
    android {
        namespace = "com.maxrave.ktorext"
        compileSdk { version = release(37) { minorApiLevel = 2 } }
        minSdk = 24
    }
    sourceSets {
        commonMain.dependencies {
            api("io.ktor:ktor-client-core:3.6.2")
            implementation("io.ktor:ktor-client-encoding:3.6.2")
        }
        androidMain.dependencies {
            implementation("io.ktor:ktor-client-okhttp:3.6.2")
            implementation("org.brotli:dec:0.1.2")
        }
    }
}
