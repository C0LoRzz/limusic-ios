import com.android.build.gradle.internal.tasks.CompileArtProfileTask

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.android.lint)
}

kotlin {
    android {
        namespace = "com.simohypers.limusic.listenbrainz"
        compileSdk = 37
        minSdk = 26
        withHostTest {}
    }

    iosArm64()
    if (providers.gradleProperty("iosIntelSimulator").orNull == "true") {
        iosX64 {
            providers.gradleProperty("iosTestDeviceId").orNull?.let { testRuns["test"].deviceId = it }
        }
    } else iosSimulatorArm64()

    sourceSets {
        commonMain {
            dependencies {
                implementation(libs.kotlin.stdlib)
                implementation(projects.common)
                implementation(projects.ktorExt)
                implementation(libs.ktor.client.core)
                implementation(libs.kotlinx.serialization.json)
            }
        }

        commonTest {
            dependencies {
                implementation(libs.kotlin.test)
            }
        }
    }
}

tasks.withType<CompileArtProfileTask> {
    enabled = false
}
