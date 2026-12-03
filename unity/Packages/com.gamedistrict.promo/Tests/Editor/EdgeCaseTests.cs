using System;
using System.Collections.Generic;
using System.Text;
using NUnit.Framework;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Model;
using GameDistrict.Promo.Net;

namespace GameDistrict.Promo.Tests
{
    public class EdgeCaseTests
    {
        private sealed class MemoryStore : IKeyValueStore
        {
            public readonly Dictionary<string, string> Values = new Dictionary<string, string>();

            public string GetString(string key, string fallback) => Values.TryGetValue(key, out var v) ? v : fallback;

            public void SetString(string key, string value) => Values[key] = value;

            public void Save()
            {
            }
        }

        private static string Item(int id)
        {
            return "{\"id\": " + id + ", \"store_id\": \"com.example.game" + id + "\", \"icon_url\": \"https://cdn.example.com/i" + id +
                   ".png\", \"creatives\": [{\"url\": \"https://cdn.example.com/c" + id + ".jpg\", \"kind\": \"still\"}]}";
        }

        [Test]
        public void KeepsAtMostTwentyItems()
        {
            var items = new StringBuilder();
            for (var i = 1; i <= 25; i++) items.Append(i == 1 ? "" : ",").Append(Item(i));
            var json = "{\"show\": true, \"config\": {\"enabled\": true}, \"items\": [" + items + "]}";

            Assert.IsTrue(ResponseParser.TryParse(json, out var s, out _));
            Assert.AreEqual(ResponseParser.MaxItems, s.Items.Count);
            Assert.AreEqual(1, s.Items[0].Id);
            Assert.AreEqual(20, s.Items[19].Id);
        }

        [Test]
        public void DuplicateVariantNamesKeepTheFirst()
        {
            var json = "{\"show\": true, \"config\": {\"enabled\": true, \"experiment\": {\"id\": \"x\", \"variants\": [" +
                       "{\"name\": \"control\", \"weight\": 50, \"icon_position\": \"top_right\"}," +
                       "{\"name\": \"control\", \"weight\": 50, \"icon_position\": \"top_left\"}]}}, \"items\": [" + Item(1) + "]}";

            Assert.IsTrue(ResponseParser.TryParse(json, out var s, out _));
            Assert.AreEqual(1, s.Experiment.Variants.Count);
            Assert.AreEqual(IconPosition.TopRight, s.Experiment.Variants[0].IconPosition);
        }

        [Test]
        public void RemovedVariantPlacesAgain()
        {
            var store = new MemoryStore();
            store.Values["gdpromo.experiment_id"] = "exp";
            store.Values["gdpromo.variant"] = "left";
            var experiment = new Experiment { Id = "exp" };
            experiment.Variants.Add(new Variant { Name = "control", Weight = 1, IconPosition = IconPosition.TopRight });

            var assignment = new VariantAssigner(store).Resolve(experiment, "player-1");

            Assert.AreEqual("control", assignment.VariantName);
            Assert.AreEqual("control", store.Values["gdpromo.variant"]);
        }

        [TestCase(null)]
        [TestCase("")]
        [TestCase("   ")]
        [TestCase("ftp://example.com")]
        [TestCase("not a url")]
        [TestCase("example.com:8080")]
        public void RejectsBadServerUrls(string url)
        {
            Assert.IsNull(GDPromoRunner.NormalizeUrl(url));
        }

        [TestCase("http://127.0.0.1:8080", "http://127.0.0.1:8080")]
        [TestCase("http://127.0.0.1:8080/", "http://127.0.0.1:8080")]
        [TestCase("  https://promo.example.com//  ", "https://promo.example.com")]
        public void NormalizesServerUrls(string url, string expected)
        {
            Assert.AreEqual(expected, GDPromoRunner.NormalizeUrl(url));
        }

        [TestCase(400, true)]
        [TestCase(404, true)]
        [TestCase(422, true)]
        [TestCase(0, false)]
        [TestCase(408, false)]
        [TestCase(429, false)]
        [TestCase(500, false)]
        [TestCase(503, false)]
        public void OnlyClientErrorsArePermanent(long status, bool permanent)
        {
            Assert.AreEqual(permanent, new HttpResult { Status = status }.IsPermanentFailure);
        }

        [Test]
        public void ThrowingHandlerDoesNotStopOthers()
        {
            var calls = 0;
            Action throwing = () => throw new InvalidOperationException("game bug");
            Action counting = () => calls++;
            GDPromo.OnPromoOpened += throwing;
            GDPromo.OnPromoOpened += counting;
            try
            {
                Assert.DoesNotThrow(GDPromo.RaiseOpened);
                Assert.AreEqual(1, calls);
            }
            finally
            {
                GDPromo.OnPromoOpened -= throwing;
                GDPromo.OnPromoOpened -= counting;
            }
        }

        [Test]
        public void SetLevelBeforeInitIsStored()
        {
            Assume.That(GDPromoRunner.Instance, Is.Null);
            try
            {
                Assert.DoesNotThrow(() => GDPromo.SetLevel(5));
                Assert.AreEqual(5, GDPromo.Level);
                Assert.IsNull(GDPromoRunner.Instance);
            }
            finally
            {
                GDPromo.SetLevel(0);
            }
        }
    }
}
