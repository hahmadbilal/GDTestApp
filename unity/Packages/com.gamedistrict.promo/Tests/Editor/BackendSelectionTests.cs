using System.Text.RegularExpressions;
using NUnit.Framework;
using UnityEngine;
using UnityEngine.TestTools;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Kmp;

namespace GameDistrict.Promo.Tests
{
    public class BackendSelectionTests
    {
        private PlayerPrefsGuard _prefs;
        private GDPromoSettings _settings;
        private FakeNativeCore _core;
        private FakeIconPresenter _icon;
        private int _csharpCreated;
        private int _kmpCreated;
        private FakeBackend _csharp;

        [SetUp]
        public void SetUp()
        {
            _prefs = new PlayerPrefsGuard(BackendNext.Key, "gdpromo.player_id", "gdpromo.experiment_id", "gdpromo.variant");
            BackendHost.ResetForTests();
            _settings = ScriptableObject.CreateInstance<GDPromoSettings>();
            GDPromoSettings.Override = _settings;
            _core = new FakeNativeCore();
            _icon = new FakeIconPresenter();
            _csharpCreated = 0;
            _kmpCreated = 0;
            _csharp = new FakeBackend();
            BackendHost.CSharpFactory = () =>
            {
                _csharpCreated++;
                return _csharp;
            };
            BackendHost.KmpFactory = () =>
            {
                _kmpCreated++;
                return new KmpBackend(_core, _icon, new PlayerPrefsStore());
            };
        }

        [TearDown]
        public void TearDown()
        {
            BackendHost.ResetForTests();
            GDPromoSettings.Override = null;
            Object.DestroyImmediate(_settings);
            _prefs.Restore();
        }

        [Test]
        public void DefaultSettingsSelectTheCSharpBackend()
        {
            var defaults = ScriptableObject.CreateInstance<GDPromoSettings>();
            try
            {
                Assert.AreEqual(GDPromoBackend.CSharp, defaults.Backend);
                Assert.AreEqual(0, defaults.PromotedGames.Count);
            }
            finally
            {
                Object.DestroyImmediate(defaults);
            }
        }

        [Test]
        public void MissingAssetFallsBackToDefaults()
        {
            GDPromoSettings.Override = null;
            Assert.IsNotNull(GDPromoSettings.Current);
            Assert.AreEqual(GDPromoBackend.CSharp, GDPromoSettings.Current.Backend);
        }

        [TestCase(GDPromoBackend.CSharp, null, GDPromoBackend.CSharp)]
        [TestCase(GDPromoBackend.Kmp, null, GDPromoBackend.Kmp)]
        [TestCase(GDPromoBackend.Kmp, "", GDPromoBackend.Kmp)]
        [TestCase(GDPromoBackend.Kmp, "csharp", GDPromoBackend.CSharp)]
        [TestCase(GDPromoBackend.CSharp, "kmp", GDPromoBackend.CSharp)] // remote flag only rolls back; a C# build stays C#
        [TestCase(GDPromoBackend.Kmp, "kmp", GDPromoBackend.Kmp)]
        [TestCase(GDPromoBackend.Kmp, "something-else", GDPromoBackend.Kmp)]
        public void BackendNextOverridesTheAssetOnDevice(GDPromoBackend asset, string next, GDPromoBackend expected)
        {
            Assert.AreEqual(expected, BackendSelector.Resolve(asset, next, false, out var editorFallback));
            Assert.IsFalse(editorFallback);
        }

        [TestCase(GDPromoBackend.Kmp, null)]
        [TestCase(GDPromoBackend.Kmp, "kmp")]
        public void EditorRunsTheCSharpBackendWhenKmpIsSelected(GDPromoBackend asset, string next)
        {
            Assert.AreEqual(GDPromoBackend.CSharp, BackendSelector.Resolve(asset, next, true, out var editorFallback));
            Assert.IsTrue(editorFallback);
        }

        [Test]
        public void EditorWithCSharpSelectedIsNotAFallback()
        {
            Assert.AreEqual(GDPromoBackend.CSharp, BackendSelector.Resolve(GDPromoBackend.CSharp, null, true, out var editorFallback));
            Assert.IsFalse(editorFallback);
        }

        [Test]
        public void EditorLogsTheKmpNoticeOnce()
        {
            _settings.Backend = GDPromoBackend.Kmp;
            BackendHost.IsEditorOverride = true;
            LogAssert.Expect(LogType.Log, new Regex(Regex.Escape(BackendSelector.EditorNotice)));

            Assert.AreSame(_csharp, BackendHost.GetOrCreate());
            BackendHost.Reset();
            Assert.AreSame(_csharp, BackendHost.GetOrCreate());

            Assert.AreEqual(2, _csharpCreated);
            Assert.AreEqual(0, _kmpCreated);
            LogAssert.NoUnexpectedReceived();
        }

        [Test]
        public void DeviceWithKmpSelectedRunsTheKmpBackend()
        {
            _settings.Backend = GDPromoBackend.Kmp;
            BackendHost.IsEditorOverride = false;

            var backend = BackendHost.GetOrCreate();

            Assert.IsInstanceOf<KmpBackend>(backend);
            Assert.AreEqual(0, _csharpCreated);
        }

        [Test]
        public void BackendNextCSharpOverridesKmpAssetOnDevice()
        {
            _settings.Backend = GDPromoBackend.Kmp;
            BackendHost.IsEditorOverride = false;
            PlayerPrefs.SetString(BackendNext.Key, "csharp");

            Assert.AreSame(_csharp, BackendHost.GetOrCreate());
            Assert.AreEqual(0, _kmpCreated);
        }

        [Test]
        public void OnlyOneBackendRunsPerProcess()
        {
            _settings.Backend = GDPromoBackend.Kmp;
            BackendHost.IsEditorOverride = false;

            var first = BackendHost.GetOrCreate();
            var second = BackendHost.GetOrCreate();

            Assert.AreSame(first, second);
            Assert.AreEqual(1, _kmpCreated + _csharpCreated);
        }

        [Test]
        public void FacadeForwardsToTheSelectedBackend()
        {
            GDPromo.Init("key-1", "https://promo.example.com");
            GDPromo.SetLevel(7);
            _csharp.Open = true;

            Assert.AreEqual("key-1", _csharp.AppKey);
            Assert.AreEqual("https://promo.example.com", _csharp.ServerUrl);
            Assert.AreEqual(7, _csharp.Level);
            Assert.IsTrue(GDPromo.IsPromoOpen);
        }

        [Test]
        public void VersionMismatchFallsBackToCSharpForTheSession()
        {
            _settings.Backend = GDPromoBackend.Kmp;
            BackendHost.IsEditorOverride = false;
            GDPromo.SetLevel(4);
            GDPromo.Init("key-1", "https://promo.example.com/");
            var kmp = (KmpBackend)BackendHost.Current;
            LogAssert.Expect(LogType.Warning, new Regex("BRIDGE_VERSION_MISMATCH"));

            kmp.HandleMessage("{\"v\":2,\"type\":\"state\",\"icon_visible\":true}");

            Assert.AreSame(_csharp, BackendHost.Current);
            Assert.AreEqual(1, _core.Count("stop"));
            Assert.AreEqual("key-1", _csharp.AppKey);
            Assert.AreEqual("https://promo.example.com", _csharp.ServerUrl);
            Assert.AreEqual(4, _csharp.Level);

            GDPromo.Init("key-1", "https://promo.example.com");
            Assert.AreSame(_csharp, BackendHost.Current, "a fallback lasts for the session");
            Assert.AreEqual(1, _kmpCreated);
        }

        [Test]
        public void CoreMissingFromTheBuildFallsBackToCSharp()
        {
            _settings.Backend = GDPromoBackend.Kmp;
            BackendHost.IsEditorOverride = false;
            _core.StartResult = false;

            GDPromo.Init("key-1", "https://promo.example.com");

            Assert.AreSame(_csharp, BackendHost.Current);
            Assert.AreEqual("key-1", _csharp.AppKey);
        }
    }
}
