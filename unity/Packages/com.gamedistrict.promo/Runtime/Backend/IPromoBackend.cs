namespace GameDistrict.Promo
{
    /// <summary>One implementation behind the GDPromo facade. Only one runs per process (FR-73).</summary>
    internal interface IPromoBackend
    {
        void Configure(string appKey, string serverUrl);
        void OnLevelChanged(int level);
        bool IsFullscreenOpen { get; }
        void Shutdown();
    }
}
