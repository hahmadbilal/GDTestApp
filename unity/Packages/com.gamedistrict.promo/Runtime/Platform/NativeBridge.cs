using System;
using System.Collections.Generic;
using UnityEngine;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Model;
#if UNITY_IOS && !UNITY_EDITOR
using System.Runtime.InteropServices;
#endif

namespace GameDistrict.Promo.Platform
{
    internal enum StoreOpenResult
    {
        Failed,
        External,
        InAppSheet
    }

    internal readonly struct PromotedGame
    {
        public readonly string Package;
        public readonly string IosScheme;

        public PromotedGame(string package, string iosScheme)
        {
            Package = package;
            IosScheme = iosScheme;
        }
    }

    internal interface INativePlatform
    {
        string[] GetInstalledPackages();
        bool CanPromote(PromoItem item);
        StoreOpenResult OpenStore(PromoItem item, string callbackObject);
    }

    internal static class NativeBridge
    {
        // Used when GDPromoSettings lists no games. Android: these are the <queries> in the .aar manifest;
        // the build adds the settings list to the app manifest. iOS: the post-build step lists the schemes
        // in LSApplicationQueriesSchemes.
        public static readonly PromotedGame[] DefaultPromotedGames =
        {
            new PromotedGame("com.example.game1", "gdgame1"),
            new PromotedGame("com.example.game2", "gdgame2"),
            new PromotedGame("com.example.game3", "gdgame3"),
            new PromotedGame("com.example.game4", "gdgame4")
        };

        public static PromotedGame[] PromotedGames => GDPromoSettings.Current.EffectivePromotedGames();

        public static string[] PromotedPackages => Array.ConvertAll(PromotedGames, g => g.Package);

        private static readonly INativePlatform DevicePlatform = new DeviceNativePlatform();
        private static INativePlatform _platform;

        public static INativePlatform Platform
        {
            get => _platform ?? DevicePlatform;
            set => _platform = value;
        }

        public static string AppStoreUrl(long appStoreId) => "https://apps.apple.com/app/id" + appStoreId;

        public static bool CanPromote(PromoItem item) => Platform.CanPromote(item);

        public static string[] GetInstalledPackages() => Platform.GetInstalledPackages();

        public static StoreOpenResult OpenStore(PromoItem item, string callbackObject) => Platform.OpenStore(item, callbackObject);
    }

    internal sealed class DeviceNativePlatform : INativePlatform
    {
        private const string NativeClass = "com.gamedistrict.promo.GDPromoNative";

#if UNITY_IOS && !UNITY_EDITOR
        [DllImport("__Internal")]
        private static extern int GDPromo_CanOpenScheme(string scheme);

        [DllImport("__Internal")]
        private static extern int GDPromo_OpenAppStore(long appStoreId, string fallbackUrl, string callbackObject);
#endif

        public bool CanPromote(PromoItem item)
        {
#if UNITY_IOS
            return item.AppStoreId > 0;
#else
            return true;
#endif
        }

        public string[] GetInstalledPackages()
        {
#if UNITY_ANDROID && !UNITY_EDITOR
            try
            {
                using (var native = new AndroidJavaClass(NativeClass))
                {
                    return native.CallStatic<string[]>("getInstalledPackages", CurrentActivity(), NativeBridge.PromotedPackages) ?? new string[0];
                }
            }
            catch (Exception e)
            {
                PromoLog.Warn("installed check failed: " + e.Message);
                return new string[0];
            }
#elif UNITY_IOS && !UNITY_EDITOR
            var installed = new List<string>();
            foreach (var game in NativeBridge.PromotedGames)
            {
                try
                {
                    if (!string.IsNullOrEmpty(game.IosScheme) && GDPromo_CanOpenScheme(game.IosScheme) != 0) installed.Add(game.Package);
                }
                catch (Exception e)
                {
                    PromoLog.Warn("installed check failed for " + game.IosScheme + ": " + e.Message);
                }
            }
            return installed.ToArray();
#else
            return new string[0];
#endif
        }

        public StoreOpenResult OpenStore(PromoItem item, string callbackObject)
        {
#if UNITY_IOS && !UNITY_EDITOR
            try
            {
                var result = GDPromo_OpenAppStore(item.AppStoreId, NativeBridge.AppStoreUrl(item.AppStoreId), callbackObject);
                return result == 2 ? StoreOpenResult.InAppSheet : result == 1 ? StoreOpenResult.External : StoreOpenResult.Failed;
            }
            catch (Exception e)
            {
                PromoLog.Warn("open store failed: " + e.Message);
                return StoreOpenResult.Failed;
            }
#else
            var webUrl = item.StoreUrl ?? "https://play.google.com/store/apps/details?id=" + item.StoreId;
#if UNITY_ANDROID && !UNITY_EDITOR
            try
            {
                using (var native = new AndroidJavaClass(NativeClass))
                {
                    return native.CallStatic<bool>("openStore", CurrentActivity(), item.StoreId, webUrl) ? StoreOpenResult.External : StoreOpenResult.Failed;
                }
            }
            catch (Exception e)
            {
                PromoLog.Warn("open store failed: " + e.Message);
                return StoreOpenResult.Failed;
            }
#else
            try
            {
                Application.OpenURL(webUrl);
                return StoreOpenResult.External;
            }
            catch (Exception e)
            {
                PromoLog.Warn("open store failed: " + e.Message);
                return StoreOpenResult.Failed;
            }
#endif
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
