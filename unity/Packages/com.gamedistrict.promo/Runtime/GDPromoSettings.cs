using System;
using System.Collections.Generic;
using UnityEngine;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Platform;

namespace GameDistrict.Promo
{
    /// <summary>Which implementation runs behind <see cref="GDPromo"/>. Game code is the same for both.</summary>
    public enum GDPromoBackend
    {
        /// <summary>The C# implementation that ships today.</summary>
        CSharp = 0,

        /// <summary>The shared Kotlin core through the native bridge. The Editor still runs the C# backend.</summary>
        Kmp = 1
    }

    /// <summary>A game this game may promote: its Android package and its iOS URL scheme.</summary>
    [Serializable]
    public sealed class GDPromoPromotedGame
    {
        public string Package;
        public string IosScheme;
    }

    /// <summary>
    /// Build settings for the plug-in. Create one with Assets > Create > GDPromo > Settings and keep it in a
    /// Resources folder named exactly "GDPromoSettings". Without it the defaults below are used.
    /// </summary>
    [CreateAssetMenu(fileName = ResourceName, menuName = "GDPromo/Settings")]
    public sealed class GDPromoSettings : ScriptableObject
    {
        public const string ResourceName = "GDPromoSettings";

        [SerializeField] private GDPromoBackend backend = GDPromoBackend.CSharp;

        [Tooltip("Games this build may promote. The build adds them to the Android <queries> and the iOS LSApplicationQueriesSchemes (at most 50).")]
        [SerializeField] private List<GDPromoPromotedGame> promotedGames = new List<GDPromoPromotedGame>();

        private static GDPromoSettings _loaded;

        public GDPromoBackend Backend
        {
            get => backend;
            set => backend = value;
        }

        public List<GDPromoPromotedGame> PromotedGames => promotedGames ?? (promotedGames = new List<GDPromoPromotedGame>());

        /// <summary>Tests set this to use their own settings.</summary>
        internal static GDPromoSettings Override { get; set; }

        internal static GDPromoSettings Current
        {
            get
            {
                if (Override != null) return Override;
                if (_loaded == null) _loaded = Load();
                return _loaded;
            }
        }

        internal static GDPromoSettings Load()
        {
            GDPromoSettings settings = null;
            try
            {
                settings = Resources.Load<GDPromoSettings>(ResourceName);
            }
            catch (Exception e)
            {
                PromoLog.Warn("could not load " + ResourceName + ": " + e.Message);
            }

            if (settings != null) return settings;
            settings = CreateInstance<GDPromoSettings>();
            settings.hideFlags = HideFlags.HideAndDontSave;
            return settings;
        }

        internal static void ResetCache() => _loaded = null;

        /// <summary>The configured games with a usable package name; the built-in list when none are configured.</summary>
        internal PromotedGame[] EffectivePromotedGames()
        {
            var games = new List<PromotedGame>();
            foreach (var game in PromotedGames)
            {
                if (game == null) continue;
                var package = (game.Package ?? string.Empty).Trim();
                if (!ResponseParser.IsValidPackageName(package)) continue;
                var scheme = string.IsNullOrWhiteSpace(game.IosScheme) ? null : game.IosScheme.Trim();
                games.Add(new PromotedGame(package, scheme));
            }

            return games.Count > 0 ? games.ToArray() : (PromotedGame[])NativeBridge.DefaultPromotedGames.Clone();
        }
    }
}
