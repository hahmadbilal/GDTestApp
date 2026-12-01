using System;

namespace GameDistrict.Promo
{
    internal interface IClock
    {
        long UnixSeconds { get; }
    }

    internal sealed class SystemClock : IClock
    {
        public long UnixSeconds => DateTimeOffset.UtcNow.ToUnixTimeSeconds();
    }
}
