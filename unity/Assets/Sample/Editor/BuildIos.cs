using System.IO;
using UnityEditor;
using UnityEditor.Build.Reporting;
using UnityEngine;

namespace GameDistrict.Promo.Sample.Editor
{
    public static class BuildIos
    {
        public const string OutputPath = "Builds/iOS";

        // Command line: Unity -batchmode -quit -projectPath unity -buildTarget iOS
        //   -executeMethod GameDistrict.Promo.Sample.Editor.BuildIos.BuildSimulator
        [MenuItem("GDPromo/Build Sample Xcode Project (Simulator)")]
        public static void BuildSimulator() => Build(iOSSdkVersion.SimulatorSDK);

        [MenuItem("GDPromo/Build Sample Xcode Project (Device)")]
        public static void BuildDevice() => Build(iOSSdkVersion.DeviceSDK);

        private static void Build(iOSSdkVersion sdk)
        {
            SampleProjectSetup.Apply();
            PlayerSettings.iOS.sdkVersion = sdk;
            Directory.CreateDirectory(OutputPath);

            var report = BuildPipeline.BuildPlayer(new BuildPlayerOptions
            {
                scenes = new[] { SampleProjectSetup.ScenePath },
                locationPathName = OutputPath,
                target = BuildTarget.iOS,
                options = BuildOptions.None
            });

            var ok = report.summary.result == BuildResult.Succeeded;
            Debug.Log("[GDPromo] build " + report.summary.result + ": " + Path.GetFullPath(OutputPath));
            if (Application.isBatchMode) EditorApplication.Exit(ok ? 0 : 1);
        }
    }
}
