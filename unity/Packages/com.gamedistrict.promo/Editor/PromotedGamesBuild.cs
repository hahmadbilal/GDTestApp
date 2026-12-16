using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Text;
using System.Xml;
using UnityEditor.Build;

namespace GameDistrict.Promo.Editor
{
    /// <summary>
    /// Turns the GDPromoSettings promoted-games list into the Android &lt;queries&gt; packages and the iOS
    /// LSApplicationQueriesSchemes (ADR-0006, FR-54). Pure functions, so the rules are unit-tested.
    /// </summary>
    internal static class PromotedGamesBuild
    {
        public const string QueriesKey = "LSApplicationQueriesSchemes";

        // iOS answers canOpenURL for at most 50 declared schemes.
        public const int AppleSchemeLimit = 50;

        private const string AndroidNs = "http://schemas.android.com/apk/res/android";

        /// <summary>The settings' schemes; the built-in ones when the list is empty (back-compat with v0.1).</summary>
        public static string[] IosSchemes(GDPromoSettings settings)
        {
            return settings.EffectivePromotedGames()
                .Select(g => g.IosScheme)
                .Where(s => !string.IsNullOrEmpty(s))
                .Distinct()
                .ToArray();
        }

        /// <summary>Packages to add to the app manifest. Empty when the list is empty: gdpromo.aar already queries the built-in games.</summary>
        public static string[] AndroidPackages(GDPromoSettings settings)
        {
            if (!ListsAnyValid(settings)) return new string[0];
            return settings.EffectivePromotedGames().Select(g => g.Package).Distinct().ToArray();
        }

        /// <summary>Null when the count is allowed, otherwise the build error.</summary>
        public static string ValidateSchemeCount(int count)
        {
            if (count <= AppleSchemeLimit) return null;
            return "[GDPromo] " + QueriesKey + " would have " + count + " schemes; iOS allows at most " + AppleSchemeLimit +
                   ". Remove games from the GDPromoSettings promoted-games list.";
        }

        public static void EnsureSchemeLimit(ICollection<string> schemes)
        {
            var error = ValidateSchemeCount(schemes.Count);
            if (error != null) throw new BuildFailedException(error);
        }

        /// <summary>Adds a &lt;package android:name&gt; under &lt;queries&gt; for each package not already queried.</summary>
        public static string AddAndroidQueries(string manifestXml, IEnumerable<string> packages)
        {
            var doc = new XmlDocument { PreserveWhitespace = true };
            doc.LoadXml(manifestXml);
            var manifest = doc.DocumentElement;
            if (manifest == null || manifest.Name != "manifest") throw new InvalidOperationException("not an Android manifest");

            var queries = manifest.ChildNodes.OfType<XmlElement>().FirstOrDefault(e => e.Name == "queries");
            if (queries == null)
            {
                queries = doc.CreateElement("queries");
                var application = manifest.ChildNodes.OfType<XmlElement>().FirstOrDefault(e => e.Name == "application");
                if (application != null) manifest.InsertBefore(queries, application);
                else manifest.AppendChild(queries);
            }

            var existing = new HashSet<string>(queries.ChildNodes.OfType<XmlElement>()
                .Where(e => e.Name == "package")
                .Select(e => e.GetAttribute("name", AndroidNs)));

            foreach (var package in packages)
            {
                if (string.IsNullOrEmpty(package) || !existing.Add(package)) continue;
                var element = doc.CreateElement("package");
                var name = doc.CreateAttribute("android", "name", AndroidNs);
                name.Value = package;
                element.Attributes.Append(name);
                queries.AppendChild(element);
            }

            var settings = new XmlWriterSettings { Encoding = new UTF8Encoding(false), Indent = false };
            using (var stream = new MemoryStream())
            {
                using (var writer = XmlWriter.Create(stream, settings)) doc.Save(writer);
                return new UTF8Encoding(false).GetString(stream.ToArray());
            }
        }

        private static bool ListsAnyValid(GDPromoSettings settings) =>
            settings.PromotedGames.Any(g => g != null && Core.ResponseParser.IsValidPackageName((g.Package ?? string.Empty).Trim()));
    }
}
