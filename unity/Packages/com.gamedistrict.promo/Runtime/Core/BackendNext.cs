namespace GameDistrict.Promo.Core
{
    /// <summary>The PlayerPrefs key that picks the backend for the next launch (remote rollback, FR-74).</summary>
    internal static class BackendNext
    {
        public const string Key = "gdpromo.backend_next";
        public const string CSharp = "csharp";
        public const string Kmp = "kmp";

        public static bool IsKnown(string value) => value == CSharp || value == Kmp;

        /// <summary>
        /// The C# backend's half of the rollback: the answer's client.legacy_backend picks the next launch's
        /// backend. Only builds set to Kmp write it, so games that never chose Kmp are unaffected.
        /// </summary>
        public static bool ApplyLegacyFlag(IKeyValueStore prefs, bool legacyBackend, GDPromoBackend buildSetting)
        {
            if (buildSetting != GDPromoBackend.Kmp) return false;
            return Write(prefs, legacyBackend ? CSharp : Kmp);
        }

        public static bool Write(IKeyValueStore prefs, string value)
        {
            if (!IsKnown(value) || prefs.GetString(Key, null) == value) return false;
            prefs.SetString(Key, value);
            prefs.Save();
            return true;
        }
    }
}
