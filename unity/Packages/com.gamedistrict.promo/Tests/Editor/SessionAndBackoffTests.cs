using NUnit.Framework;
using GameDistrict.Promo.Core;

namespace GameDistrict.Promo.Tests
{
    public class SessionAndBackoffTests
    {
        private sealed class FakeClock : IClock
        {
            public long Now = 1_700_000_000;

            public long UnixSeconds => Now;
        }

        [Test]
        public void ShortBackgroundKeepsSession()
        {
            var clock = new FakeClock();
            var s = new SessionTracker(clock);
            s.RecordFullscreen();
            s.OnBackground();
            clock.Now += 30 * 60;
            Assert.IsFalse(s.OnForeground());
            Assert.AreEqual(1, s.SessionNumber);
            Assert.AreEqual(1, s.FullscreenShown);
        }

        [Test]
        public void LongBackgroundStartsNewSessionAndResetsCap()
        {
            var clock = new FakeClock();
            var s = new SessionTracker(clock);
            s.RecordFullscreen();
            s.RecordFullscreen();
            Assert.IsFalse(s.CanShowFullscreen(2));
            s.OnBackground();
            clock.Now += 30 * 60 + 1;
            Assert.IsTrue(s.OnForeground());
            Assert.AreEqual(2, s.SessionNumber);
            Assert.IsTrue(s.CanShowFullscreen(2));
        }

        [Test]
        public void ClockGoingBackwardsIsNotANewSession()
        {
            var clock = new FakeClock();
            var s = new SessionTracker(clock);
            s.OnBackground();
            clock.Now -= 5000;
            Assert.IsFalse(s.OnForeground());
        }

        [Test]
        public void ForegroundWithoutBackgroundIsIgnored()
        {
            var s = new SessionTracker(new FakeClock());
            Assert.IsFalse(s.OnForeground());
        }

        [Test]
        public void BackoffGrowsAndIsCapped()
        {
            var random = new System.Random(1);
            Assert.That(Backoff.Delay(60, 1, 900, random), Is.InRange(48f, 72f));
            Assert.That(Backoff.Delay(60, 2, 900, random), Is.InRange(96f, 144f));
            Assert.That(Backoff.Delay(60, 3, 900, random), Is.InRange(192f, 288f));
            Assert.That(Backoff.Delay(60, 50, 900, random), Is.InRange(720f, 1080f));
        }
    }
}
