#if GDPROMO_KMP
using UnityEngine;

namespace GameDistrict.Promo.Kmp
{
    /// <summary>
    /// Spike only: in a GDPROMO_KMP build, starts the Kotlin core next to the sample game and logs
    /// every state it sends back, so a device log shows the bridge working end to end.
    /// </summary>
    internal sealed class KmpSpikeProbe : MonoBehaviour
    {
        // Same demo server the sample game uses.
        private const string ServerUrl = "https://gdpromo-demo-ahmad.spiderbyte-s-5860.chatgpt.site";
        private const string GamesJson = "[{\"package\":\"com.example.game1\",\"ios_scheme\":\"gdgame1\"},{\"package\":\"com.example.game2\",\"ios_scheme\":\"gdgame2\"},{\"package\":\"com.example.game3\",\"ios_scheme\":\"gdgame3\"},{\"package\":\"com.example.game4\",\"ios_scheme\":\"gdgame4\"}]";

        [RuntimeInitializeOnLoadMethod(RuntimeInitializeLoadType.AfterSceneLoad)]
        private static void Create()
        {
            var go = new GameObject("GDPromoKmpProbe");
            DontDestroyOnLoad(go);
            go.AddComponent<KmpSpikeProbe>();
        }

        private void Start()
        {
            Debug.Log("[GDPromo-KMP] core version " + (KmpCore.Version() ?? "unavailable"));
            KmpCore.SetLevel(3);
            var ok = KmpCore.Start("test-key", ServerUrl, null, GamesJson, gameObject.name, true);
            Debug.Log("[GDPromo-KMP] start " + ok);
        }

        // UnitySendMessage target; runs on the Unity main thread.
        private void OnCoreState(string json)
        {
            var s = KmpState.Parse(json);
            Debug.Log("[GDPromo-KMP] state " + (s == null ? "unreadable" : "visible=" + s.icon_visible + " variant=" + s.variant +
                " item=" + s.item_id + " error=" + s.last_error) + " raw=" + json);
        }

        private void OnDestroy() => KmpCore.Stop();
    }
}
#endif
