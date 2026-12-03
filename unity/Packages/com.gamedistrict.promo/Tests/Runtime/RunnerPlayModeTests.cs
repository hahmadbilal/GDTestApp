using System;
using System.Collections;
using System.Collections.Generic;
using System.Diagnostics;
using NUnit.Framework;
using UnityEngine;
using UnityEngine.TestTools;
using GameDistrict.Promo.Model;
using GameDistrict.Promo.Platform;

namespace GameDistrict.Promo.PlayModeTests
{
    public class RunnerPlayModeTests
    {
        [Serializable]
        private class RequestCopy
        {
            public string app_key;
            public string player;
            public string[] installed;
            public int level = -1;
        }

        [Serializable]
        private class EventCopy
        {
            public string app_key;
            public string player;
            public string type;
            public long target_id;
            public string experiment_id;
            public string variant;
            public string event_id;
            public long ts;
            public string placement;
            public string reason;
        }

        private TestPromoServer _server;
        private FakeNativePlatform _native;
        private TestClock _clock;
        private int _opened;
        private int _closed;

        private static GDPromoRunner Runner => GDPromoRunner.Instance;

        [UnitySetUp]
        public IEnumerator SetUp()
        {
            GDPromoRunner.ResetForTests();
            _server = new TestPromoServer();
            _native = new FakeNativePlatform();
            _clock = new TestClock();
            NativeBridge.Platform = _native;
            GDPromoRunner.ClockOverride = _clock;
            _opened = 0;
            _closed = 0;
            GDPromo.OnPromoOpened += CountOpened;
            GDPromo.OnPromoClosed += CountClosed;
            yield return null;
        }

        [UnityTearDown]
        public IEnumerator TearDown()
        {
            GDPromo.OnPromoOpened -= CountOpened;
            GDPromo.OnPromoClosed -= CountClosed;
            GDPromoRunner.ResetForTests();
            GDPromoRunner.PromoTimeoutSeconds = 5;
            GDPromoRunner.FetchWatchdogSeconds = 30f;
            GDPromoRunner.ClockOverride = null;
            NativeBridge.Platform = null;
            _server.Dispose();
            yield return null;
        }

        private void CountOpened() => _opened++;

        private void CountClosed() => _closed++;

        private void Start(int level = 3)
        {
            GDPromo.Init("test-key", _server.BaseUrl);
            GDPromo.SetLevel(level);
        }

        private static IEnumerator WaitFor(Func<bool> condition, string what, float seconds = 10f)
        {
            var until = Time.realtimeSinceStartup + seconds;
            while (!condition())
            {
                if (Time.realtimeSinceStartup > until) Assert.Fail("Timed out waiting for " + what);
                yield return null;
            }
        }

        private static IEnumerator StaysFalse(Func<bool> condition, string what, float seconds)
        {
            var until = Time.realtimeSinceStartup + seconds;
            while (Time.realtimeSinceStartup < until)
            {
                Assert.IsFalse(condition(), what);
                yield return null;
            }
        }

        // A refresh asked for while a request is in flight is replaced by that request's own retry time.
        private static IEnumerator RefreshUntil(Func<bool> condition, string what, float seconds = 10f)
        {
            var until = Time.realtimeSinceStartup + seconds;
            var nextRefresh = 0f;
            while (!condition())
            {
                if (Time.realtimeSinceStartup > until) Assert.Fail("Timed out waiting for " + what);
                if (Time.realtimeSinceStartup >= nextRefresh)
                {
                    Runner.RefreshNow();
                    nextRefresh = Time.realtimeSinceStartup + 0.5f;
                }
                yield return null;
            }
        }

        private List<EventCopy> Events(string type = null, string placement = null)
        {
            var result = new List<EventCopy>();
            foreach (var body in _server.AcceptedEvents)
            {
                var e = JsonUtility.FromJson<EventCopy>(body);
                if ((type == null || e.type == type) && (placement == null || e.placement == placement)) result.Add(e);
            }
            return result;
        }

        private IEnumerator ShowIcon()
        {
            Start();
            yield return WaitFor(() => Runner != null && Runner.IsIconVisible, "icon");
        }

        private IEnumerator OpenPromo()
        {
            yield return ShowIcon();
            Runner.TapIcon();
            Assert.IsTrue(GDPromo.IsPromoOpen, "promo should open on tap");
        }

        private static bool IconVisible() => Runner != null && Runner.IsIconVisible;

        [UnityTest]
        public IEnumerator HappyPathShowsIconAndReportsSeen()
        {
            _native.Installed = new[] { "com.example.game1" };
            yield return ShowIcon();

            var request = JsonUtility.FromJson<RequestCopy>(_server.PromoBodies[0]);
            Assert.AreEqual("test-key", request.app_key);
            Assert.IsTrue(Guid.TryParse(request.player, out _), "player should be a UUID");
            CollectionAssert.AreEqual(new[] { "com.example.game1" }, request.installed);
            Assert.AreEqual(3, request.level);

            yield return WaitFor(() => Events("seen", "icon").Count == 1, "seen(icon) event");
            Assert.AreEqual(412, Events("seen", "icon")[0].target_id);
        }

        [UnityTest]
        public IEnumerator CallsNeverWaitOnTheNetwork()
        {
            _server.PromoDelayMs = 3000;
            var watch = Stopwatch.StartNew();
            GDPromo.Init("test-key", _server.BaseUrl);
            Assert.Less(watch.ElapsedMilliseconds, 100, "Init blocked");
            watch.Restart();
            GDPromo.SetLevel(3);
            Assert.Less(watch.ElapsedMilliseconds, 100, "SetLevel blocked");

            yield return WaitFor(() => _server.PromoRequestCount == 1, "promo request");
            var frames = 0;
            var until = Time.realtimeSinceStartup + 1f;
            while (Time.realtimeSinceStartup < until)
            {
                frames++;
                yield return null;
            }
            Assert.GreaterOrEqual(frames, 10, "frames stalled while the server was slow");
        }

        [UnityTest]
        public IEnumerator SlowServerShowsNothing()
        {
            GDPromoRunner.PromoTimeoutSeconds = 1;
            _server.PromoDelayMs = 3000;
            Start();
            yield return WaitFor(() => _server.PromoRequestCount == 1, "promo request");
            yield return StaysFalse(IconVisible, "icon shown for a slow server", 4f);
        }

        [UnityTest]
        public IEnumerator AbandonedFetchAnswerIsIgnored()
        {
            GDPromoRunner.PromoTimeoutSeconds = 10;
            GDPromoRunner.FetchWatchdogSeconds = 1f;
            _server.PromoDelayMs = 3000;
            _server.PromoDelayRequests = 1;
            Start();
            yield return WaitFor(() => _server.PromoRequestCount == 1, "first promo request");
            _server.PromoJson = TestPromoServer.DefaultPromo.Replace("\"show\": true", "\"show\": false");
            yield return WaitFor(() => _server.PromoRequestCount == 2, "watchdog retry");
            yield return StaysFalse(IconVisible, "icon shown from the abandoned request's older answer", 4f);
            Assert.AreEqual(2, _server.PromoRequestCount, "extra promo requests after the abandoned one answered");
        }

        [UnityTest]
        public IEnumerator ServerDownShowsNothing()
        {
            GDPromo.Init("test-key", "http://127.0.0.1:" + TestPromoServer.FreePort());
            GDPromo.SetLevel(3);
            yield return StaysFalse(IconVisible, "icon shown with the server down", 3f);
            LogAssert.NoUnexpectedReceived();
        }

        [UnityTest]
        public IEnumerator BrokenJsonShowsNothing()
        {
            _server.PromoRawBody = "{\"show\": true, \"items\": [{\"id\": 4";
            Start();
            yield return WaitFor(() => _server.PromoRequestCount == 1, "promo request");
            yield return StaysFalse(IconVisible, "icon shown for broken JSON", 2f);
        }

        [UnityTest]
        public IEnumerator ServerErrorShowsNothing()
        {
            _server.PromoStatus = 500;
            Start();
            yield return WaitFor(() => _server.PromoRequestCount == 1, "promo request");
            yield return StaysFalse(IconVisible, "icon shown for HTTP 500", 2f);
        }

        [UnityTest]
        public IEnumerator MissingPicturesShowNothing()
        {
            _server.MissingImages = true;
            Start();
            yield return WaitFor(() => _server.StaticRequestCount >= 1, "picture request");
            yield return StaysFalse(IconVisible, "icon shown without pictures", 3f);
        }

        [UnityTest]
        public IEnumerator ServerErrorIsReportedAsErrorEvent()
        {
            _server.PromoStatus = 500;
            Start();
            yield return WaitFor(() => Events("error").Count == 1, "error event");
            var e = Events("error")[0];
            Assert.AreEqual("http_500", e.reason);
            Assert.AreEqual("test-key", e.app_key);
            Assert.IsTrue(Guid.TryParse(e.event_id, out _));
        }

        [UnityTest]
        public IEnumerator BrokenAnswerIsReportedAsErrorEvent()
        {
            _server.PromoRawBody = "{\"show\": true, \"items\": [{\"id\": 4";
            Start();
            yield return WaitFor(() => Events("error").Count == 1, "error event");
            Assert.AreEqual("bad_answer", Events("error")[0].reason);
        }

        [UnityTest]
        public IEnumerator SlowServerIsReportedAsTimeout()
        {
            GDPromoRunner.PromoTimeoutSeconds = 1;
            _server.PromoDelayMs = 3000;
            _server.PromoDelayRequests = 1;
            Start();
            yield return WaitFor(() => Events("error").Count == 1, "error event");
            Assert.AreEqual("timeout", Events("error")[0].reason);
        }

        [UnityTest]
        public IEnumerator MissingPicturesAreReportedWithTheItem()
        {
            _server.MissingImages = true;
            Start();
            yield return WaitFor(() => Events("error").Count == 1, "error event");
            var e = Events("error")[0];
            Assert.AreEqual("missing_images", e.reason);
            Assert.AreEqual(412, e.target_id);
            Assert.AreEqual("icon_test", e.experiment_id);
            Assert.AreEqual("control", e.variant);
        }

        [UnityTest]
        public IEnumerator EachErrorIsReportedOncePerSession()
        {
            _server.PromoStatus = 500;
            Start();
            yield return WaitFor(() => Events("error").Count == 1, "first error event");

            yield return RefreshUntil(() => _server.PromoRequestCount >= 3, "two more failed requests");
            yield return StaysFalse(() => Events("error").Count > 1, "same error reported twice in a session", 1f);

            Runner.SimulatePause(true);
            _clock.UnixSeconds += 31 * 60;
            Runner.SimulatePause(false);
            yield return WaitFor(() => Events("error").Count == 2, "error reported again in a new session");
        }

        [UnityTest]
        public IEnumerator WorkingServerSendsNoErrorEvents()
        {
            yield return ShowIcon();
            yield return WaitFor(() => Events("seen", "icon").Count == 1, "seen event");
            yield return StaysFalse(() => Events("error").Count > 0, "error event from a working server", 1f);
        }

        [UnityTest]
        public IEnumerator RecoversWhenServerComesBack()
        {
            _server.PromoStatus = 500;
            Start();
            yield return WaitFor(() => _server.PromoRequestCount == 1, "first promo request");
            yield return StaysFalse(IconVisible, "icon shown for HTTP 500", 1f);

            _server.PromoStatus = 200;
            Runner.RefreshNow();
            yield return WaitFor(IconVisible, "icon after recovery");
        }

        [UnityTest]
        public IEnumerator IconWaitsForLevel()
        {
            Start(2);
            yield return WaitFor(() => _server.StaticRequestCount >= 2, "pictures loaded");
            yield return StaysFalse(IconVisible, "icon shown below icon_after_level", 1f);

            GDPromo.SetLevel(3);
            yield return WaitFor(IconVisible, "icon at level 3", 2f);
        }

        [UnityTest]
        public IEnumerator ShowFalseHidesIcon()
        {
            _server.PromoJson = TestPromoServer.DefaultPromo.Replace("\"show\": true", "\"show\": false");
            Start();
            yield return WaitFor(() => _server.PromoRequestCount == 1, "promo request");
            yield return StaysFalse(IconVisible, "icon shown with show:false", 2f);
        }

        [UnityTest]
        public IEnumerator DisabledSwitchesEverythingOff()
        {
            _server.EventStatus = 500;
            yield return ShowIcon();
            yield return WaitFor(() => _server.EventAttemptCount >= 1, "first event attempt");

            _server.PromoJson = TestPromoServer.DefaultPromo.Replace("\"enabled\": true", "\"enabled\": false");
            Runner.RefreshNow();
            yield return WaitFor(() => !IconVisible(), "icon hidden by enabled:false");

            _server.EventStatus = 200;
            var attempts = _server.EventAttemptCount;
            Runner.RefreshNow();
            yield return StaysFalse(() => _server.EventAttemptCount > attempts, "event sent while disabled", 3f);
            Assert.GreaterOrEqual(Runner.QueuedEventCount, 1, "queued event should be kept, not dropped");
        }

        [UnityTest]
        public IEnumerator NoPromotableItemHidesIcon()
        {
            _server.PromoJson = TestPromoServer.DefaultPromo.Substring(0, TestPromoServer.DefaultPromo.IndexOf("\"items\"", StringComparison.Ordinal)) + "\"items\": [] }";
            Start();
            yield return WaitFor(() => _server.PromoRequestCount == 1, "promo request");
            yield return StaysFalse(IconVisible, "icon shown with no items", 2f);

            _server.PromoJson = TestPromoServer.DefaultPromo;
            _native.Installed = new[] { "com.example.game2" };
            Runner.RefreshNow();
            yield return WaitFor(() => _server.PromoRequestCount == 2, "second promo request");
            yield return StaysFalse(IconVisible, "icon shown for an installed game", 2f);
        }

        [UnityTest]
        public IEnumerator IconFollowsVariantAndEventsCarryIt()
        {
            _server.PromoJson = TestPromoServer.DefaultPromo
                .Replace("\"id\": \"icon_test\"", "\"id\": \"pos_test\"")
                .Replace("\"name\": \"control\", \"weight\": 1, \"icon_position\": \"top_right\"", "\"name\": \"left\", \"weight\": 1, \"icon_position\": \"top_left\"");
            yield return ShowIcon();
            Assert.AreEqual(IconPosition.TopLeft, Runner.IconPosition);

            yield return WaitFor(() => Events("seen").Count == 1, "seen event");
            Assert.AreEqual("pos_test", Events("seen")[0].experiment_id);
            Assert.AreEqual("left", Events("seen")[0].variant);
        }

        [UnityTest]
        public IEnumerator TapOpensFullscreen()
        {
            yield return OpenPromo();
            Assert.AreEqual(1, _opened);
            Assert.IsFalse(Runner.IsIconVisible, "icon should hide behind the promo");
            yield return WaitFor(() => Events("seen", "fullscreen").Count == 1, "seen(fullscreen) event");
        }

        [UnityTest]
        public IEnumerator CloseWorksOnlyAfterDelay()
        {
            _server.PromoJson = TestPromoServer.DefaultPromo.Replace("\"close_delay_seconds\": 0", "\"close_delay_seconds\": 2");
            yield return OpenPromo();

            Runner.TapClose();
            Assert.IsTrue(GDPromo.IsPromoOpen, "Close worked during the countdown");

            yield return new WaitForSecondsRealtime(2.2f);
            Runner.TapClose();
            Assert.IsFalse(GDPromo.IsPromoOpen);
            Assert.AreEqual(1, _closed);
            yield return WaitFor(() => Events("closed").Count == 1, "closed event");
        }

        [UnityTest]
        public IEnumerator InstallOpensStoreAndReportsTapped()
        {
            yield return OpenPromo();
            Runner.TapInstall();

            CollectionAssert.AreEqual(new[] { 412L }, _native.OpenedItemIds);
            Assert.IsFalse(GDPromo.IsPromoOpen);
            Assert.AreEqual(1, _closed);
            yield return WaitFor(() => Events("tapped").Count == 1, "tapped event");
        }

        [UnityTest]
        public IEnumerator StoreSheetKeepsPromoOpenUntilDismissed()
        {
            _native.OpenResult = StoreOpenResult.InAppSheet;
            yield return OpenPromo();
            Runner.TapInstall();
            Assert.IsTrue(GDPromo.IsPromoOpen, "promo closed while the store sheet is up");
            Assert.AreEqual(0, _closed);

            Runner.gameObject.SendMessage("OnStoreSheetClosed", string.Empty);
            Assert.IsFalse(GDPromo.IsPromoOpen);
            Assert.AreEqual(1, _closed);
        }

        [UnityTest]
        public IEnumerator SessionCapHidesIcon()
        {
            _server.PromoJson = TestPromoServer.DefaultPromo.Replace("\"max_fullscreen_per_session\": 5", "\"max_fullscreen_per_session\": 1");
            yield return OpenPromo();
            Runner.TapClose();
            yield return StaysFalse(IconVisible, "icon shown after the session cap", 1f);

            Runner.RefreshNow();
            yield return WaitFor(() => _server.PromoRequestCount == 2, "second promo request");
            yield return StaysFalse(IconVisible, "icon shown after the session cap", 1f);
        }

        [UnityTest]
        public IEnumerator NewSessionResetsCap()
        {
            _server.PromoJson = TestPromoServer.DefaultPromo.Replace("\"max_fullscreen_per_session\": 5", "\"max_fullscreen_per_session\": 1");
            yield return OpenPromo();
            Runner.TapClose();
            Assert.IsFalse(Runner.IsIconVisible);

            var requests = _server.PromoRequestCount;
            Runner.SimulatePause(true);
            _clock.UnixSeconds += 31 * 60;
            Runner.SimulatePause(false);

            yield return WaitFor(() => _server.PromoRequestCount > requests, "fetch on new session");
            yield return WaitFor(IconVisible, "icon in the new session");
        }

        [UnityTest]
        public IEnumerator RefreshDoesNotRepeatSeen()
        {
            yield return ShowIcon();
            yield return WaitFor(() => Events("seen", "icon").Count == 1, "first seen");

            Runner.RefreshNow();
            yield return WaitFor(() => _server.PromoRequestCount == 2, "second promo request");
            yield return new WaitForSecondsRealtime(2f);
            Assert.IsTrue(Runner.IsIconVisible);
            Assert.AreEqual(1, Events("seen", "icon").Count, "a refresh that keeps the icon is not a new seen");
        }

        [UnityTest]
        public IEnumerator IconReappearingIsANewSeen()
        {
            yield return OpenPromo();
            Runner.TapClose();
            yield return WaitFor(IconVisible, "icon back after close");
            yield return WaitFor(() => Events("seen", "icon").Count == 2, "second seen(icon)");
        }

        [UnityTest]
        public IEnumerator KillSwitchClosesOpenPromo()
        {
            yield return OpenPromo();
            _server.PromoJson = TestPromoServer.DefaultPromo.Replace("\"enabled\": true", "\"enabled\": false");
            Runner.RefreshNow();

            yield return WaitFor(() => !GDPromo.IsPromoOpen, "promo closed by enabled:false");
            Assert.AreEqual(1, _closed);
            Assert.AreEqual(0, Events("closed").Count, "the player did not close it");
        }

        [UnityTest]
        public IEnumerator OtherSettingsWaitUntilClosed()
        {
            yield return OpenPromo();
            _server.PromoJson = TestPromoServer.DefaultPromo
                .Replace("\"id\": \"icon_test\"", "\"id\": \"icon_test_2\"")
                .Replace("\"name\": \"control\", \"weight\": 1, \"icon_position\": \"top_right\"", "\"name\": \"left\", \"weight\": 1, \"icon_position\": \"top_left\"");
            Runner.RefreshNow();
            yield return WaitFor(() => _server.PromoRequestCount == 2, "second promo request");
            yield return StaysFalse(() => !GDPromo.IsPromoOpen, "promo closed by a settings change", 1f);

            Runner.TapClose();
            yield return WaitFor(IconVisible, "icon after close");
            Assert.AreEqual(IconPosition.TopLeft, Runner.IconPosition);
        }

        [UnityTest]
        public IEnumerator EventsSurviveServerErrors()
        {
            _server.EventStatus = 500;
            yield return ShowIcon();
            yield return WaitFor(() => _server.EventAttemptCount >= 1, "event attempt");
            Assert.AreEqual(0, _server.AcceptedEvents.Count);
            Assert.GreaterOrEqual(Runner.QueuedEventCount, 1);

            _server.EventStatus = 200;
            Runner.RefreshNow();
            yield return WaitFor(() => _server.AcceptedEvents.Count == 1, "event delivered");
            yield return WaitFor(() => Runner.QueuedEventCount == 0, "queue emptied");
        }

        [UnityTest]
        public IEnumerator LostAnswerResendsSameEventId()
        {
            _server.DropEventResponse = true;
            yield return ShowIcon();
            yield return WaitFor(() => _server.EventAttemptCount >= 1, "first attempt");

            _server.DropEventResponse = false;
            Runner.RefreshNow();
            yield return WaitFor(() => _server.DuplicateCount >= 1, "resend of the same event");

            var ids = _server.AttemptedEventIds;
            Assert.AreEqual(ids[0], ids[1], "resend must keep the event_id");
            Assert.AreEqual(1, _server.AcceptedEvents.Count);
            yield return WaitFor(() => Runner.QueuedEventCount == 0, "queue emptied");
        }

        [UnityTest]
        public IEnumerator RejectedEventIsDropped()
        {
            _server.EventStatus = 400;
            yield return ShowIcon();
            yield return WaitFor(() => _server.EventAttemptCount >= 1, "event attempt");
            yield return WaitFor(() => Runner.QueuedEventCount == 0, "rejected event dropped");
        }

        [UnityTest]
        public IEnumerator EventsHaveAllFields()
        {
            yield return OpenPromo();
            Runner.TapClose();
            yield return WaitFor(() => _server.AcceptedEvents.Count >= 3, "three events");

            var now = DateTimeOffset.UtcNow.ToUnixTimeSeconds();
            var ids = new HashSet<string>();
            foreach (var e in Events())
            {
                Assert.AreEqual("test-key", e.app_key);
                Assert.IsTrue(Guid.TryParse(e.player, out _));
                CollectionAssert.Contains(new[] { "seen", "tapped", "closed" }, e.type);
                Assert.AreEqual(412, e.target_id);
                Assert.AreEqual("icon_test", e.experiment_id);
                Assert.AreEqual("control", e.variant);
                Assert.IsTrue(ids.Add(e.event_id), "event_id must be unique");
                Assert.That(e.ts, Is.InRange(now - 30, now + 5));
            }
        }

        [UnityTest]
        public IEnumerator PlayerIdSurvivesRestart()
        {
            Start();
            yield return WaitFor(() => _server.PromoRequestCount == 1, "first request");
            var first = JsonUtility.FromJson<RequestCopy>(_server.PromoBodies[0]).player;

            UnityEngine.Object.DestroyImmediate(Runner.gameObject);
            Assert.IsNull(GDPromoRunner.Instance);
            Start();
            yield return WaitFor(() => _server.PromoRequestCount == 2, "request after restart");
            Assert.AreEqual(first, JsonUtility.FromJson<RequestCopy>(_server.PromoBodies[1]).player);
        }

        [UnityTest]
        public IEnumerator InitTwiceIsSafe()
        {
            GDPromo.Init("test-key", _server.BaseUrl);
            GDPromo.Init("test-key", _server.BaseUrl);
            GDPromo.SetLevel(3);
            yield return WaitFor(() => _server.PromoRequestCount == 1, "one request");
            yield return new WaitForSecondsRealtime(1f);
            Assert.AreEqual(1, _server.PromoRequestCount, "same Init twice must not fetch twice");

            using (var other = new TestPromoServer())
            {
                _server.PromoDelayMs = 1500;
                other.PromoJson = TestPromoServer.DefaultPromo.Replace("\"show\": true", "\"show\": false");
                Runner.RefreshNow();
                yield return WaitFor(() => _server.PromoRequestCount == 2, "slow request in flight");
                GDPromo.Init("test-key", other.BaseUrl);
                yield return WaitFor(() => other.PromoRequestCount == 1, "request to the new server");
                yield return StaysFalse(IconVisible, "answer from the old server was used", 3f);
            }
        }

        [UnityTest]
        public IEnumerator BadUrlIsIgnored()
        {
            Assert.DoesNotThrow(() => GDPromo.Init("test-key", "ftp://example.com"));
            GDPromo.SetLevel(3);
            yield return StaysFalse(IconVisible, "icon shown without a server", 1f);
            Assert.AreEqual(0, _server.PromoRequestCount);
        }
    }
}
