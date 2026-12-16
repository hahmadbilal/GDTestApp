using UnityEngine;

namespace GameDistrict.Promo.Kmp
{
    /// <summary>The UnitySendMessage target of the native core: GameObject "GDPromo", method OnCoreMessage.</summary>
    [AddComponentMenu("")]
    internal sealed class KmpMessageReceiver : MonoBehaviour
    {
        internal KmpBackend Backend;

        // Called by the native core on the Unity main thread.
        private void OnCoreMessage(string json) => Backend?.HandleMessage(json);
    }
}
