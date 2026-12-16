#if UNITY_IOS
using System.IO;
using UnityEditor;
using UnityEditor.Build;
using UnityEditor.Callbacks;
using UnityEditor.iOS.Xcode;

namespace GameDistrict.Promo.Editor
{
    internal static class IosPostBuild
    {
        private const string QueriesKey = PromotedGamesBuild.QueriesKey;

        [PostProcessBuild(100)]
        public static void AddQueriedSchemes(BuildTarget target, string buildPath)
        {
            if (target != BuildTarget.iOS) return;

            var plistPath = Path.Combine(buildPath, "Info.plist");
            var plist = new PlistDocument();
            plist.ReadFromFile(plistPath);

            var schemes = plist.root[QueriesKey]?.AsArray() ?? plist.root.CreateArray(QueriesKey);
            foreach (var scheme in PromotedGamesBuild.IosSchemes(GDPromoSettings.Load()))
            {
                if (!Contains(schemes, scheme)) schemes.AddString(scheme);
            }

            // Counts the schemes other plug-ins declared too; iOS ignores everything past the limit.
            var error = PromotedGamesBuild.ValidateSchemeCount(schemes.values.Count);
            if (error != null) throw new BuildFailedException(error);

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
