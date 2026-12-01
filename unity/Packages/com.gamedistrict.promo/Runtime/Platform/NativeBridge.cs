using System;
using UnityEngine;

namespace GameDistrict.Promo
{
    internal static class NativeBridge
    {
        // Must match the <queries> list in the .aar manifest, or Android 11+ hides the package.
        public static readonly string[] PromotedPackages =
        {
            "com.example.game1",
            "com.example.game2",
            "com.example.game3",
            "com.example.game4"
        };

        private const string NativeClass = "com.gamedistrict.promo.GDPromoNative";

        public static string[] GetInstalledPackages()
        {
#if UNITY_ANDROID && !UNITY_EDITOR
            try
            {
                using (var native = new AndroidJavaClass(NativeClass))
                {
                    return native.CallStatic<string[]>("getInstalledPackages", CurrentActivity(), PromotedPackages) ?? new string[0];
                }
            }
            catch (Exception e)
            {
                PromoLog.Warn("installed check failed: " + e.Message);
                return new string[0];
            }
#else
            return new string[0];
#endif
        }

        public static bool OpenStore(string packageName, string storeUrl)
        {
            var webUrl = storeUrl ?? "https://play.google.com/store/apps/details?id=" + packageName;
#if UNITY_ANDROID && !UNITY_EDITOR
            try
            {
                using (var native = new AndroidJavaClass(NativeClass))
                {
                    return native.CallStatic<bool>("openStore", CurrentActivity(), packageName, webUrl);
                }
            }
            catch (Exception e)
            {
                PromoLog.Warn("open store failed: " + e.Message);
                return false;
            }
#else
            try
            {
                Application.OpenURL(webUrl);
                return true;
            }
            catch (Exception e)
            {
                PromoLog.Warn("open store failed: " + e.Message);
                return false;
            }
#endif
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
