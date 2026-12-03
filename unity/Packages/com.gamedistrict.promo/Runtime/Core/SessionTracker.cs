namespace GameDistrict.Promo.Core
{
    internal sealed class SessionTracker
    {
        public const long NewSessionAfterSeconds = 30 * 60;

        private readonly IClock _clock;
        private long _backgroundedAt = -1;

        public SessionTracker(IClock clock)
        {
            _clock = clock;
            SessionNumber = 1;
        }

        public int SessionNumber { get; private set; }

        public int FullscreenShown { get; private set; }

        public void OnBackground()
        {
            _backgroundedAt = _clock.UnixSeconds;
        }

        // Returns true when coming back starts a new session. A clock moved backwards counts as a short pause.
        public bool OnForeground()
        {
            if (_backgroundedAt < 0) return false;
            var away = _clock.UnixSeconds - _backgroundedAt;
            _backgroundedAt = -1;
            if (away <= NewSessionAfterSeconds) return false;

            SessionNumber++;
            FullscreenShown = 0;
            return true;
        }

        public bool CanShowFullscreen(int maxPerSession) => FullscreenShown < maxPerSession;

        public void RecordFullscreen() => FullscreenShown++;
    }
}
