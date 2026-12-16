using UnityEngine;

namespace GameDistrict.Promo
{
    /// <summary>Today's C# implementation (<see cref="GDPromoRunner"/>) behind the backend interface.</summary>
    internal sealed class CSharpBackend : IPromoBackend
    {
        public void Configure(string appKey, string serverUrl) => GDPromoRunner.GetOrCreate().Configure(appKey, serverUrl);

        public void OnLevelChanged(int level)
        {
            var runner = GDPromoRunner.Instance;
            if (runner != null) runner.OnLevelChanged();
        }

        public bool IsFullscreenOpen
        {
            get
            {
                var runner = GDPromoRunner.Instance;
                return runner != null && runner.IsFullscreenOpen;
            }
        }

        public void Shutdown()
        {
            var runner = GDPromoRunner.Instance;
            if (runner == null) return;
            if (Application.isPlaying) Object.Destroy(runner.gameObject);
            else Object.DestroyImmediate(runner.gameObject);
        }
    }
}
