#if UNITY_IOS
using System.IO;
using UnityEditor;
using UnityEditor.Callbacks;
using UnityEditor.iOS.Xcode;
using UnityEngine;
using GameDistrict.Promo.Platform;

namespace GameDistrict.Promo.Editor
{
    internal static class IosPostBuild
    {
        private const string QueriesKey = "LSApplicationQueriesSchemes";

        // iOS answers canOpenURL for at most 50 declared schemes.
        private const int AppleSchemeLimit = 50;

        [PostProcessBuild(100)]
        public static void AddQueriedSchemes(BuildTarget target, string buildPath)
        {
            if (target != BuildTarget.iOS) return;

            var plistPath = Path.Combine(buildPath, "Info.plist");
            var plist = new PlistDocument();
            plist.ReadFromFile(plistPath);

            var schemes = plist.root[QueriesKey]?.AsArray() ?? plist.root.CreateArray(QueriesKey);
            foreach (var scheme in NativeBridge.IosSchemes)
            {
                if (!Contains(schemes, scheme)) schemes.AddString(scheme);
            }

            if (schemes.values.Count > AppleSchemeLimit)
            {
                Debug.LogWarning("[GDPromo] " + QueriesKey + " has " + schemes.values.Count + " entries; iOS only answers canOpenURL for the first " + AppleSchemeLimit + ".");
            }

            plist.WriteToFile(plistPath);
        }

        private static bool Contains(PlistElementArray array, string value)
        {
            foreach (var element in array.values)
            {
                if (element is PlistElementString s && s.value == value) return true;
            }
            return false;
        }
    }
}
#endif
