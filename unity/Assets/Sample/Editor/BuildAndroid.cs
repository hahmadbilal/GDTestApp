using System.IO;
using UnityEditor;
using UnityEditor.Build.Reporting;
using UnityEngine;

namespace GameDistrict.Promo.Sample.Editor
{
    public static class BuildAndroid
    {
        public const string OutputPath = "Builds/GDPromoSample.apk";

        // Command line: Unity -batchmode -quit -projectPath unity -buildTarget Android
        //   -executeMethod GameDistrict.Promo.Sample.Editor.BuildAndroid.Build
        [MenuItem("GDPromo/Build Sample APK")]
        public static void Build()
        {
            SampleProjectSetup.Apply();
            EditorUserBuildSettings.buildAppBundle = false;
            Directory.CreateDirectory(Path.GetDirectoryName(OutputPath));

            var report = BuildPipeline.BuildPlayer(new BuildPlayerOptions
            {
                scenes = new[] { SampleProjectSetup.ScenePath },
                locationPathName = OutputPath,
                target = BuildTarget.Android,
                options = BuildOptions.None
            });

            var ok = report.summary.result == BuildResult.Succeeded;
            Debug.Log("[GDPromo] build " + report.summary.result + ": " + Path.GetFullPath(OutputPath));
            if (Application.isBatchMode) EditorApplication.Exit(ok ? 0 : 1);
        }
    }
}
