#if GDPROMO_KMP
using System;
using UnityEngine;
#if UNITY_IOS && !UNITY_EDITOR
using System.Runtime.InteropServices;
#endif

namespace GameDistrict.Promo.Kmp
{
    /// <summary>
    /// Spike: the Kotlin Multiplatform core behind the same Unity surface. Compiled only with the
    /// GDPROMO_KMP scripting define, so the shipped C# backend is untouched (SRS FR-73).
    /// All logic is in the core; this class only forwards calls and receives state JSON.
    /// </summary>
    internal static class KmpCore
    {
        public const string StateMethod = "OnCoreState";

#if UNITY_ANDROID && !UNITY_EDITOR
        private const string BridgeClass = "com.gamedistrict.promo.UnityBridge";
#elif UNITY_IOS && !UNITY_EDITOR
        [DllImport("__Internal")] private static extern int GDPromoCore_Start(string appKey, string serverUrl, string playerId, string gamesJson, string callbackObject, int verbose);
        [DllImport("__Internal")] private static extern void GDPromoCore_SetLevel(int level);
        // string return: IL2CPP reads the UTF-8 and frees the malloc'd buffer.
        [DllImport("__Internal")] private static extern string GDPromoCore_StateJson();
        [DllImport("__Internal")] private static extern string GDPromoCore_Version();
        [DllImport("__Internal")] private static extern void GDPromoCore_Stop();
#endif

        /// <summary>False when the core is not in this build (Editor, or binaries not staged).</summary>
        public static bool Start(string appKey, string serverUrl, string playerId, string gamesJson, string callbackObject, bool verbose)
        {
            try
            {
#if UNITY_ANDROID && !UNITY_EDITOR
                using (var player = new AndroidJavaClass("com.unity3d.player.UnityPlayer"))
                using (var activity = player.GetStatic<AndroidJavaObject>("currentActivity"))
                using (var bridge = new AndroidJavaClass(BridgeClass))
                {
                    bridge.CallStatic("start", activity, appKey, serverUrl, playerId, gamesJson, callbackObject, verbose);
                }
                return true;
#elif UNITY_IOS && !UNITY_EDITOR
                return GDPromoCore_Start(appKey, serverUrl, playerId, gamesJson, callbackObject, verbose ? 1 : 0) != 0;
#else
                return false;
#endif
            }
            catch (Exception e)
            {
                Debug.LogWarning("[GDPromo] KMP core start failed: " + e.Message);
                return false;
            }
        }

        public static void SetLevel(int level)
        {
            try
            {
#if UNITY_ANDROID && !UNITY_EDITOR
                using (var bridge = new AndroidJavaClass(BridgeClass)) bridge.CallStatic("setLevel", level);
#elif UNITY_IOS && !UNITY_EDITOR
                GDPromoCore_SetLevel(level);
#endif
            }
            catch (Exception e)
            {
                Debug.LogWarning("[GDPromo] KMP setLevel failed: " + e.Message);
            }
        }

        public static string StateJson()
        {
            try
            {
#if UNITY_ANDROID && !UNITY_EDITOR
                using (var bridge = new AndroidJavaClass(BridgeClass)) return bridge.CallStatic<string>("getStateJson");
#elif UNITY_IOS && !UNITY_EDITOR
                return GDPromoCore_StateJson();
#else
                return null;
#endif
            }
            catch (Exception e)
            {
                Debug.LogWarning("[GDPromo] KMP state read failed: " + e.Message);
                return null;
            }
        }

        public static string Version()
        {
            try
            {
#if UNITY_ANDROID && !UNITY_EDITOR
                using (var bridge = new AndroidJavaClass(BridgeClass)) return bridge.CallStatic<string>("version");
#elif UNITY_IOS && !UNITY_EDITOR
                return GDPromoCore_Version();
#else
                return null;
#endif
            }
            catch (Exception)
            {
                return null;
            }
        }

        public static void Stop()
        {
            try
            {
#if UNITY_ANDROID && !UNITY_EDITOR
                using (var bridge = new AndroidJavaClass(BridgeClass)) bridge.CallStatic("stop");
#elif UNITY_IOS && !UNITY_EDITOR
                GDPromoCore_Stop();
#endif
            }
            catch (Exception e)
            {
                Debug.LogWarning("[GDPromo] KMP stop failed: " + e.Message);
            }
        }
    }

    /// <summary>Bridge payload v1 (see PromoStateJson.kt). Field names are the JSON keys.</summary>
    [Serializable]
    internal sealed class KmpState
    {
        public int v;
        public bool icon_visible;
        public string icon_position;
        public string experiment_id;
        public string variant;
        public long close_delay_ms;
        public string last_error;
        public long item_id;
        public string store_id;
        public string store_url;
        public long app_store_id;
        public string icon_url;
        public string creative_url;
        public string name;

        public static KmpState Parse(string json)
        {
            if (string.IsNullOrEmpty(json)) return null;
            try
            {
                var s = JsonUtility.FromJson<KmpState>(json);
                return s != null && s.v == 1 ? s : null; // unknown protocol version: ignore, never guess
            }
            catch (Exception)
            {
                return null;
            }
        }
    }
}
#endif
