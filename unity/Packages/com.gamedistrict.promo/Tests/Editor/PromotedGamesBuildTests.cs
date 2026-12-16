using System.Linq;
using System.Xml;
using NUnit.Framework;
using UnityEditor.Build;
using UnityEngine;
using GameDistrict.Promo.Editor;

namespace GameDistrict.Promo.Tests
{
    public class PromotedGamesBuildTests
    {
        private const string AndroidNs = "http://schemas.android.com/apk/res/android";

        private const string Manifest = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                                        "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\" package=\"com.unity3d.player\">\n" +
                                        "  <application />\n</manifest>\n";

        private GDPromoSettings _settings;

        [SetUp]
        public void SetUp() => _settings = ScriptableObject.CreateInstance<GDPromoSettings>();

        [TearDown]
        public void TearDown() => Object.DestroyImmediate(_settings);

        private void AddGames(int count)
        {
            for (var i = 1; i <= count; i++)
            {
                _settings.PromotedGames.Add(new GDPromoPromotedGame { Package = "com.studio.game" + i, IosScheme = "studio" + i });
            }
        }

        private static string[] QueriedPackages(string manifest)
        {
            var doc = new XmlDocument();
            doc.LoadXml(manifest);
            var ns = new XmlNamespaceManager(doc.NameTable);
            ns.AddNamespace("android", AndroidNs);
            return doc.SelectNodes("/manifest/queries/package", ns).Cast<XmlElement>().Select(e => e.GetAttribute("name", AndroidNs)).ToArray();
        }

        [Test]
        public void FiftySchemesPass()
        {
            Assert.IsNull(PromotedGamesBuild.ValidateSchemeCount(50));
            Assert.DoesNotThrow(() => PromotedGamesBuild.EnsureSchemeLimit(Enumerable.Range(1, 50).Select(i => "s" + i).ToArray()));
        }

        [Test]
        public void FiftyOneSchemesFailTheIosBuild()
        {
            var message = PromotedGamesBuild.ValidateSchemeCount(51);
            StringAssert.Contains("51", message);
            StringAssert.Contains("50", message);

            var e = Assert.Throws<BuildFailedException>(() => PromotedGamesBuild.EnsureSchemeLimit(Enumerable.Range(1, 51).Select(i => "s" + i).ToArray()));
            StringAssert.Contains("LSApplicationQueriesSchemes", e.Message);
        }

        [Test]
        public void IosSchemesComeFromTheSettings()
        {
            AddGames(3);

            CollectionAssert.AreEqual(new[] { "studio1", "studio2", "studio3" }, PromotedGamesBuild.IosSchemes(_settings));
        }

        [Test]
        public void EmptySettingsKeepTheBuiltInSchemes()
        {
            CollectionAssert.AreEqual(new[] { "gdgame1", "gdgame2", "gdgame3", "gdgame4" }, PromotedGamesBuild.IosSchemes(_settings));
        }

        [Test]
        public void AndroidPackagesComeFromTheSettingsOnly()
        {
            Assert.AreEqual(0, PromotedGamesBuild.AndroidPackages(_settings).Length, "the built-in list already ships in gdpromo.aar");

            AddGames(3);

            CollectionAssert.AreEqual(new[] { "com.studio.game1", "com.studio.game2", "com.studio.game3" }, PromotedGamesBuild.AndroidPackages(_settings));
        }

        [Test]
        public void ThreeGamesAddThreeQueriesPackages()
        {
            AddGames(3);
            var updated = PromotedGamesBuild.AddAndroidQueries(Manifest, PromotedGamesBuild.AndroidPackages(_settings));

            CollectionAssert.AreEqual(new[] { "com.studio.game1", "com.studio.game2", "com.studio.game3" }, QueriedPackages(updated));
        }

        [Test]
        public void AddingQueriesTwiceDoesNotDuplicate()
        {
            AddGames(3);
            var packages = PromotedGamesBuild.AndroidPackages(_settings);
            var updated = PromotedGamesBuild.AddAndroidQueries(PromotedGamesBuild.AddAndroidQueries(Manifest, packages), packages);

            Assert.AreEqual(3, QueriedPackages(updated).Length);
        }

        [Test]
        public void ExistingQueriesAreKept()
        {
            var withQueries = Manifest.Replace("<application />", "<queries><package android:name=\"com.android.vending\" /></queries><application />");

            var updated = PromotedGamesBuild.AddAndroidQueries(withQueries, new[] { "com.studio.game1" });

            CollectionAssert.AreEqual(new[] { "com.android.vending", "com.studio.game1" }, QueriedPackages(updated));
        }
    }
}
