plugins { alias(libs.plugins.android.application) }

// Spike criterion 11: a minimal native Android app (no Unity) that drives load -> show -> close through
// the :sdk API and renders the promo in its own full-screen container.
android {
    namespace = "com.gamedistrict.host"
    compileSdk = 37
    defaultConfig { applicationId = "com.gamedistrict.host"; minSdk = 25; targetSdk = 36; versionCode = 1; versionName = "1" }
    buildTypes {
        // Release with R8, so a forced crash can also be retraced with the mapping (criterion 10).
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_11; targetCompatibility = JavaVersion.VERSION_11 }
}

dependencies { implementation(project(":sdk")) }
