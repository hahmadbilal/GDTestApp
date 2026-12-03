using System.Collections.Generic;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Model;
using GameDistrict.Promo.Platform;

namespace GameDistrict.Promo.PlayModeTests
{
    internal sealed class FakeNativePlatform : INativePlatform
    {
        public string[] Installed = new string[0];
        public StoreOpenResult OpenResult = StoreOpenResult.External;
        public readonly List<long> OpenedItemIds = new List<long>();

        public string[] GetInstalledPackages() => Installed;

        public bool CanPromote(PromoItem item) => true;

        public StoreOpenResult OpenStore(PromoItem item, string callbackObject)
        {
            OpenedItemIds.Add(item.Id);
            return OpenResult;
        }
    }

    internal sealed class TestClock : IClock
    {
        public long UnixSeconds { get; set; } = System.DateTimeOffset.UtcNow.ToUnixTimeSeconds();
    }
}
