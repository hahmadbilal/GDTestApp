namespace GameDistrict.Promo
{
    internal static class BackendSelector
    {
        public const string EditorNotice = "KMP backend runs on device; Editor uses the C# backend";

        /// <summary>
        /// The backend to run. gdpromo.backend_next (written from the server's rollback flag) can only roll a
        /// Kmp build back to C# for the launch; a build set to C# stays C#, so a value left from an older build never
        /// switches it to KMP (ADR-0008). The Editor has no native layer, so it always runs the C# backend (ADR-0004).
        /// </summary>
        public static GDPromoBackend Resolve(GDPromoBackend buildSetting, string backendNext, bool isEditor, out bool editorFallback)
        {
            var wanted = buildSetting;
            if (backendNext == Core.BackendNext.CSharp) wanted = GDPromoBackend.CSharp;

            editorFallback = isEditor && wanted == GDPromoBackend.Kmp;
            return editorFallback ? GDPromoBackend.CSharp : wanted;
        }
    }
}
