using System;
using UnityEngine;
#if UNITY_IOS && !UNITY_EDITOR
using System.Runtime.InteropServices;
#endif

namespace GameDistrict.Promo.Kmp
{
    /// <summary>C# to native calls of bridge protocol v1 (ADR-0005). Strings and ints only; the only JSON is the start options.</summary>
    internal interface INativeCore
    {
        bool Start(string appKey, string serverUrl, string optionsJson, string callbackObject);
        void SetLevel(int level);
        void SetVerbose(bool verbose);
        bool IconTapped();
        string StateJson();
        void Stop();
    }

    /// <summary>
    /// The shared Kotlin core: Android through com.gamedistrict.promo.UnityBridge, iOS through the C functions in
    /// GDPromoCoreBridge.mm. Elsewhere (Editor, desktop) every call is a no-op and Start returns false.
    /// </summary>
    internal sealed class DeviceNativeCore : INativeCore
    {
#if UNITY_ANDROID && !UNITY_EDITOR
        private const string BridgeClass = "com.gamedistrict.promo.UnityBridge";
#elif UNITY_IOS && !UNITY_EDITOR
        [DllImport("__Internal")] private static extern int GDPromoCore_Start(string appKey, string serverUrl, string optionsJson, string callbackObject);
        [DllImport("__Internal")] private static extern void GDPromoCore_SetLevel(int level);
        [DllImport("__Internal")] private static extern void GDPromoCore_SetVerbose(int verbose);
        [DllImport("__Internal")] private static extern int GDPromoCore_IconTapped();
        // string return: IL2CPP reads the UTF-8 and frees the malloc'd buffer.
        [DllImport("__Internal")] private static extern string GDPromoCore_StateJson();
        [DllImport("__Internal")] private static extern string GDPromoCore_Version();
        [DllImport("__Internal")] private static extern void GDPromoCore_Stop();
#endif

        public bool Start(string appKey, string serverUrl, string optionsJson, string callbackObject)
        {
            try
            {
#if UNITY_ANDROID && !UNITY_EDITOR
                using (var bridge = new AndroidJavaClass(BridgeClass))
                {
                    return bridge.CallStatic<bool>("start", CurrentActivity(), appKey, serverUrl, optionsJson, callbackObject);
                }
#elif UNITY_IOS && !UNITY_EDITOR
                return GDPromoCore_Start(appKey, serverUrl, optionsJson, callbackObject) != 0;
#else
                return false;
#endif
            }
            catch (Exception e)
            {
                Core.PromoLog.Warn("KMP core start failed: " + e.Message);
                return false;
            }
        }

        public void SetLevel(int level)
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
                Core.PromoLog.Warn("KMP setLevel failed: " + e.Message);
            }
        }

        public void SetVerbose(bool verbose)
        {
            try
            {
#if UNITY_ANDROID && !UNITY_EDITOR
                using (var bridge = new AndroidJavaClass(BridgeClass)) bridge.CallStatic("setVerbose", verbose);
#elif UNITY_IOS && !UNITY_EDITOR
                GDPromoCore_SetVerbose(verbose ? 1 : 0);
#endif
            }
            catch (Exception e)
            {
                Core.PromoLog.Warn("KMP setVerbose failed: " + e.Message);
            }
        }

        public bool IconTapped()
        {
            try
            {
#if UNITY_ANDROID && !UNITY_EDITOR
                using (var bridge = new AndroidJavaClass(BridgeClass)) return bridge.CallStatic<bool>("iconTapped");
#elif UNITY_IOS && !UNITY_EDITOR
                return GDPromoCore_IconTapped() != 0;
#else
                return false;
#endif
            }
            catch (Exception e)
            {
                Core.PromoLog.Warn("KMP iconTapped failed: " + e.Message);
                return false;
            }
        }

        public string StateJson()
        {
            try
            {
#if UNITY_ANDROID && !UNITY_EDITOR
                using (var bridge = new AndroidJavaClass(BridgeClass)) return bridge.CallStatic<string>("stateJson");
#elif UNITY_IOS && !UNITY_EDITOR
                return GDPromoCore_StateJson();
#else
                return null;
#endif
            }
            catch (Exception e)
            {
                Core.PromoLog.Warn("KMP stateJson failed: " + e.Message);
                return null;
            }
        }

        public string Version()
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

        public void Stop()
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
                Core.PromoLog.Warn("KMP stop failed: " + e.Message);
            }
        }

#if UNITY_ANDROID && !UNITY_EDITOR
        // Unity owns and caches this object; disposing it would break other plug-ins.
        private static AndroidJavaObject CurrentActivity()
        {
#if UNITY_2023_1_OR_NEWER
            return UnityEngine.Android.AndroidApplication.currentActivity;
#else
            if (_activity == null)
            {
                using (var player = new AndroidJavaClass("com.unity3d.player.UnityPlayer"))
                {
                    _activity = player.GetStatic<AndroidJavaObject>("currentActivity");
                }
            }
            return _activity;
#endif
        }

#if !UNITY_2023_1_OR_NEWER
        private static AndroidJavaObject _activity;
#endif
#endif
    }
}
