using NUnit.Framework;
using GameDistrict.Promo.Core;

namespace GameDistrict.Promo.Tests
{
    public class LegacyBackendFlagTests
    {
        private const string Item = "{\"id\": 1, \"store_id\": \"com.example.game1\", \"icon_url\": \"https://cdn.example.com/i.png\", " +
                                    "\"creatives\": [{\"url\": \"https://cdn.example.com/c.jpg\", \"kind\": \"still\"}]}";

        private static string Answer(string client)
        {
            return "{\"show\": true, \"config\": {\"enabled\": true}" + (client == null ? "" : ", \"client\": " + client) + ", \"items\": [" + Item + "]}";
        }

        [TestCase(null, false)]
        [TestCase("{}", false)]
        [TestCase("{\"legacy_backend\": false}", false)]
        [TestCase("{\"legacy_backend\": true}", true)]
        [TestCase("{\"legacy_backend\": true, \"future\": 1}", true)]
        public void ParserReadsTheLegacyBackendFlag(string client, bool expected)
        {
            Assert.IsTrue(ResponseParser.TryParse(Answer(client), out var s, out var error), error);
            Assert.AreEqual(expected, s.LegacyBackend);
            Assert.IsTrue(s.WantsPromo, "the flag does not change the promo");
        }

        [Test]
        public void FlagOnWritesCSharpWhenTheBuildIsKmp()
        {
            var store = new MemoryKeyValueStore();

            BackendNext.ApplyLegacyFlag(store, true, GDPromoBackend.Kmp);

            Assert.AreEqual("csharp", store.GetString(BackendNext.Key, null));
        }

        [Test]
        public void FlagOffOrMissingWritesKmpWhenTheBuildIsKmp()
        {
            var store = new MemoryKeyValueStore();
            store.SetString(BackendNext.Key, "csharp");

            BackendNext.ApplyLegacyFlag(store, false, GDPromoBackend.Kmp);

            Assert.AreEqual("kmp", store.GetString(BackendNext.Key, null));
        }

        [TestCase(true)]
        [TestCase(false)]
        public void PureCSharpBuildsNeverWriteTheKey(bool flag)
        {
            var store = new MemoryKeyValueStore();

            BackendNext.ApplyLegacyFlag(store, flag, GDPromoBackend.CSharp);

            Assert.IsFalse(store.Values.ContainsKey(BackendNext.Key));
        }
    }
}
