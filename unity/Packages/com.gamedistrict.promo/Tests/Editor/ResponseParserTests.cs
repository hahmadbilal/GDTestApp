using NUnit.Framework;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Model;

namespace GameDistrict.Promo.Tests
{
    public class ResponseParserTests
    {
        private const string Sample = @"{
  ""show"": true, ""refresh_seconds"": 300, ""retry_seconds"": 60,
  ""config"": { ""enabled"": true, ""icon_after_level"": 3, ""close_delay_seconds"": 3, ""max_fullscreen_per_session"": 2,
    ""experiment"": { ""id"": ""icon_position_test"", ""variants"": [
      { ""name"": ""control"", ""weight"": 50, ""icon_position"": ""top_right"" },
      { ""name"": ""left"", ""weight"": 50, ""icon_position"": ""top_left"" } ] } },
  ""items"": [ { ""id"": 412, ""name"": ""Bubble Pop"", ""store_id"": ""com.example.game2"",
    ""store_url"": ""https://play.google.com/store/apps/details?id=com.example.game2"",
    ""icon_url"": ""https://cdn.example.com/icon.png"",
    ""creatives"": [ { ""url"": ""https://cdn.example.com/promo.jpg"", ""kind"": ""still"" } ] } ]
}";

        [Test]
        public void ParsesTheBriefSample()
        {
            Assert.IsTrue(ResponseParser.TryParse(Sample, out var s, out _));
            Assert.IsTrue(s.WantsPromo);
            Assert.AreEqual(300, s.RefreshSeconds);
            Assert.AreEqual(60, s.RetrySeconds);
            Assert.AreEqual(3, s.IconAfterLevel);
            Assert.AreEqual(3f, s.CloseDelaySeconds);
            Assert.AreEqual(2, s.MaxFullscreenPerSession);
            Assert.AreEqual("icon_position_test", s.Experiment.Id);
            Assert.AreEqual(IconPosition.TopLeft, s.Experiment.Variants[1].IconPosition);
            Assert.AreEqual(412, s.Items[0].Id);
            Assert.AreEqual("https://cdn.example.com/promo.jpg", s.Items[0].CreativeUrl);
        }

        [Test]
        public void AppStoreIdIsOptional()
        {
            Assert.IsTrue(ResponseParser.TryParse(Sample, out var s, out _));
            Assert.AreEqual(0, s.Items[0].AppStoreId);
        }

        [TestCase("1234567890", 1234567890L)]
        [TestCase("0", 0L)]
        [TestCase("-5", 0L)]
        public void ReadsAppStoreId(string value, long expected)
        {
            var json = Sample.Replace("\"store_id\": \"com.example.game2\",", "\"store_id\": \"com.example.game2\", \"app_store_id\": " + value + ",");
            Assert.IsTrue(ResponseParser.TryParse(json, out var s, out _));
            Assert.AreEqual(expected, s.Items[0].AppStoreId);
        }

        [Test]
        public void IgnoresUnknownFields()
        {
            var json = Sample.Replace("\"show\": true,", "\"show\": true, \"new_field\": {\"a\": [1,2]}, \"other\": \"x\",");
            Assert.IsTrue(ResponseParser.TryParse(json, out var s, out _));
            Assert.IsTrue(s.WantsPromo);
        }

        [TestCase("")]
        [TestCase("not json")]
        [TestCase("<html>502 Bad Gateway</html>")]
        [TestCase("{\"show\": true, \"items\": [")]
        [TestCase("[1,2,3]")]
        public void RejectsBrokenBodies(string body)
        {
            Assert.IsFalse(ResponseParser.TryParse(body, out var s, out var error));
            Assert.IsNull(s);
            Assert.IsNotNull(error);
        }

        [Test]
        public void ShowTrueButDisabledMeansOff()
        {
            var json = Sample.Replace("\"enabled\": true", "\"enabled\": false");
            Assert.IsTrue(ResponseParser.TryParse(json, out var s, out _));
            Assert.IsFalse(s.WantsPromo);
        }

        [Test]
        public void MissingValuesFallBackToDefaults()
        {
            Assert.IsTrue(ResponseParser.TryParse("{\"show\": true}", out var s, out _));
            Assert.IsTrue(s.Enabled);
            Assert.AreEqual(ResponseParser.DefaultRefreshSeconds, s.RefreshSeconds);
            Assert.AreEqual(ResponseParser.DefaultRetrySeconds, s.RetrySeconds);
            Assert.AreEqual(ResponseParser.DefaultCloseDelaySeconds, s.CloseDelaySeconds);
            Assert.AreEqual(ResponseParser.DefaultMaxFullscreenPerSession, s.MaxFullscreenPerSession);
            Assert.IsNull(s.Experiment);
            Assert.IsFalse(s.WantsPromo);
        }

        [Test]
        public void ClampsOutOfRangeValues()
        {
            var json = "{\"show\": true, \"refresh_seconds\": 1, \"retry_seconds\": 999999, \"config\": {\"close_delay_seconds\": 500, \"icon_after_level\": -4}}";
            Assert.IsTrue(ResponseParser.TryParse(json, out var s, out _));
            Assert.AreEqual(30, s.RefreshSeconds);
            Assert.AreEqual(3600, s.RetrySeconds);
            Assert.AreEqual(30f, s.CloseDelaySeconds);
            Assert.AreEqual(0, s.IconAfterLevel);
        }

        [Test]
        public void DropsItemsThatCannotBeShown()
        {
            var json = @"{""show"": true, ""items"": [
  { ""id"": 1, ""store_id"": ""bad id"", ""icon_url"": ""https://x/i.png"", ""creatives"": [ { ""url"": ""https://x/p.jpg"" } ] },
  { ""id"": 2, ""store_id"": ""com.example.game3"", ""icon_url"": ""ftp://x/i.png"", ""creatives"": [ { ""url"": ""https://x/p.jpg"" } ] },
  { ""id"": 3, ""store_id"": ""com.example.game3"", ""icon_url"": ""https://x/i.png"", ""creatives"": [ { ""url"": ""https://x/v.mp4"", ""kind"": ""video"" } ] },
  { ""id"": 4, ""store_id"": ""com.example.game4"", ""icon_url"": ""https://x/i.png"", ""store_url"": ""http://evil/x"",
    ""creatives"": [ { ""url"": ""https://x/v.mp4"", ""kind"": ""video"" }, { ""url"": ""https://x/p.jpg"", ""kind"": ""still"" } ] }
]}";
            Assert.IsTrue(ResponseParser.TryParse(json, out var s, out _));
            Assert.AreEqual(1, s.Items.Count);
            Assert.AreEqual(4, s.Items[0].Id);
            Assert.AreEqual("https://x/p.jpg", s.Items[0].CreativeUrl);
            Assert.IsNull(s.Items[0].StoreUrl);
        }

        [Test]
        public void ExperimentWithoutUsableVariantsIsNoExperiment()
        {
            var json = "{\"show\": true, \"config\": {\"experiment\": {\"id\": \"x\", \"variants\": [{\"name\": \"a\", \"weight\": 0}, {\"name\": \"\", \"weight\": 5}, {\"name\": \"b\", \"weight\": -3}]}}}";
            Assert.IsTrue(ResponseParser.TryParse(json, out var s, out _));
            Assert.IsNull(s.Experiment);
        }

        [Test]
        public void UnknownIconPositionFallsBackToTopRight()
        {
            Assert.AreEqual(IconPosition.TopRight, ResponseParser.ParsePosition("middle"));
            Assert.AreEqual(IconPosition.TopRight, ResponseParser.ParsePosition(null));
            Assert.AreEqual(IconPosition.BottomLeft, ResponseParser.ParsePosition(" BOTTOM_LEFT "));
        }
    }
}
