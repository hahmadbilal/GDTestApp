import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
}

kotlin {
    jvm()
    androidTarget { compilerOptions { jvmTarget.set(JvmTarget.JVM_11) } }
    // Only :sdk is exported to iOS; its public API uses primitives and strings so no other module leaks into the header.
    val xcf = XCFramework("GDPromoCore")
    listOf(iosArm64(), iosSimulatorArm64(), iosX64()).forEach { target ->
        target.binaries.framework {
            baseName = "GDPromoCore"
            isStatic = true
            binaryOption("bundleId", "com.gamedistrict.promo.core")
            binaryOption("smallBinary", "true") // size tactic, measured in spike criterion 1
            // Spike criterion 4: Unity 2022.3 builds for iOS 12.0; Kotlin's default minimum is newer.
            freeCompilerArgs += "-Xoverride-konan-properties=osVersionMin.ios_arm64=12.0;osVersionMin.ios_x64=12.0;osVersionMin.ios_simulator_arm64=14.0"
            xcf.add(this)
        }
    }
    sourceSets {
        commonMain.dependencies {
            implementation(project(":model")); implementation(project(":domain")); implementation(project(":data"))
        }
        commonTest.dependencies { implementation(kotlin("test")) }
        all { languageSettings { optIn("kotlin.uuid.ExperimentalUuidApi"); optIn("kotlin.experimental.ExperimentalObjCName") } }
    }
}

android {
    namespace = "com.gamedistrict.promo.core" // the C# backend's gdpromo.aar owns com.gamedistrict.promo
    compileSdk = 37
    defaultConfig { minSdk = 25; consumerProguardFiles("consumer-rules.pro") }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
