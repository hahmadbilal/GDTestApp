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

        private static void Build(BuildTarget target, string path, bool exit, out bool ok)
        {
            SampleProjectSetup.Apply();
            EditorUserBuildSettings.buildAppBundle = false;
            Directory.CreateDirectory(Path.GetDirectoryName(Path.GetFullPath(path)));
            var report = BuildPipeline.BuildPlayer(new BuildPlayerOptions
            {
                scenes = new[] { SampleProjectSetup.ScenePath },
                locationPathName = path,
                target = target,
                extraScriptingDefines = Defines,
                options = BuildOptions.None
            });
            ok = report.summary.result == BuildResult.Succeeded;
            Debug.Log("[GDPromo] KMP spike build " + target + " " + report.summary.result + " " + report.summary.totalSize + " bytes: " + Path.GetFullPath(path));
            if (exit && Application.isBatchMode) EditorApplication.Exit(ok ? 0 : 1);
        }
    }
}
