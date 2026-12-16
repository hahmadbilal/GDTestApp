using System;
using System.IO;
using UnityEditor;
using UnityEditor.Android;
using UnityEditor.Build;
using UnityEditor.Build.Reporting;
using UnityEngine;

namespace GameDistrict.Promo.Editor
{
    /// <summary>Fails an iOS build early when the promoted-games list has more schemes than iOS allows.</summary>
    internal sealed class PromotedGamesPreBuild : IPreprocessBuildWithReport
    {
        public int callbackOrder => 0;

        public void OnPreprocessBuild(BuildReport report)
        {
            if (report.summary.platform != BuildTarget.iOS) return;
            PromotedGamesBuild.EnsureSchemeLimit(PromotedGamesBuild.IosSchemes(GDPromoSettings.Load()));
        }
    }

    /// <summary>Adds the promoted games to the Android &lt;queries&gt; of the generated unityLibrary manifest (Android 11+ package visibility).</summary>
    internal sealed class AndroidQueriesPostGenerate : IPostGenerateGradleAndroidProject
    {
        public int callbackOrder => 100;

        public void OnPostGenerateGradleAndroidProject(string unityLibraryPath)
        {
            var packages = PromotedGamesBuild.AndroidPackages(GDPromoSettings.Load());
            if (packages.Length == 0) return;

            var manifestPath = Path.Combine(unityLibraryPath, "src", "main", "AndroidManifest.xml");
            if (!File.Exists(manifestPath))
            {
                Debug.LogWarning("[GDPromo] " + manifestPath + " not found; promoted games were not added to <queries>");
                return;
            }

            try
            {
                File.WriteAllText(manifestPath, PromotedGamesBuild.AddAndroidQueries(File.ReadAllText(manifestPath), packages));
            }
            catch (Exception e)
            {
                throw new BuildFailedException("[GDPromo] could not add <queries> to " + manifestPath + ": " + e.Message);
            }
        }
    }
}
