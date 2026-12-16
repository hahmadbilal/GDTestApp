import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.application) apply false
}

// Build with Kotlin 2.4 but emit Kotlin 2.2 metadata and depend on a 2.2 stdlib: the D8/R8 in
// build-tools 36 (and the older ones Unity bundles) read Kotlin metadata only up to 2.2.
subprojects {
    plugins.withId("org.jetbrains.kotlin.multiplatform") {
        extensions.configure<KotlinMultiplatformExtension> {
            coreLibrariesVersion = libs.versions.kotlinLibraries.get()
            compilerOptions {
                languageVersion.set(KotlinVersion.KOTLIN_2_2)
                apiVersion.set(KotlinVersion.KOTLIN_2_2)
            }
        }
    }
}
