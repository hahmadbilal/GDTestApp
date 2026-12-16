using System.Collections.Generic;
using System.IO;
using System.Linq;
using NUnit.Framework;
using UnityEngine;
using GameDistrict.Promo.Kmp;
using GameDistrict.Promo.Platform;

namespace GameDistrict.Promo.Tests
{
    public class BridgeOptionsTests
    {
        private const string Player = "6f1c2b7e-1a2b-4c3d-8e9f-0123456789ab";
        private const string LegacyPath = "/data/user/0/com.example.game1/files/gdpromo/events.json";

        private GDPromoSettings _settings;

        [SetUp]
        public void SetUp()
        {
            _settings = ScriptableObject.CreateInstance<GDPromoSettings>();
            GDPromoSettings.Override = _settings;
        }

        [TearDown]
        public void TearDown()
        {
            GDPromoSettings.Override = null;
            Object.DestroyImmediate(_settings);
        }

        private static MemoryKeyValueStore Prefs(string player, string experiment, string variant)
        {
            var store = new MemoryKeyValueStore();
            if (player != null) store.SetString("gdpromo.player_id", player);
            if (experiment != null) store.SetString("gdpromo.experiment_id", experiment);
            if (variant != null) store.SetString("gdpromo.variant", variant);
            return store;
        }

        private static Dictionary<string, object> Parse(string json)
        {
            var parsed = BridgeJson.Parse(json) as Dictionary<string, object>;
            Assert.IsNotNull(parsed, "not a JSON object: " + json);
            return parsed;
        }

        [Test]
        public void OptionsMatchTheContractFixture()
        {
            var expected = Parse(KmpBackendTests.Fixture("valid", "bridge-options.json"));
            var json = BridgeOptions.Build(false, Prefs(Player, "icon_position_test", "left"), LegacyPath,
                new[] { new PromotedGame("com.example.game2", "gdgame2") });
            var actual = Parse(json);

            CollectionAssert.AreEquivalent(expected.Keys.ToList(), actual.Keys.ToList());
            foreach (var key in new[] { "v", "type", "host", "verbose", "player", "experiment_id", "variant", "legacy_events_path" })
            {
                Assert.AreEqual(expected[key], actual[key], key);
            }

            var games = (List<object>)actual["promoted_games"];
            var expectedGames = (List<object>)expected["promoted_games"];
            Assert.AreEqual(expectedGames.Count, games.Count);
            var game = (Dictionary<string, object>)games[0];
            var expectedGame = (Dictionary<string, object>)expectedGames[0];
            CollectionAssert.AreEquivalent(expectedGame.Keys.ToList(), game.Keys.ToList());
            Assert.AreEqual(expectedGame["package"], game["package"]);
            Assert.AreEqual(expectedGame["ios_scheme"], game["ios_scheme"]);
        }

        [Test]
        public void MissingIdentitySendsNulls()
        {
            var actual = Parse(BridgeOptions.Build(true, Prefs(null, null, ""), LegacyPath, new PromotedGame[0]));

            Assert.IsTrue(actual.ContainsKey("player"));
            Assert.IsNull(actual["player"]);
            Assert.IsNull(actual["experiment_id"]);
            Assert.IsNull(actual["variant"]);
            Assert.AreEqual(true, actual["verbose"]);
            Assert.AreEqual(0, ((List<object>)actual["promoted_games"]).Count);
        }

        [Test]
        public void StringsAreEscaped()
        {
            var tricky = "a\"b\\c\n\u0001é";
            var actual = Parse(BridgeOptions.Build(false, Prefs(tricky, null, null), tricky, new PromotedGame[0]));

            Assert.AreEqual(tricky, actual["player"]);
            Assert.AreEqual(tricky, actual["legacy_events_path"]);
        }

        [Test]
        public void GamesWithoutASchemeOmitIt()
        {
            var actual = Parse(BridgeOptions.Build(false, Prefs(null, null, null), LegacyPath,
                new[] { new PromotedGame("com.example.game2", null), new PromotedGame("x", "bad") }));

            var games = (List<object>)actual["promoted_games"];
            Assert.AreEqual(1, games.Count, "invalid package names are dropped");
            CollectionAssert.AreEquivalent(new[] { "package" }, ((Dictionary<string, object>)games[0]).Keys.ToList());
        }

        [Test]
        public void AtMostFiftyGamesAreSent()
        {
            var many = Enumerable.Range(1, 60).Select(i => new PromotedGame("com.example.game" + i, "gd" + i)).ToArray();
            var actual = Parse(BridgeOptions.Build(false, Prefs(null, null, null), LegacyPath, many));

            Assert.AreEqual(50, ((List<object>)actual["promoted_games"]).Count);
        }

        [Test]
        public void LegacyEventsPathIsTheCSharpQueueFile()
        {
            Assert.AreEqual(Path.Combine(Application.persistentDataPath, "gdpromo", "events.json"), BridgeOptions.LegacyEventsPath);
        }

        [Test]
        public void PromotedGamesComeFromTheSettingsAsset()
        {
            _settings.PromotedGames.Add(new GDPromoPromotedGame { Package = "com.studio.alpha", IosScheme = "alpha" });
            _settings.PromotedGames.Add(new GDPromoPromotedGame { Package = "com.studio.beta", IosScheme = "" });

            var games = _settings.EffectivePromotedGames();

            Assert.AreEqual(2, games.Length);
            Assert.AreEqual("com.studio.alpha", games[0].Package);
            Assert.AreEqual("alpha", games[0].IosScheme);
            Assert.AreEqual("com.studio.beta", games[1].Package);
        }

        [Test]
        public void EmptySettingsListKeepsTheBuiltInGames()
        {
            var games = _settings.EffectivePromotedGames();

            CollectionAssert.AreEqual(NativeBridge.DefaultPromotedGames.Select(g => g.Package).ToArray(), games.Select(g => g.Package).ToArray());
        }

        [Test]
        public void StartOptionsCarryPlayerPrefsIdentityAndSettingsGames()
        {
            _settings.PromotedGames.Add(new GDPromoPromotedGame { Package = "com.studio.alpha", IosScheme = "alpha" });
            var core = new FakeNativeCore();
            var backend = new KmpBackend(core, new FakeIconPresenter(), Prefs(Player, "icon_position_test", "left"));

            backend.Configure("key", "https://promo.example.com");
            var options = Parse(core.LastOptionsJson);

            Assert.AreEqual(Player, options["player"]);
            Assert.AreEqual("left", options["variant"]);
            Assert.AreEqual("unity", options["host"]);
            var game = (Dictionary<string, object>)((List<object>)options["promoted_games"])[0];
            Assert.AreEqual("com.studio.alpha", game["package"]);
        }
    }
}
