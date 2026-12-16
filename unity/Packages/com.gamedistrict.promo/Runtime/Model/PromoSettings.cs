using System.Collections.Generic;

namespace GameDistrict.Promo.Model
{
    internal enum IconPosition
    {
        TopRight,
        TopLeft,
        BottomRight,
        BottomLeft
    }

    internal sealed class PromoItem
    {
        public long Id;
        public string Name;
        public string StoreId;
        public string StoreUrl;
        public long AppStoreId;
        public string IconUrl;
        public string CreativeUrl;
    }

    internal sealed class Variant
    {
        public string Name;
        public int Weight;
        public IconPosition IconPosition;
    }

    internal sealed class Experiment
    {
        public string Id;
        public List<Variant> Variants = new List<Variant>();
    }

    internal sealed class PromoSettings
    {
        public bool Show;
        public bool Enabled;
        public int RefreshSeconds;
        public int RetrySeconds;
        public int IconAfterLevel;
        public float CloseDelaySeconds;
        public int MaxFullscreenPerSession;
        public Experiment Experiment;
        public bool LegacyBackend;
        public List<PromoItem> Items = new List<PromoItem>();

        public bool WantsPromo => Enabled && Show && Items.Count > 0;
    }
}
