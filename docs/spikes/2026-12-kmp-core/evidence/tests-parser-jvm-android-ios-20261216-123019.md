Proof for: spike criterion 8 (parser + sanitizer slice: ports of TC-EM-01..12, TC-EM-08, TC-EM-10 + JSON reader cases)
Date: 2026-12-16 12:30   Commit/build: 122e562ef87ecdbd47d5612e4ede2a820ba7f595   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 122e562ef87e && bash -c cd native && ./gradlew --no-daemon --rerun-tasks :domain:jvmTest :data:jvmTest :domain:testDebugUnitTest :data:testDebugUnitTest :domain:iosSimulatorArm64Test :data:iosSimulatorArm64Test && for d in domain data; do for t in jvmTest testDebugUnitTest iosSimulatorArm64Test; do echo "$d/$t: $(cat $d/build/test-results/$t/*.xml | grep -o 'tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' | tr '\n' ' ')"; done; done

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 17.1s |

## Output
```
To honour the JVM settings for this build a single-use Daemon process will be forked. For more on this, please refer to https://docs.gradle.org/8.14.3/userguide/gradle_daemon.html#sec:disabling_the_daemon in the Gradle documentation.
Daemon will be stopped at the end of the build 

> Configure project :data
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
> Task :data:kmpPartiallyResolvedDependenciesChecker
> Task :data:checkKotlinGradlePluginConfigurationErrors SKIPPED
> Task :data:jvmProcessResources NO-SOURCE
> Task :data:processJvmMainResources SKIPPED
> Task :data:jvmTestProcessResources NO-SOURCE
> Task :data:processJvmTestResources SKIPPED
> Task :domain:preBuild UP-TO-DATE
> Task :domain:preDebugBuild UP-TO-DATE
> Task :domain:generateDebugResValues
> Task :domain:generateDebugResources
> Task :domain:packageDebugResources
> Task :model:preBuild UP-TO-DATE
> Task :model:preDebugBuild UP-TO-DATE
> Task :model:generateDebugResValues
> Task :model:generateDebugResources
> Task :model:packageDebugResources
> Task :domain:preDebugUnitTestBuild UP-TO-DATE
> Task :model:javaPreCompileDebug
> Task :domain:javaPreCompileDebug
> Task :data:preBuild UP-TO-DATE
> Task :data:preDebugBuild UP-TO-DATE
> Task :domain:javaPreCompileDebugUnitTest
> Task :domain:parseDebugLocalResources
> Task :model:parseDebugLocalResources
> Task :data:generateDebugResValues
> Task :data:generateDebugResources
> Task :data:packageDebugResources
> Task :data:preDebugUnitTestBuild UP-TO-DATE
> Task :model:generateDebugRFile
> Task :domain:generateDebugRFile
> Task :data:javaPreCompileDebug
> Task :data:parseDebugLocalResources
> Task :domain:generateDebugUnitTestStubRFile
> Task :data:javaPreCompileDebugUnitTest
> Task :data:generateDebugRFile
> Task :domain:downloadKotlinNativeDistribution
> Task :data:generateDebugUnitTestStubRFile
> Task :model:downloadKotlinNativeDistribution
> Task :model:compileKotlinIosSimulatorArm64
> Task :model:exportCrossCompilationMetadataForIosSimulatorArm64ApiElements
> Task :domain:compileKotlinIosSimulatorArm64
> Task :domain:iosSimulatorArm64ProcessResources NO-SOURCE
> Task :domain:iosSimulatorArm64MainKlibrary
> Task :model:compileKotlinJvm
> Task :model:compileDebugKotlinAndroid
> Task :domain:compileTestKotlinIosSimulatorArm64
> Task :model:compileJvmMainJava NO-SOURCE
> Task :model:jvmMainClasses
> Task :model:jvmJar
> Task :model:compileDebugJavaWithJavac NO-SOURCE
> Task :model:processDebugJavaRes
> Task :domain:computeLocalPackageDependencyInputFiles
> Task :model:bundleLibRuntimeToJarDebug
> Task :domain:generateSyntheticLinkageSwiftPMImportProjectForCinteropsAndLdDump SKIPPED
> Task :model:bundleLibCompileToJarDebug
> Task :data:serializeSwiftPMDependenciesMetadataForLockFiles
> Task :domain:serializeSwiftPMDependenciesMetadataForLockFiles
> Task :model:serializeSwiftPMDependenciesMetadataForLockFiles
> Task :data:generateUmbrellaPackageIdentifierBasedResolutionForDefault SKIPPED
> Task :data:fetchUmbrellaPackageIdentifierForDefault SKIPPED
> Task :domain:syncPersistedPackageResolvedToSynthetic SKIPPED
> Task :domain:fetchSyntheticImportProjectPackages SKIPPED
> Task :data:downloadKotlinNativeDistribution
> Task :domain:convertSyntheticImportProjectIntoDefFileIphonesimulator
> Task :domain:exportCrossCompilationMetadataForIosSimulatorArm64ApiElements
> Task :domain:compileKotlinJvm
> Task :domain:compileDebugKotlinAndroid

> Task :domain:linkDebugTestIosSimulatorArm64

> Task :domain:compileJvmMainJava NO-SOURCE
> Task :domain:jvmMainClasses
> Task :domain:jvmJar
> Task :domain:compileDebugJavaWithJavac NO-SOURCE
> Task :domain:bundleLibRuntimeToJarDebug
> Task :domain:bundleLibCompileToJarDebug
> Task :domain:processDebugJavaRes
> Task :domain:compileTestKotlinJvm
> Task :domain:compileDebugUnitTestKotlinAndroid
> Task :data:compileKotlinJvm
> Task :data:compileDebugKotlinAndroid
> Task :domain:iosSimulatorArm64Test
> Task :domain:compileJvmTestJava NO-SOURCE
> Task :domain:jvmTestClasses
> Task :domain:jvmTest
> Task :data:compileJvmMainJava NO-SOURCE
> Task :data:jvmMainClasses
> Task :data:jvmJar
> Task :domain:compileDebugUnitTestJavaWithJavac NO-SOURCE
> Task :domain:processDebugUnitTestJavaRes
> Task :data:compileTestKotlinJvm
> Task :domain:testDebugUnitTest
> Task :data:compileJvmTestJava NO-SOURCE
> Task :data:jvmTestClasses
> Task :data:jvmTest
> Task :data:compileDebugJavaWithJavac NO-SOURCE
> Task :data:bundleLibRuntimeToJarDebug
> Task :data:bundleLibCompileToJarDebug
> Task :data:processDebugJavaRes
> Task :data:compileDebugUnitTestKotlinAndroid
> Task :data:compileKotlinIosSimulatorArm64
> Task :data:compileDebugUnitTestJavaWithJavac NO-SOURCE
> Task :data:processDebugUnitTestJavaRes
> Task :data:testDebugUnitTest
> Task :data:iosSimulatorArm64ProcessResources NO-SOURCE
> Task :data:iosSimulatorArm64MainKlibrary
> Task :data:compileTestKotlinIosSimulatorArm64
> Task :data:computeLocalPackageDependencyInputFiles
> Task :data:generateSyntheticLinkageSwiftPMImportProjectForCinteropsAndLdDump SKIPPED
> Task :data:syncPersistedPackageResolvedToSynthetic SKIPPED
> Task :data:fetchSyntheticImportProjectPackages SKIPPED
> Task :data:convertSyntheticImportProjectIntoDefFileIphonesimulator

> Task :data:linkDebugTestIosSimulatorArm64

> Task :data:iosSimulatorArm64Test

[Incubating] Problems report is available at: file:///Users/gamedistrict/Documents/github/GDTestApp/native/build/reports/problems/problems-report.html

BUILD SUCCESSFUL in 16s
74 actionable tasks: 74 executed
domain/jvmTest: tests="2" skipped="0" failures="0" errors="0" tests="3" skipped="0" failures="0" errors="0" 
domain/testDebugUnitTest: tests="2" skipped="0" failures="0" errors="0" tests="3" skipped="0" failures="0" errors="0" 
domain/iosSimulatorArm64Test: tests="2" skipped="0" failures="0" errors="0" tests="3" skipped="0" failures="0" errors="0" 
data/jvmTest: tests="8" skipped="0" failures="0" errors="0" tests="13" skipped="0" failures="0" errors="0" 
data/testDebugUnitTest: tests="8" skipped="0" failures="0" errors="0" tests="13" skipped="0" failures="0" errors="0" 
data/iosSimulatorArm64Test: tests="8" skipped="0" failures="0" errors="0" tests="13" skipped="0" failures="0" errors="0" 

Warning: SDK processing. This version only understands SDK XML versions up to 3 but an SDK XML file of version 4 was encountered. This can happen if you use versions of Android Studio and the command-line tools that were released at different times.
warning: could not open '/Users/gamedistrict/.konan/kotlin-native-prebuilt-macos-aarch64-2.4.0/klib/cache/ios_simulator_arm64-gSTATIC-system/stdlib-cache/bin/libstdlib-cache.a(libstdlib-cache.a.o)'
warning: could not open '/Users/gamedistrict/.konan/kotlin-native-prebuilt-macos-aarch64-2.4.0/klib/cache/ios_simulator_arm64-gSTATIC-system/stdlib-cache/bin/libstdlib-cache.a(libstdlib-cache.a.o)'
```
