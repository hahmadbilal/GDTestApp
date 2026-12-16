using System;
using System.Collections.Generic;
using UnityEngine;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Model;

namespace GameDistrict.Promo.Kmp
{
    /// <summary>
    /// The shared Kotlin core behind the GDPromo facade (bridge protocol v1, ADR-0005). The core owns the logic
    /// and the full-screen; this class forwards calls, draws the icon and applies the core's messages.
    /// </summary>
    internal sealed class KmpBackend : IPromoBackend
    {
        public const string CallbackObject = "GDPromo";
        public const int ProtocolVersion = 1;

        private const string PlayerKey = "gdpromo.player_id";

        private readonly INativeCore _core;
        private readonly IIconPresenter _icon;
        private readonly IKeyValueStore _prefs;
        private GameObject _owner;

        private bool _started;
        private bool _stopped;
        private bool _fullscreenOpen;

        public KmpBackend(INativeCore core, IIconPresenter icon, IKeyValueStore prefs)
        {
            _core = core;
            _icon = icon;
            _prefs = prefs;
            if (_icon != null) _icon.Tapped += OnIconTapped;
        }

        /// <summary>Set by the host: replaces this backend with the C# one for the session.</summary>
        internal Action FallbackRequested { get; set; }

        /// <summary>Exceptions caught inside message handlers (tests check it stays 0 for valid messages).</summary>
        internal int HandlerFailures { get; private set; }

        internal string AppKey { get; private set; }

        internal string ServerUrl { get; private set; }

        public bool IsFullscreenOpen => _fullscreenOpen;

        /// <summary>The device backend: the "GDPromo" message target, the uGUI icon and the native core.</summary>
        public static IPromoBackend CreateForDevice()
        {
            var go = new GameObject(CallbackObject);
            if (Application.isPlaying) UnityEngine.Object.DontDestroyOnLoad(go);
            var receiver = go.AddComponent<KmpMessageReceiver>();
            var core = new DeviceNativeCore();
            PromoLog.Info("KMP core " + (core.Version() ?? "unavailable"));
            var backend = new KmpBackend(core, new PromoViewIconPresenter(go.transform), new PlayerPrefsStore()) { _owner = go };
            receiver.Backend = backend;
            return backend;
        }

        public void Configure(string appKey, string serverUrl)
        {
            if (_stopped) return;
            var url = GDPromoRunner.NormalizeUrl(serverUrl);
            if (url == null)
            {
                PromoLog.Warn("Init ignored: server URL must start with http:// or https:// (got '" + serverUrl + "')");
                return;
            }

            appKey = appKey ?? string.Empty;
            if (_started && appKey == AppKey && url == ServerUrl) return;

            if (_started)
            {
                _core.Stop();
                _started = false;
                _icon?.Hide();
                SetClosed();
            }

            AppKey = appKey;
            ServerUrl = url;
            var options = BridgeOptions.Build(PromoLog.Verbose, _prefs, BridgeOptions.LegacyEventsPath, GDPromoSettings.Current.EffectivePromotedGames());
            if (!_core.Start(appKey, url, options, CallbackObject))
            {
                PromoLog.Warn("KMP core is not in this build");
                FallBack();
                return;
            }

            _started = true;
            _core.SetLevel(GDPromo.Level);
            PromoLog.Info("KMP core started for " + url);
        }

        public void OnLevelChanged(int level)
        {
            if (_started && !_stopped) _core.SetLevel(level);
        }

        public void SetVerbose(bool verbose)
        {
            if (_started && !_stopped) _core.SetVerbose(verbose);
        }

        public void Shutdown()
        {
            if (_stopped) return;
            _stopped = true;
            _started = false;
            TryRun(_core.Stop, "stop");
            TryRun(() => _icon?.Dispose(), "icon dispose");
            SetClosed();
            if (_owner != null)
            {
                if (Application.isPlaying) UnityEngine.Object.Destroy(_owner);
                else UnityEngine.Object.DestroyImmediate(_owner);
                _owner = null;
            }
        }

        /// <summary>Applies one native → C# envelope. Never throws; unknown types and keys are ignored.</summary>
        public void HandleMessage(string json)
        {
            if (_stopped) return;
            try
            {
                if (!(BridgeJson.Parse(json) is Dictionary<string, object> message))
                {
                    PromoLog.Info("unreadable core message ignored");
                    return;
                }

                if (!BridgeJson.TryGetNumber(message, "v", out var version) || version != ProtocolVersion)
                {
                    PromoLog.Warn("BRIDGE_VERSION_MISMATCH: core sent protocol " +
                                  (message.TryGetValue("v", out var v) && v != null ? v.ToString() : "none") + ", expected " + ProtocolVersion);
                    FallBack();
                    return;
                }

                switch (BridgeJson.GetString(message, "type"))
                {
                    case "state": OnState(message); break;
                    case "opened": OnOpened(); break;
                    case "closed": SetClosed(); break;
                    case "identity": OnIdentity(message); break;
                    case "backend": OnBackend(message); break;
                }
            }
            catch (Exception e)
            {
                HandlerFailures++;
                PromoLog.Warn("core message failed: " + e.Message);
            }
        }

        private void OnState(Dictionary<string, object> message)
        {
            if (_icon == null) return;
            var path = BridgeJson.GetString(message, "icon_path");
            if (BridgeJson.GetBool(message, "icon_visible") && !string.IsNullOrEmpty(path))
            {
                _icon.Show(path, ResponseParser.ParsePosition(BridgeJson.GetString(message, "icon_position")));
            }
            else
            {
                _icon.Hide();
            }
        }

        private void OnOpened()
        {
            if (_fullscreenOpen) return;
            _fullscreenOpen = true;
            _icon?.Hide();
            GDPromo.RaiseOpened();
        }

        private void SetClosed()
        {
            if (!_fullscreenOpen) return;
            _fullscreenOpen = false;
            GDPromo.RaiseClosed();
        }

        // PlayerPrefs stays the identity source both backends read (FR-72).
        private void OnIdentity(Dictionary<string, object> message)
        {
            var player = BridgeJson.GetString(message, "player");
            if (string.IsNullOrEmpty(player)) return;
            _prefs.SetString(PlayerKey, player);
            var experiment = BridgeJson.GetString(message, "experiment_id");
            if (experiment != null) _prefs.SetString(VariantAssigner.ExperimentKey, experiment);
            var variant = BridgeJson.GetString(message, "variant");
            if (variant != null) _prefs.SetString(VariantAssigner.VariantKey, variant);
            _prefs.Save();
        }

        private void OnBackend(Dictionary<string, object> message)
        {
            var next = BridgeJson.GetString(message, "next_launch");
            if (BackendNext.Write(_prefs, next)) PromoLog.Info("next launch uses the " + next + " backend");
        }

        private void OnIconTapped()
        {
            if (_stopped) return;
            TryRun(() => _core.IconTapped(), "icon tap");
        }

        private void FallBack()
        {
            Shutdown();
            TryRun(() => FallbackRequested?.Invoke(), "fallback");
        }

        private void TryRun(Action action, string what)
        {
            try
            {
                action();
            }
            catch (Exception e)
            {
                PromoLog.Warn("KMP " + what + " failed: " + e.Message);
            }
        }
    }
}
