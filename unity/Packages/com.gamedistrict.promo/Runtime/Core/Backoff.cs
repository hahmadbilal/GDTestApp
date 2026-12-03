using System;

namespace GameDistrict.Promo.Core
{
    internal static class Backoff
    {
        // Jitter spreads retries so a server outage does not end in every player retrying in the same second.
        public static float Delay(float baseSeconds, int failures, float maxSeconds, Random random)
        {
            var exponent = Math.Min(Math.Max(failures - 1, 0), 10);
            var delay = Math.Min(baseSeconds * (float)Math.Pow(2, exponent), maxSeconds);
            var jitter = 0.8f + 0.4f * (float)random.NextDouble();
            return Math.Max(1f, delay * jitter);
        }
    }
}
