Proof for: spike criterion 8 (first slice: package rule, FNV-1a variant pick)
Date: 2026-12-16 12:24   Commit/build: 080a23c926da76457fc9a6afd990d4c85feefaa4   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 080a23c926da && bash -c cd native && ./gradlew --no-daemon --rerun-tasks :domain:jvmTest :domain:iosSimulatorArm64Test :domain:assembleRelease :model:assembleRelease

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 15.5s |

## Output
```
To honour the JVM settings for this build a single-use Daemon process will be forked. For more on this, please refer to https://docs.gradle.org/8.14.3/userguide/gradle_daemon.html#sec:disabling_the_daemon in the Gradle documentation.
Daemon will be stopped at the end of the build 

> Configure project :domain
w: ⚠️ Deprecated Gradle Version
The used Gradle version (Gradle 8.14.3) is deprecated and will not be supported in future Kotlin Gradle Plugin releases.
The minimum supported Gradle version will become Gradle 8.14.4 in Kotlin 2.5.0.

This warning can be suppressed in 'gradle.properties':
    kotlin.suppressGradlePluginWarnings=DeprecatedGradleVersionWarning
Solution: Please update the Gradle version to at least Gradle 8.14.4.

w: ⚠️ Native task 'iosX64Test' is disabled
Task 'iosX64Test' for target 'ios_x64' cannot run on the current host (macos-aarch64).
Reason: architecture mismatch - target requires X64, current host is ARM64
Solution: To suppress this warning, add 'kotlin.native.ignoreDisabledTargets=true' to gradle.properties.

WARNING: We recommend using a newer Android Gradle plugin to use compile SDK version 37.0

This Android Gradle plugin (8.12.3) was tested up to compile SDK version 36.0.

You are strongly encouraged to update your project to use a newer
Android Gradle plugin that has been tested with compile SDK version 37.0.

If you are already using the latest version of the Android Gradle plugin,
you may need to wait until a newer version with support for compile SDK version 37.0 is available.

For more information refer to the compatibility table:
https://d.android.com/r/tools/api-level-support

To suppress this warning, add/update
    android.suppressUnsupportedCompileSdk=37.0
to this project's gradle.properties.

> Task :domain:kmpPartiallyResolvedDependenciesChecker
> Task :domain:checkKotlinGradlePluginConfigurationErrors SKIPPED
> Task :model:kmpPartiallyResolvedDependenciesChecker
> Task :model:checkKotlinGradlePluginConfigurationErrors SKIPPED
> Task :model:jvmProcessResources NO-SOURCE
> Task :model:processJvmMainResources SKIPPED
> Task :domain:jvmProcessResources NO-SOURCE
> Task :domain:processJvmMainResources SKIPPED
> Task :domain:jvmTestProcessResources NO-SOURCE
> Task :domain:processJvmTestResources SKIPPED
> Task :domain:downloadKotlinNativeDistribution
> Task :model:downloadKotlinNativeDistribution
> Task :model:compileKotlinIosSimulatorArm64
> Task :model:exportCrossCompilationMetadataForIosSimulatorArm64ApiElements
> Task :domain:compileKotlinIosSimulatorArm64
> Task :domain:iosSimulatorArm64ProcessResources NO-SOURCE
> Task :domain:iosSimulatorArm64MainKlibrary
> Task :model:compileKotlinJvm
> Task :domain:compileTestKotlinIosSimulatorArm64
> Task :model:compileJvmMainJava NO-SOURCE
> Task :model:jvmMainClasses
> Task :model:jvmJar
> Task :domain:computeLocalPackageDependencyInputFiles
> Task :domain:generateSyntheticLinkageSwiftPMImportProjectForCinteropsAndLdDump SKIPPED
> Task :domain:serializeSwiftPMDependenciesMetadataForLockFiles
> Task :model:serializeSwiftPMDependenciesMetadataForLockFiles
> Task :domain:generateUmbrellaPackageIdentifierBasedResolutionForDefault SKIPPED
> Task :domain:fetchUmbrellaPackageIdentifierForDefault SKIPPED
> Task :domain:syncPersistedPackageResolvedToSynthetic SKIPPED
> Task :domain:fetchSyntheticImportProjectPackages SKIPPED
> Task :domain:preBuild UP-TO-DATE
> Task :domain:preReleaseBuild UP-TO-DATE
> Task :domain:convertSyntheticImportProjectIntoDefFileIphonesimulator
> Task :domain:mergeReleaseJniLibFolders
> Task :domain:compileKotlinJvm

> Task :domain:linkDebugTestIosSimulatorArm64

> Task :domain:compileJvmMainJava NO-SOURCE
> Task :domain:jvmMainClasses
> Task :domain:jvmJar
> Task :domain:compileTestKotlinJvm
> Task :domain:iosSimulatorArm64Test
> Task :domain:compileJvmTestJava NO-SOURCE
> Task :domain:jvmTestClasses
> Task :domain:jvmTest
> Task :domain:mergeReleaseNativeLibs NO-SOURCE
> Task :domain:stripReleaseDebugSymbols NO-SOURCE
> Task :domain:generateReleaseResValues
> Task :domain:copyReleaseJniLibsProjectAndLocalJars
> Task :domain:extractDeepLinksForAarRelease
> Task :domain:generateReleaseResources
> Task :domain:packageReleaseResources
> Task :model:preBuild UP-TO-DATE
> Task :model:preReleaseBuild UP-TO-DATE
> Task :model:generateReleaseResValues
> Task :model:generateReleaseResources
> Task :model:packageReleaseResources
> Task :model:javaPreCompileRelease
> Task :domain:mergeReleaseShaders
> Task :domain:compileReleaseShaders NO-SOURCE
> Task :domain:generateReleaseAssets UP-TO-DATE
> Task :domain:releaseAssetsCopyForAGP NO-SOURCE
> Task :domain:mergeReleaseAssets
> Task :domain:javaPreCompileRelease
> Task :domain:prepareReleaseArtProfile
> Task :domain:prepareLintJarForPublish
> Task :domain:parseReleaseLocalResources
> Task :model:parseReleaseLocalResources
> Task :domain:writeReleaseAarMetadata
> Task :domain:mapReleaseSourceSetPaths
> Task :domain:mergeReleaseResources
> Task :model:generateReleaseRFile
> Task :domain:generateReleaseRFile
> Task :domain:processReleaseManifest
> Task :model:compileReleaseLibraryResources
> Task :model:mergeReleaseJniLibFolders
> Task :model:mergeReleaseNativeLibs NO-SOURCE
> Task :model:stripReleaseDebugSymbols NO-SOURCE
> Task :model:copyReleaseJniLibsProjectAndLocalJars
> Task :model:extractDeepLinksForAarRelease
> Task :model:mergeReleaseShaders
> Task :model:compileReleaseShaders NO-SOURCE
> Task :model:generateReleaseAssets UP-TO-DATE
> Task :model:releaseAssetsCopyForAGP NO-SOURCE
> Task :model:mergeReleaseAssets
> Task :model:prepareLintJarForPublish
> Task :model:prepareReleaseArtProfile
> Task :model:writeReleaseAarMetadata
> Task :model:mapReleaseSourceSetPaths
> Task :model:processReleaseManifest
> Task :model:mergeReleaseResources
> Task :model:verifyReleaseResources
> Task :domain:verifyReleaseResources
> Task :model:compileReleaseKotlinAndroid
> Task :model:compileReleaseJavaWithJavac NO-SOURCE
> Task :model:extractReleaseAnnotations
> Task :model:bundleLibCompileToJarRelease
> Task :model:mergeReleaseGeneratedProguardFiles
> Task :model:mergeReleaseConsumerProguardFiles
> Task :model:processReleaseJavaRes
> Task :model:mergeReleaseJavaResource
> Task :model:syncReleaseLibJars
> Task :model:bundleReleaseAar
> Task :model:assembleRelease
> Task :domain:compileReleaseKotlinAndroid
> Task :domain:extractReleaseAnnotations
> Task :domain:compileReleaseJavaWithJavac NO-SOURCE
> Task :domain:mergeReleaseGeneratedProguardFiles
> Task :domain:mergeReleaseConsumerProguardFiles
> Task :domain:processReleaseJavaRes
> Task :domain:mergeReleaseJavaResource
> Task :domain:syncReleaseLibJars
> Task :domain:bundleReleaseAar
> Task :domain:assembleRelease

[Incubating] Problems report is available at: file:///Users/gamedistrict/Documents/github/GDTestApp/native/build/reports/problems/problems-report.html

BUILD SUCCESSFUL in 15s
74 actionable tasks: 74 executed

Warning: SDK processing. This version only understands SDK XML versions up to 3 but an SDK XML file of version 4 was encountered. This can happen if you use versions of Android Studio and the command-line tools that were released at different times.
warning: could not open '/Users/gamedistrict/.konan/kotlin-native-prebuilt-macos-aarch64-2.4.0/klib/cache/ios_simulator_arm64-gSTATIC-system/stdlib-cache/bin/libstdlib-cache.a(libstdlib-cache.a.o)'
```
