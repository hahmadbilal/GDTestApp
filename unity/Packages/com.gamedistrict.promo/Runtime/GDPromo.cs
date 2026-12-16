using System;
using UnityEngine;
using GameDistrict.Promo.Core;

namespace GameDistrict.Promo
{
    /// <summary>
    /// Game-facing API. Every call returns immediately, never throws and never waits on the network.
    /// Call from the Unity main thread.
    /// </summary>
    public static class GDPromo
    {
        private static int _level;

        /// <summary>Raised when the full-screen promo opens. Pause gameplay and audio here.</summary>
        public static event Action OnPromoOpened;

        /// <summary>Raised when the full-screen promo closes, by Close, Install or the server switching it off.</summary>
        public static event Action OnPromoClosed;

        /// <summary>The last value passed to <see cref="SetLevel"/>, or 0.</summary>
        public static int Level => _level;

        /// <summary>True while the full-screen promo is on screen.</summary>
        public static bool IsPromoOpen
        {
            get
            {
                try
                {
                    var backend = BackendHost.Current;
                    if (backend != null) return backend.IsFullscreenOpen;
                    var runner = GDPromoRunner.Instance;
                    return runner != null && runner.IsFullscreenOpen;
                }
                catch (Exception e)
                {
                    PromoLog.Warn("IsPromoOpen failed: " + e.Message);
                    return false;
                }
            }
        }

        /// <summary>Writes plug-in diagnostics to the Unity log. Warnings are always logged.</summary>
        public static bool VerboseLogging
        {
            get => PromoLog.Verbose;
            set
            {
                PromoLog.Verbose = value;
                try
                {
                    BackendHost.OnVerboseChanged(value);
                }
                catch (Exception e)
                {
                    PromoLog.Warn("VerboseLogging failed: " + e.Message);
                }
            }
        }

        /// <summary>
        /// Starts the plug-in. Safe to call more than once: calling again with a different
        /// key or server URL switches to it and asks the server right away.
        /// </summary>
        public static void Init(string appKey, string serverUrl)
        {
            try
            {
                BackendHost.GetOrCreate().Configure(appKey, serverUrl);
            }
            catch (Exception e)
            {
                PromoLog.Warn("Init failed: " + e.Message);
            }
        }

        /// <summary>Call whenever the player's level changes. Works before <see cref="Init"/> too.</summary>
        public static void SetLevel(int level)
        {
            _level = level;
            try
            {
                var backend = BackendHost.Current;
                if (backend != null)
                {
                    backend.OnLevelChanged(level);
                    return;
                }
                var runner = GDPromoRunner.Instance;
                if (runner != null) runner.OnLevelChanged();
            }
            catch (Exception e)
            {
                PromoLog.Warn("SetLevel failed: " + e.Message);
            }
        }

        internal static void RaiseOpened() => Raise(OnPromoOpened, nameof(OnPromoOpened));

        internal static void RaiseClosed() => Raise(OnPromoClosed, nameof(OnPromoClosed));

        // Each handler runs on its own so one failing game handler cannot stop the others or the plug-in.
        private static void Raise(Action action, string name)
        {
            if (action == null) return;
            foreach (var handler in action.GetInvocationList())
            {
                try
                {
                    ((Action)handler)();
                }
                catch (Exception e)
                {
                    PromoLog.Warn(name + " handler threw: " + e);
                }
            }
        }

        // Keeps statics clean when the editor's "Enter Play Mode Options" skips domain reload.
        [RuntimeInitializeOnLoadMethod(RuntimeInitializeLoadType.SubsystemRegistration)]
        internal static void ResetStatics()
        {
            _level = 0;
            OnPromoOpened = null;
            OnPromoClosed = null;
            BackendHost.Reset();
            GDPromoSettings.ResetCache();
        }
    }
}
