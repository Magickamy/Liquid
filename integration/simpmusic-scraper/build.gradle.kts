plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    android {
        namespace = "com.maxrave.kotlinytmusicscraper"
        compileSdk { version = release(37) { minorApiLevel = 2 } }
        // Keep Liquid's API 24 support; the scraper itself does not require raising the app floor.
        minSdk = 24
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(rootProject.file("third_party/SimpMusic/core/service/kotlinYtmusicScraper/src/commonMain/kotlin"))
            kotlin.srcDir(rootProject.file("integration/simpmusic-domain/src/commonMain/kotlin"))
            kotlin.srcDir(rootProject.file("integration/simpmusic-ktor/src/commonMain/kotlin"))
            dependencies {
                api(project(":simpmusic-common"))
                api(project(":simpmusic-domain"))
                api(project(":simpmusic-ktor"))
                implementation("com.squareup.okio:okio:3.18.2")
                implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")
                implementation("com.eygraber:uri-kmp:0.0.21")
                implementation("io.ktor:ktor-client-encoding:3.6.2")
                implementation("io.ktor:ktor-client-content-negotiation:3.6.2")
                implementation("io.ktor:ktor-serialization-kotlinx-json:3.6.2")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
                implementation("io.ktor:ktor-client-logging:3.6.2")
                implementation("io.ktor:ktor-serialization-kotlinx-xml:3.6.2")
                implementation("io.ktor:ktor-serialization-kotlinx-protobuf:3.6.2")
                implementation("com.mohamedrejeb.ksoup:ksoup-html:0.6.0")
                implementation("com.mohamedrejeb.ksoup:ksoup-entities:0.6.0")
                implementation("io.github.dokar3:quickjs-kt:1.1.3")
            }
        }

        androidMain {
            kotlin.srcDir(rootProject.file("third_party/SimpMusic/core/service/kotlinYtmusicScraper/src/androidMain/kotlin"))
            kotlin.srcDir(rootProject.file("integration/simpmusic-ktor/src/androidMain/kotlin"))
            dependencies {
                implementation("org.jetbrains.kotlin:kotlin-reflect:2.5.0")
                implementation("io.github.maxrave-dev:ffmpeg-kit-audio:6.0.1")
                implementation("com.google.code.gson:gson:2.15.0")
                implementation("com.github.maxrave-dev:PipePipeExtractor:78e6f0d162")
                implementation("com.github.maxrave-dev:BravePipeExtractor:405cae1209") {
                    // PipePipe uses the full protobuf runtime. The full runtime also contains
                    // GeneratedMessageLite, so keep one implementation instead of shipping both
                    // protobuf-java and protobuf-javalite (which duplicate every package class).
                    exclude(group = "com.google.protobuf", module = "protobuf-javalite")
                }
                implementation("com.google.protobuf:protobuf-java:4.36.2")
                implementation("com.squareup.okhttp3:okhttp:5.5.1")
                implementation("io.ktor:ktor-client-okhttp:3.6.2")
                implementation("org.brotli:dec:0.1.2")
            }
        }
    }
}
