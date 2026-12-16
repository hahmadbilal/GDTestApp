using System;
using UnityEngine;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Kmp;

namespace GameDistrict.Promo
{
    /// <summary>Chooses, holds and swaps the single backend behind the GDPromo facade.</summary>
    internal static class BackendHost
    {
        private static readonly Func<IPromoBackend> DefaultCSharpFactory = () => new CSharpBackend();
        private static readonly Func<IPromoBackend> DefaultKmpFactory = KmpBackend.CreateForDevice;

        private static bool _editorNoticeLogged;

        internal static Func<IPromoBackend> CSharpFactory = DefaultCSharpFactory;
        internal static Func<IPromoBackend> KmpFactory = DefaultKmpFactory;
        internal static bool? IsEditorOverride;

        public static IPromoBackend Current { get; private set; }

        public static IPromoBackend GetOrCreate()
        {
            if (Current != null) return Current;
            Current = Create(Choose());
            return Current;
        }

        internal static GDPromoBackend Choose()
        {
            var settings = GDPromoSettings.Current;
            var next = PlayerPrefs.GetString(BackendNext.Key, null);
            var isEditor = IsEditorOverride ?? Application.isEditor;
            var kind = BackendSelector.Resolve(settings.Backend, next, isEditor, out var editorFallback);
            if (editorFallback && !_editorNoticeLogged)
            {
                _editorNoticeLogged = true;
                Debug.Log("[GDPromo] " + BackendSelector.EditorNotice);
            }
            return kind;
        }

        private static IPromoBackend Create(GDPromoBackend kind)
        {
            if (kind == GDPromoBackend.Kmp)
            {
                var backend = KmpFactory();
                if (backend is KmpBackend kmp) kmp.FallbackRequested = FallBackToCSharp;
                return backend;
            }
            return CSharpFactory();
        }

        internal static void OnVerboseChanged(bool verbose)
        {
            if (Current is KmpBackend kmp) kmp.SetVerbose(verbose);
        }

        /// <summary>Replaces a failed KMP backend with the C# backend for the rest of the session.</summary>
        internal static void FallBackToCSharp()
        {
            if (!(Current is KmpBackend kmp)) return;
            try
            {
                kmp.Shutdown();
            }
            catch (Exception e)
            {
                PromoLog.Warn("KMP shutdown failed: " + e.Message);
            }

            PromoLog.Warn("using the C# backend for this session");
            Current = CSharpFactory();
            if (kmp.AppKey != null && kmp.ServerUrl != null) Current.Configure(kmp.AppKey, kmp.ServerUrl);
            Current.OnLevelChanged(GDPromo.Level);
        }

        /// <summary>Forgets the backend without stopping it (new play session; its objects are gone).</summary>
        internal static void Reset() => Current = null;

        internal static void ResetForTests()
        {
            var current = Current;
            Current = null;
            current?.Shutdown();
            CSharpFactory = DefaultCSharpFactory;
            KmpFactory = DefaultKmpFactory;
            IsEditorOverride = null;
            _editorNoticeLogged = false;
        }
    }
}
