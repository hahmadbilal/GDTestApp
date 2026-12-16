using System;
using System.Collections;
using System.Collections.Generic;
using System.IO;
using UnityEngine;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Events;
using GameDistrict.Promo.Model;
using GameDistrict.Promo.Net;
using GameDistrict.Promo.Platform;
using GameDistrict.Promo.UI;

namespace GameDistrict.Promo
{
    [AddComponentMenu("")]
    internal sealed class GDPromoRunner : MonoBehaviour
    {
        private const float MaxRetrySeconds = 900f;
        private const string PlayerIdKey = "gdpromo.player_id";
        private const string RunnerObjectName = "GDPromo";

        private static GDPromoRunner _instance;

        internal static int PromoTimeoutSeconds { get; set; } = 5;

        internal static IClock ClockOverride { get; set; }

        internal static float FetchWatchdogSeconds { get; set; } = 30f;

        private readonly IKeyValueStore _prefs = new PlayerPrefsStore();
        private readonly ImageCache _images = new ImageCache();
        private readonly System.Random _random = new System.Random();

        private IClock _clock;
        private string _appKey;
        private string _serverUrl;
        private string _playerId;
        private SessionTracker _session;
        private VariantAssigner _assigner;
        private EventQueue _queue;
        private EventSender _sender;
        private PromoView _view;
        private Coroutine _senderRoutine;

        private PromoSettings _settings;
        private PromoSettings _pendingSettings;
        private float _settingsExpireAt;
        private Assignment _assignment = Assignment.None;
        private HashSet<string> _installed = new HashSet<string>();

        private PromoItem _readyItem;
        private Texture2D _readyIcon;
        private Texture2D _readyCreative;
        private int _loadGeneration;

        private bool _fetching;
        private int _fetchGeneration;
        private float _fetchStartedAt;
        private float _nextFetchAt;
        private int _fetchFailures;
        private int _retrySeconds = ResponseParser.DefaultRetrySeconds;

        private bool _fullscreenOpen;
        private PromoItem _fullscreenItem;
        private bool _storeSheetOpen;
        private long _iconSeenItemId = long.MinValue;
        private bool _iconWasVisible;
        private readonly HashSet<string> _reportedErrors = new HashSet<string>();

        public static GDPromoRunner Instance => _instance;

        public bool IsFullscreenOpen => _fullscreenOpen;

        public static GDPromoRunner GetOrCreate()
        {
            if (_instance != null) return _instance;
            var go = new GameObject(RunnerObjectName);
            if (Application.isPlaying) DontDestroyOnLoad(go);
            _instance = go.AddComponent<GDPromoRunner>();
            _instance.Setup();
            return _instance;
        }

        // Safe to call again: a new key or URL refetches now, the same values are a no-op.
        public void Configure(string appKey, string serverUrl)
        {
            var url = NormalizeUrl(serverUrl);
            if (url == null)
            {
                PromoLog.Warn("Init ignored: server URL must start with http:// or https:// (got '" + serverUrl + "')");
                return;
            }

            if (appKey == _appKey && url == _serverUrl) return;

            var serverChanged = _serverUrl != null;
            _appKey = appKey ?? string.Empty;
            _serverUrl = url;
            _fetchFailures = 0;
            _nextFetchAt = 0f;
            _sender.RetrySoon();
            if (serverChanged)
            {
                _reportedErrors.Clear();
                _settings = null;
                _pendingSettings = null;
                ClearReadyItem();
            }
            PromoLog.Info("configured for " + _serverUrl);
        }

        internal static void ResetForTests()
        {
            if (_instance != null)
            {
                var go = _instance.gameObject;
                _instance = null;
                DestroyImmediate(go);
            }

            PlayerPrefs.DeleteKey(PlayerIdKey);
            PlayerPrefs.DeleteKey(VariantAssigner.ExperimentKey);
            PlayerPrefs.DeleteKey(VariantAssigner.VariantKey);
            PlayerPrefs.Save();
            try
            {
                File.Delete(EventQueuePath);
                File.Delete(EventQueuePath + ".tmp");
            }
            catch (IOException)
            {
            }
            GDPromo.ResetStatics();
        }

        internal bool IsIconVisible => _view != null && _view.IsIconVisible;

        internal IconPosition IconPosition => _assignment.IconPosition;

        internal int QueuedEventCount => _queue.Count;

        internal void TapIcon() => OpenFullscreen();

        internal void TapInstall() => OnInstall();

        internal void TapClose() => OnClose();

        internal void SimulatePause(bool paused) => OnApplicationPause(paused);

        internal void RefreshNow()
        {
            _fetchFailures = 0;
            _nextFetchAt = 0f;
            _sender.RetrySoon();
        }

        private static string EventQueuePath => Path.Combine(Application.persistentDataPath, "gdpromo", "events.json");

        public void OnLevelChanged()
        {
            RefreshIcon();
        }

        private void Setup()
        {
            _clock = ClockOverride ?? new SystemClock();
            _playerId = LoadOrCreatePlayerId();
            _session = new SessionTracker(_clock);
            _assigner = new VariantAssigner(_prefs);
            _queue = new EventQueue(new FileEventStorage(EventQueuePath));
            _sender = new EventSender(_queue, () => _serverUrl == null ? null : _serverUrl + "/v1/events", () => _settings == null || _settings.Enabled);
            _view = PromoView.Create(transform);
            _view.IconTapped += OpenFullscreen;
            _view.InstallTapped += OnInstall;
            _view.CloseTapped += OnClose;
        }

        private void OnEnable()
        {
            StartSender();
        }

        private void Start()
        {
            StartSender();
        }

        private void OnDisable()
        {
            if (_senderRoutine != null) StopCoroutine(_senderRoutine);
            _senderRoutine = null;
        }

        private void StartSender()
        {
            if (_sender != null && _senderRoutine == null) _senderRoutine = StartCoroutine(_sender.Run());
        }

        private void OnDestroy()
        {
            if (_instance == this) _instance = null;
            _images.KeepOnly(new string[0]);
        }

        private void Update()
        {
            try
            {
                if (_serverUrl == null) return;

                var now = Time.realtimeSinceStartup;
                if (_fetching && now - _fetchStartedAt > FetchWatchdogSeconds) _fetching = false;
                if (!_fetching && now >= _nextFetchAt) StartCoroutine(Fetch());

                if (_settings != null && now >= _settingsExpireAt)
                {
                    PromoLog.Info("last good answer expired");
                    _settings = null;
                    ClearReadyItem();
                }

                RefreshIcon();
                HandleBackButton();
            }
            catch (Exception e)
            {
                PromoLog.Warn("update failed: " + e.Message);
            }
        }

        private void OnApplicationPause(bool paused)
        {
            try
            {
                if (paused)
                {
                    _session.OnBackground();
                    return;
                }

                _sender.RetrySoon();
                if (_session.OnForeground())
                {
                    PromoLog.Info("new session " + _session.SessionNumber);
                    _reportedErrors.Clear();
                    _nextFetchAt = 0f;
                }
            }
            catch (Exception e)
            {
                PromoLog.Warn("pause handling failed: " + e.Message);
            }
        }

        private IEnumerator Fetch()
        {
            var generation = ++_fetchGeneration;
            _fetching = true;
            _fetchStartedAt = Time.realtimeSinceStartup;
            var url = _serverUrl;

            string body = null;
            try
            {
                var installed = NativeBridge.GetInstalledPackages();
                _installed = new HashSet<string>(installed);
                body = JsonUtility.ToJson(new PromoRequestDto
                {
                    app_key = _appKey,
                    player = _playerId,
                    installed = installed,
                    level = GDPromo.Level
                });
            }
            catch (Exception e)
            {
                PromoLog.Warn("could not build request: " + e.Message);
            }

            HttpResult result = null;
            if (body != null) yield return PromoHttp.PostJson(url + "/v1/promo", body, PromoTimeoutSeconds, r => result = r);

            try
            {
                // A fetch the watchdog gave up on may still answer; its answer is older than the one that replaced it.
                if (generation == _fetchGeneration && url == _serverUrl) HandleFetchResult(result);
            }
            catch (Exception e)
            {
                PromoLog.Warn("could not apply answer: " + e.Message);
                ScheduleRetry();
            }
            finally
            {
                if (generation == _fetchGeneration) _fetching = false;
            }
        }

        private void HandleFetchResult(HttpResult result)
        {
            if (result == null || !result.Ok)
            {
                PromoLog.Info("promo request failed: " + (result == null ? "no request" : result.Status + " " + result.Error));
                TrackError(ErrorReasons.ForFetch(result), null);
                ScheduleRetry();
                return;
            }

            if (!ResponseParser.TryParse(result.Body, out var settings, out var error))
            {
                PromoLog.Info("promo answer rejected: " + error);
                TrackError(ErrorReasons.BadAnswer, null);
                ScheduleRetry();
                return;
            }

            ApplyBackendFlag(settings);
            _fetchFailures = 0;
            _retrySeconds = settings.RetrySeconds;
            _nextFetchAt = Time.realtimeSinceStartup + settings.RefreshSeconds;
            // One missed refresh is tolerated before the last good answer stops being shown.
            _settingsExpireAt = Time.realtimeSinceStartup + settings.RefreshSeconds * 2f + PromoTimeoutSeconds;

            // The kill switch closes an open promo at once; other changes wait until it closes.
            if (_fullscreenOpen && settings.Enabled) _pendingSettings = settings;
            else ApplySettings(settings);
        }

        // Remote rollback (ADR-0008): the answer picks the backend for the next launch in Kmp builds.
        private void ApplyBackendFlag(PromoSettings settings)
        {
            try
            {
                if (BackendNext.ApplyLegacyFlag(_prefs, settings.LegacyBackend, GDPromoSettings.Current.Backend))
                {
                    PromoLog.Info("next launch uses the " + (settings.LegacyBackend ? "C#" : "KMP") + " backend");
                }
            }
            catch (Exception e)
            {
                PromoLog.Warn("could not store the backend choice: " + e.Message);
            }
        }

        private void ScheduleRetry()
        {
            _fetchFailures++;
            var delay = Backoff.Delay(_retrySeconds, _fetchFailures, MaxRetrySeconds, _random);
            _nextFetchAt = Time.realtimeSinceStartup + delay;
            PromoLog.Info("next promo request in " + delay.ToString("0") + "s");
        }

        private void ApplySettings(PromoSettings settings)
        {
            _settings = settings;
            if (!settings.Enabled)
            {
                _assignment = Assignment.None;
                ClearReadyItem();
                return;
            }

            _assignment = _assigner.Resolve(settings.Experiment, _playerId);

            var item = PickItem(settings);
            if (!settings.Show || item == null)
            {
                ClearReadyItem();
                return;
            }

            if (_readyItem != null && SameContent(_readyItem, item))
            {
                _readyItem = item;
                return;
            }

            StartCoroutine(LoadItem(item));
        }

        private PromoItem PickItem(PromoSettings settings)
        {
            foreach (var item in settings.Items)
            {
                if (!_installed.Contains(item.StoreId) && NativeBridge.CanPromote(item)) return item;
            }
            return null;
        }

        private IEnumerator LoadItem(PromoItem item)
        {
            var generation = ++_loadGeneration;
            Texture2D icon = null;
            Texture2D creative = null;
            yield return _images.Load(item.IconUrl, t => icon = t);
            if (generation != _loadGeneration) yield break;
            if (icon != null) yield return _images.Load(item.CreativeUrl, t => creative = t);
            if (generation != _loadGeneration) yield break;

            if (icon == null || creative == null)
            {
                PromoLog.Info("promo pictures could not be loaded; nothing will be shown");
                ClearReadyItem();
                TrackError(ErrorReasons.MissingImages, item);
                yield break;
            }

            _readyItem = item;
            _readyIcon = icon;
            _readyCreative = creative;
            _images.KeepOnly(new[] { item.IconUrl, item.CreativeUrl });
            RefreshIcon();
        }

        private void ClearReadyItem()
        {
            _loadGeneration++;
            _readyItem = null;
            _readyIcon = null;
            _readyCreative = null;
            if (_view.IsIconVisible) _view.HideIcon();
            _iconWasVisible = false;
            if (_fullscreenOpen)
            {
                _pendingSettings = null;
                CloseFullscreen();
            }
            _images.KeepOnly(new string[0]);
        }

        private bool ShouldShowIcon()
        {
            return _settings != null
                   && _settings.WantsPromo
                   && _readyItem != null && _readyIcon != null && _readyCreative != null
                   && !_fullscreenOpen
                   && GDPromo.Level >= _settings.IconAfterLevel
                   && _session.CanShowFullscreen(_settings.MaxFullscreenPerSession);
        }

        private void RefreshIcon()
        {
            if (_view == null) return;
            if (!ShouldShowIcon())
            {
                if (_view.IsIconVisible) _view.HideIcon();
                _iconWasVisible = false;
                return;
            }

            _view.ShowIcon(_readyIcon, _assignment.IconPosition);
            if (!_iconWasVisible || _iconSeenItemId != _readyItem.Id)
            {
                _iconWasVisible = true;
                _iconSeenItemId = _readyItem.Id;
                Track(EventTypes.Seen, _readyItem, Placements.Icon);
            }
        }

        private void OpenFullscreen()
        {
            if (!ShouldShowIcon()) return;

            _fullscreenOpen = true;
            _fullscreenItem = _readyItem;
            _session.RecordFullscreen();
            _view.HideIcon();
            _iconWasVisible = false;
            _view.ShowFullscreen(_readyCreative, _settings.CloseDelaySeconds);
            Track(EventTypes.Seen, _fullscreenItem, Placements.Fullscreen);
            GDPromo.RaiseOpened();
        }

        private void OnInstall()
        {
            if (!_fullscreenOpen || _fullscreenItem == null) return;
            var item = _fullscreenItem;
            Track(EventTypes.Tapped, item, Placements.Fullscreen);
            if (NativeBridge.OpenStore(item, RunnerObjectName) == StoreOpenResult.InAppSheet)
            {
                // The App Store sheet sits over the game, so the promo stays open until the sheet is dismissed.
                _storeSheetOpen = true;
                _view.HideFullscreen();
                return;
            }
            CloseFullscreen();
        }

        // Called by GDPromoNative.mm through UnitySendMessage.
        private void OnStoreSheetClosed(string unused)
        {
            if (_storeSheetOpen) CloseFullscreen();
        }

        private void OnClose()
        {
            if (!_fullscreenOpen || _storeSheetOpen || !_view.CloseAvailable) return;
            Track(EventTypes.Closed, _fullscreenItem, Placements.Fullscreen);
            CloseFullscreen();
        }

        private void CloseFullscreen()
        {
            if (!_fullscreenOpen) return;
            _fullscreenOpen = false;
            _fullscreenItem = null;
            _storeSheetOpen = false;
            _view.HideFullscreen();
            GDPromo.RaiseClosed();

            if (_pendingSettings != null)
            {
                var pending = _pendingSettings;
                _pendingSettings = null;
                ApplySettings(pending);
            }
        }

        private void HandleBackButton()
        {
#if ENABLE_LEGACY_INPUT_MANAGER
            if (_fullscreenOpen && _view.CloseAvailable && Input.GetKeyDown(KeyCode.Escape)) OnClose();
#endif
        }

        private void Track(string type, PromoItem item, string placement)
        {
            if (item == null) return;
            _queue.Enqueue(new PromoEvent
            {
                app_key = _appKey,
                player = _playerId,
                type = type,
                target_id = item.Id,
                experiment_id = _assignment.ExperimentId,
                variant = _assignment.VariantName,
                event_id = Guid.NewGuid().ToString(),
                ts = _clock.UnixSeconds,
                placement = placement
            });
            PromoLog.Info("event " + type + " (" + placement + ") for item " + item.Id);
        }

        // Each reason is sent once per session so a failing server is not flooded by every retry.
        private void TrackError(string reason, PromoItem item)
        {
            if (string.IsNullOrEmpty(reason) || !_reportedErrors.Add(reason)) return;
            _queue.Enqueue(new PromoEvent
            {
                app_key = _appKey,
                player = _playerId,
                type = EventTypes.Error,
                target_id = item == null ? 0 : item.Id,
                experiment_id = _assignment.ExperimentId,
                variant = _assignment.VariantName,
                event_id = Guid.NewGuid().ToString(),
                ts = _clock.UnixSeconds,
                reason = reason
            });
            PromoLog.Info("event error (" + reason + ")");
        }

        private static bool SameContent(PromoItem a, PromoItem b)
        {
            return a.Id == b.Id && a.IconUrl == b.IconUrl && a.CreativeUrl == b.CreativeUrl;
        }

        private string LoadOrCreatePlayerId()
        {
            var id = _prefs.GetString(PlayerIdKey, null);
            if (!string.IsNullOrEmpty(id)) return id;
            id = Guid.NewGuid().ToString();
            _prefs.SetString(PlayerIdKey, id);
            _prefs.Save();
            return id;
        }

        internal static string NormalizeUrl(string url)
        {
            if (string.IsNullOrEmpty(url)) return null;
            url = url.Trim().TrimEnd('/');
            if (!Uri.TryCreate(url, UriKind.Absolute, out var uri)) return null;
            return uri.Scheme == Uri.UriSchemeHttp || uri.Scheme == Uri.UriSchemeHttps ? url : null;
        }
    }
}
