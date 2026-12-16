using System.IO;
using System.Text.RegularExpressions;
using UnityEditor.Android;
using UnityEngine;

namespace GameDistrict.Promo.Editor
{
    /// <summary>
    /// Spike: when the KMP core AAR is in the build, adds kotlin-stdlib as a Maven dependency of
    /// unityLibrary. A bundled jar clashes with the copy Unity 6 already pulls in through androidx.core;
    /// a Gradle dependency lets Gradle pick one version. EDM4U replaces this in the real package (ADR-0007).
    /// </summary>
    internal sealed class KmpGradleDependency : IPostGenerateGradleAndroidProject
    {
        internal const string KotlinStdlib = "org.jetbrains.kotlin:kotlin-stdlib:2.2.21";

        public int callbackOrder => 0;

        public void OnPostGenerateGradleAndroidProject(string unityLibraryPath)
        {
            if (!File.Exists(Path.Combine(unityLibraryPath, "libs", "gdpromo-core.aar"))) return;
            var gradleFile = Path.Combine(unityLibraryPath, "build.gradle");
            if (!File.Exists(gradleFile)) return;
            var text = File.ReadAllText(gradleFile);
            if (text.Contains("org.jetbrains.kotlin:kotlin-stdlib:")) return;
            var updated = AddDependency(text, KotlinStdlib);
            if (updated == text)
            {
                Debug.LogWarning("[GDPromo] could not add " + KotlinStdlib + " to " + gradleFile);
                return;
            }
            File.WriteAllText(gradleFile, updated);
            Debug.Log("[GDPromo] added " + KotlinStdlib + " for the KMP core");
        }

        internal static string AddDependency(string gradle, string coordinate)
        {
            var block = new Regex(@"^dependencies\s*\{[^\n]*\n", RegexOptions.Multiline);
            return block.Replace(gradle, m => m.Value + "    implementation '" + coordinate + "'\n", 1);
        }
    }
}
