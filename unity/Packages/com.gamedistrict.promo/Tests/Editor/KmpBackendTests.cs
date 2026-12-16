using System;
using System.IO;
using System.Text.RegularExpressions;
using NUnit.Framework;
using UnityEngine;
using UnityEngine.TestTools;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Kmp;
using GameDistrict.Promo.Model;

namespace GameDistrict.Promo.Tests
{
    public class KmpBackendTests
    {
        private const string PlayerKey = "gdpromo.player_id";
        private const string ExperimentKey = "gdpromo.experiment_id";
        private const string VariantKey = "gdpromo.variant";

        private PlayerPrefsGuard _prefs;
        private FakeNativeCore _core;
        private FakeIconPresenter _icon;
        private KmpBackend _backend;
        private int _opened;
        private int _closed;
        private int _fallbacks;

        internal static string FixturesDir(string kind)
        {
            return Path.GetFullPath(Path.Combine(Application.dataPath, "../../contracts/fixtures/" + kind));
        }

        internal static string Fixture(string kind, string name)
        {
            var path = Path.Combine(FixturesDir(kind), name);
            Assert.IsTrue(File.Exists(path), "fixture not found: " + path);
            return File.ReadAllText(path);
        }

        [SetUp]
        public void SetUp()
        {
            _prefs = new PlayerPrefsGuard(PlayerKey, ExperimentKey, VariantKey, BackendNext.Key);
            GDPromo.ResetStatics();
            _core = new FakeNativeCore();
            _icon = new FakeIconPresenter();
            _backend = new KmpBackend(_core, _icon, new PlayerPrefsStore());
            _backend.FallbackRequested = () => _fallbacks++;
            _opened = 0;
            _closed = 0;
            _fallbacks = 0;
            GDPromo.OnPromoOpened += () => _opened++;
            GDPromo.OnPromoClosed += () => _closed++;
        }

        [TearDown]
        public void TearDown()
        {
            GDPromo.ResetStatics();
            _prefs.Restore();
        }

        [Test]
        public void EveryValidBridgeFixtureIsHandledWithoutException()
        {
            var dir = FixturesDir("valid");
            Assert.IsTrue(Directory.Exists(dir), "contracts fixtures not found at " + dir);
            var files = Directory.GetFiles(dir, "bridge-*.json");
            Assert.GreaterOrEqual(files.Length, 7);

            foreach (var file in files)
            {
                var json = File.ReadAllText(file);
                Assert.DoesNotThrow(() => _backend.HandleMessage(json), Path.GetFileName(file));
            }

            Assert.AreEqual(0, _backend.HandlerFailures, "a handler caught an exception");
            Assert.AreEqual(0, _fallbacks);
        }

        [Test]
        public void VisibleStateShowsTheIconInItsCorner()
        {
            _backend.HandleMessage(Fixture("valid", "bridge-state-visible.json"));

            Assert.IsTrue(_icon.IsVisible);
            Assert.AreEqual(IconPosition.TopLeft, _icon.Position);
            Assert.AreEqual("/data/x/gdpromo-core/images/3fa9.img", _icon.Path);
        }

        [Test]
        public void HiddenStateHidesTheIcon()
        {
            _backend.HandleMessage(Fixture("valid", "bridge-state-visible.json"));
            _backend.HandleMessage(Fixture("valid", "bridge-state-hidden.json"));

            Assert.IsFalse(_icon.IsVisible);
        }

        [TestCase("top_right", IconPosition.TopRight)]
        [TestCase("bottom_left", IconPosition.BottomLeft)]
        [TestCase("bottom_right", IconPosition.BottomRight)]
        [TestCase("middle", IconPosition.TopRight)]
        public void StatePositionMapsToACorner(string position, IconPosition expected)
        {
            _backend.HandleMessage("{\"v\":1,\"type\":\"state\",\"icon_visible\":true,\"icon_position\":\"" + position + "\",\"icon_path\":\"/x.img\",\"item_id\":1}");

            Assert.AreEqual(expected, _icon.Position);
        }

        [Test]
        public void VisibleStateWithoutAPathHidesTheIcon()
        {
            _backend.HandleMessage("{\"v\":1,\"type\":\"state\",\"icon_visible\":true,\"icon_position\":\"top_left\",\"icon_path\":null}");

            Assert.IsFalse(_icon.IsVisible);
        }

        [Test]
        public void IconTapGoesToTheCore()
        {
            _backend.HandleMessage(Fixture("valid", "bridge-state-visible.json"));
            _icon.Tap();

            Assert.AreEqual(1, _core.Count("iconTapped"));
        }

        [Test]
        public void OpenedAndClosedRaiseEventsOnce()
        {
            _backend.HandleMessage(Fixture("valid", "bridge-opened.json"));
            _backend.HandleMessage(Fixture("valid", "bridge-opened.json"));

            Assert.AreEqual(1, _opened);
            Assert.IsTrue(_backend.IsFullscreenOpen);

            _backend.HandleMessage(Fixture("valid", "bridge-closed.json"));
            _backend.HandleMessage(Fixture("valid", "bridge-closed.json"));

            Assert.AreEqual(1, _closed);
            Assert.IsFalse(_backend.IsFullscreenOpen);
        }

        [Test]
        public void ThrowingGameHandlerDoesNotStopOtherHandlers()
        {
            var second = 0;
            GDPromo.OnPromoOpened += () => throw new InvalidOperationException("game bug");
            GDPromo.OnPromoOpened += () => second++;
            LogAssert.Expect(LogType.Warning, new Regex("game bug"));

            Assert.DoesNotThrow(() => _backend.HandleMessage(Fixture("valid", "bridge-opened.json")));

            Assert.AreEqual(1, _opened);
            Assert.AreEqual(1, second);
        }

        [Test]
        public void IdentityIsMirroredToPlayerPrefs()
        {
            _backend.HandleMessage(Fixture("valid", "bridge-identity.json"));

            Assert.AreEqual("6f1c2b7e-1a2b-4c3d-8e9f-0123456789ab", PlayerPrefs.GetString(PlayerKey));
            Assert.AreEqual("icon_position_test", PlayerPrefs.GetString(ExperimentKey));
            Assert.AreEqual("left", PlayerPrefs.GetString(VariantKey));
        }

        [Test]
        public void IdentityWithoutPlayerKeepsTheStoredId()
        {
            PlayerPrefs.SetString(PlayerKey, "kept");
            _backend.HandleMessage("{\"v\":1,\"type\":\"identity\",\"player\":\"\"}");

            Assert.AreEqual("kept", PlayerPrefs.GetString(PlayerKey));
        }

        [Test]
        public void BackendMessageWritesBackendNext()
        {
            _backend.HandleMessage(Fixture("valid", "bridge-backend.json"));
            Assert.AreEqual("csharp", PlayerPrefs.GetString(BackendNext.Key));

            _backend.HandleMessage("{\"v\":1,\"type\":\"backend\",\"next_launch\":\"kmp\"}");
            Assert.AreEqual("kmp", PlayerPrefs.GetString(BackendNext.Key));

            _backend.HandleMessage("{\"v\":1,\"type\":\"backend\",\"next_launch\":\"cobol\"}");
            Assert.AreEqual("kmp", PlayerPrefs.GetString(BackendNext.Key), "unknown values are ignored");
        }

        [Test]
        public void VersionMismatchStopsTheCoreAndFallsBack()
        {
            LogAssert.Expect(LogType.Warning, new Regex("BRIDGE_VERSION_MISMATCH"));

            _backend.HandleMessage(Fixture("invalid", "bridge-wrong-version.json"));
            _backend.HandleMessage(Fixture("valid", "bridge-opened.json"));

            Assert.AreEqual(1, _fallbacks);
            Assert.AreEqual(1, _core.Count("stop"));
            Assert.AreEqual(0, _opened, "messages after a mismatch are ignored");
        }

        [Test]
        public void MissingVersionIsAMismatch()
        {
            LogAssert.Expect(LogType.Warning, new Regex("BRIDGE_VERSION_MISMATCH"));

            _backend.HandleMessage("{\"type\":\"opened\",\"item_id\":1}");

            Assert.AreEqual(1, _fallbacks);
        }

        [Test]
        public void UnknownTypeIsIgnored()
        {
            _backend.HandleMessage("{\"v\":1,\"type\":\"hologram\",\"item_id\":1}");

            Assert.AreEqual(0, _fallbacks);
            Assert.AreEqual(0, _backend.HandlerFailures);
            Assert.AreEqual(0, _opened);
            Assert.IsFalse(_icon.IsVisible);
        }

        [Test]
        public void UnknownKeysAreIgnored()
        {
            _backend.HandleMessage("{\"v\":1,\"type\":\"opened\",\"item_id\":412,\"future\":{\"a\":[1,2,{\"b\":null}]}}");

            Assert.AreEqual(1, _opened);
        }

        [TestCase(null)]
        [TestCase("")]
        [TestCase("not json")]
        [TestCase("[1,2,3]")]
        [TestCase("{\"v\":1,\"type\":")]
        public void BadMessagesNeverThrow(string json)
        {
            Assert.DoesNotThrow(() => _backend.HandleMessage(json));
            Assert.AreEqual(0, _fallbacks);
        }

        [Test]
        public void ConfigureStartsTheCoreOnceWithOptions()
        {
            GDPromo.SetLevel(3);
            _backend.Configure("key-1", "https://promo.example.com/");
            _backend.Configure("key-1", "https://promo.example.com");

            Assert.AreEqual(1, _core.Count("start"));
            Assert.AreEqual("key-1", _core.LastAppKey);
            Assert.AreEqual("https://promo.example.com", _core.LastServerUrl);
            Assert.AreEqual("GDPromo", _core.LastCallbackObject);
            StringAssert.Contains("\"type\":\"options\"", _core.LastOptionsJson);
            Assert.AreEqual(3, _core.LastLevel);
        }

        [Test]
        public void ConfigureWithANewServerRestartsTheCore()
        {
            _backend.Configure("key-1", "https://a.example.com");
            _backend.Configure("key-1", "https://b.example.com");

            Assert.AreEqual(2, _core.Count("start"));
            Assert.AreEqual(1, _core.Count("stop"));
            Assert.AreEqual("https://b.example.com", _core.LastServerUrl);
        }

        [Test]
        public void InvalidServerUrlDoesNotStartTheCore()
        {
            LogAssert.Expect(LogType.Warning, new Regex("server URL"));

            _backend.Configure("key-1", "ftp://example.com");

            Assert.AreEqual(0, _core.Count("start"));
            Assert.AreEqual(0, _fallbacks);
        }

        [Test]
        public void LevelChangesGoToTheCoreAfterStart()
        {
            _backend.Configure("key-1", "https://promo.example.com");
            _backend.OnLevelChanged(9);

            Assert.AreEqual(9, _core.LastLevel);
        }

        [Test]
        public void VerboseChangesGoToTheCore()
        {
            _backend.Configure("key-1", "https://promo.example.com");
            _backend.SetVerbose(true);

            Assert.AreEqual(true, _core.LastVerbose);
        }

        [Test]
        public void ShutdownStopsTheCoreAndClosesAnOpenPromo()
        {
            _backend.Configure("key-1", "https://promo.example.com");
            _backend.HandleMessage(Fixture("valid", "bridge-opened.json"));

            _backend.Shutdown();
            _backend.Shutdown();

            Assert.AreEqual(1, _core.Count("stop"));
            Assert.IsTrue(_icon.Disposed);
            Assert.AreEqual(1, _closed);
            Assert.IsFalse(_backend.IsFullscreenOpen);
        }
    }
}
