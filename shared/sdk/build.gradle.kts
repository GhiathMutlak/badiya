import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.skie)
}

kotlin {
    android {
        namespace = "com.perfecta.badiya.sdk"
        compileSdk = 37
        minSdk = 26
        withHostTest {}
    }
    jvm()

    val xcf = XCFramework("BadiyaKit")
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework {
            baseName = "BadiyaKit"
            isStatic = true
            export(project(":shared:domain"))
            xcf.add(this)
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":shared:domain"))
            api(project(":shared:data"))
            api(libs.koin.core)
            implementation(libs.okio)
            implementation(libs.ktor.client.core)
            implementation(libs.settings)
        }
        androidMain.dependencies {
            implementation(libs.koin.android)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
