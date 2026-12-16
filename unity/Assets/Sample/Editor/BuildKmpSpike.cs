using System.IO;
using UnityEditor;
using UnityEditor.Build.Reporting;
using UnityEngine;

namespace GameDistrict.Promo.Sample.Editor
{
    /// <summary>
    /// Spike criteria 5 and 6: builds the sample with the GDPROMO_KMP define, passed per build so
    /// ProjectSettings stay unchanged. Stage the binaries first: native/tools/unity/stage_kmp.sh.
    /// Command line: Unity -batchmode -quit -projectPath unity -buildTarget Android
    ///   -executeMethod GameDistrict.Promo.Sample.Editor.BuildKmpSpike.Android
    /// </summary>
    public static class BuildKmpSpike
    {
        private static readonly string[] Defines = { "GDPROMO_KMP" };

        [MenuItem("GDPromo/Spike/Build KMP Sample APK")]
        public static void Android() => Build(BuildTarget.Android, "Builds/kmp/GDPromoSampleKmp.apk", exit: true, out _);

        [MenuItem("GDPromo/Spike/Build KMP Sample Xcode Project (Simulator)")]
        public static void IosSimulator() => BuildIos(iOSSdkVersion.SimulatorSDK, "Builds/kmp/iOS-sim");

        [MenuItem("GDPromo/Spike/Build KMP Sample Xcode Project (Device)")]
        public static void IosDevice() => BuildIos(iOSSdkVersion.DeviceSDK, "Builds/kmp/iOS-device");

        /// <summary>
        /// Spike criterion 2: one APK of the size matrix. Arguments: -gdpKmp 0|1 -gdpMinify 0|1 -gdpOut path.
        /// Minify is a saved player setting, so it is put back after the build.
        /// </summary>
        public static void AndroidSize()
        {
            var kmp = Arg("-gdpKmp") == "1";
            var minify = Arg("-gdpMinify") == "1";
            var path = Arg("-gdpOut") ?? "Builds/size/sample.apk";
            var previous = PlayerSettings.Android.minifyRelease;
            PlayerSettings.Android.minifyRelease = minify;
            var ok = false;
            try
            {
                Build(BuildTarget.Android, path, exit: false, out ok, kmp ? Defines : new string[0]);
                Debug.Log("[GDPromo] size build kmp=" + kmp + " minify=" + minify + " ok=" + ok);
            }
            finally
            {
                PlayerSettings.Android.minifyRelease = previous;
                AssetDatabase.SaveAssets();
            }
            if (Application.isBatchMode) EditorApplication.Exit(ok ? 0 : 1);
        }

        /// <summary>
        /// Spike criterion 1: Xcode project for the device (arm64) with or without the KMP backend.
        /// Arguments: -gdpKmp 0|1 -gdpOut path. The SDK setting is put back after the build.
        /// </summary>
        public static void IosSize()
        {
            var kmp = Arg("-gdpKmp") == "1";
            var path = Arg("-gdpOut") ?? "Builds/size/ios";
            var previous = PlayerSettings.iOS.sdkVersion;
            PlayerSettings.iOS.sdkVersion = iOSSdkVersion.DeviceSDK;
            var ok = false;
            try
            {
                Build(BuildTarget.iOS, path, exit: false, out ok, kmp ? Defines : new string[0]);
                Debug.Log("[GDPromo] size build ios kmp=" + kmp + " ok=" + ok);
            }
            finally
            {
                PlayerSettings.iOS.sdkVersion = previous;
                AssetDatabase.SaveAssets();
            }
            if (Application.isBatchMode) EditorApplication.Exit(ok ? 0 : 1);
        }

        private static string Arg(string name)
        {
            var args = System.Environment.GetCommandLineArgs();
            var i = System.Array.IndexOf(args, name);
            return i >= 0 && i + 1 < args.Length ? args[i + 1] : null;
        }

        // The SDK choice is a saved player setting; put it back so a spike build leaves ProjectSettings unchanged.
        private static void BuildIos(iOSSdkVersion sdk, string path)
        {
            var previous = PlayerSettings.iOS.sdkVersion;
            PlayerSettings.iOS.sdkVersion = sdk;
            try { Build(BuildTarget.iOS, path, exit: false, out var ok); Finish(ok, previous); }
            catch { PlayerSettings.iOS.sdkVersion = previous; throw; }
        }

        private static void Finish(bool ok, iOSSdkVersion previous)
        {
            PlayerSettings.iOS.sdkVersion = previous;
            AssetDatabase.SaveAssets();
            if (Application.isBatchMode) EditorApplication.Exit(ok ? 0 : 1);
        }

        private static void Build(BuildTarget target, string path, bool exit, out bool ok, string[] defines = null)
        {
            SampleProjectSetup.Apply();
            EditorUserBuildSettings.buildAppBundle = false;
            Directory.CreateDirectory(Path.GetDirectoryName(Path.GetFullPath(path)));
            var report = BuildPipeline.BuildPlayer(new BuildPlayerOptions
            {
                scenes = new[] { SampleProjectSetup.ScenePath },
                locationPathName = path,
                target = target,
                extraScriptingDefines = defines ?? Defines,
                options = BuildOptions.None
            });
            ok = report.summary.result == BuildResult.Succeeded;
            Debug.Log("[GDPromo] KMP spike build " + target + " " + report.summary.result + " " + report.summary.totalSize + " bytes: " + Path.GetFullPath(path));
            if (exit && Application.isBatchMode) EditorApplication.Exit(ok ? 0 : 1);
        }
    }
}
