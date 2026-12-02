using UnityEngine;

namespace GameDistrict.Promo.Core
{
    internal static class PromoLog
    {
        private const string Prefix = "[GDPromo] ";

        public static bool Verbose;

        public static void Info(string message)
        {
            if (Verbose) Debug.Log(Prefix + message);
        }

        public static void Warn(string message)
        {
            Debug.LogWarning(Prefix + message);
        }
    }
}
