plugins { alias(libs.plugins.android.application) }

// Two flavors of the same Java app: "base" without the core, "withsdk" calling it the way Unity does.
// The difference in minified dex size is what the core adds to a game (kotlin-stdlib included,
// since a plain Unity game has no Kotlin of its own).
android {
    namespace = "com.gamedistrict.probe"
    compileSdk = 37
    defaultConfig { applicationId = "com.gamedistrict.probe"; minSdk = 25; targetSdk = 36; versionCode = 1; versionName = "1" }
    flavorDimensions += "core"
    productFlavors { create("base") { dimension = "core" }; create("withsdk") { dimension = "core" } }
    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "probe-rules.pro")
        }
        // Unity's default: release builds without minification. Measured too, since it is the worst case.
        create("unminified") { initWith(getByName("release")); isMinifyEnabled = false; matchingFallbacks += "release" }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_11; targetCompatibility = JavaVersion.VERSION_11 }
}

dependencies { "withsdkImplementation"(project(":sdk")) }
