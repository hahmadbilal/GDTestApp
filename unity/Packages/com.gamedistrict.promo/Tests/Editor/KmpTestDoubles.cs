using System;
using System.Collections.Generic;
using UnityEngine;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Kmp;
using GameDistrict.Promo.Model;

namespace GameDistrict.Promo.Tests
{
    internal sealed class FakeNativeCore : INativeCore
    {
        public readonly List<string> Calls = new List<string>();
        public bool StartResult = true;
        public bool TapResult = true;
        public string LastAppKey;
        public string LastServerUrl;
        public string LastOptionsJson;
        public string LastCallbackObject;
        public int LastLevel = -1;
        public bool? LastVerbose;

        public bool Start(string appKey, string serverUrl, string optionsJson, string callbackObject)
        {
            Calls.Add("start");
            LastAppKey = appKey;
            LastServerUrl = serverUrl;
            LastOptionsJson = optionsJson;
            LastCallbackObject = callbackObject;
            return StartResult;
        }

        public void SetLevel(int level)
        {
            Calls.Add("setLevel");
            LastLevel = level;
        }

        public void SetVerbose(bool verbose)
        {
            Calls.Add("setVerbose");
            LastVerbose = verbose;
        }

        public bool IconTapped()
        {
            Calls.Add("iconTapped");
            return TapResult;
        }

        public string StateJson()
        {
            Calls.Add("stateJson");
            return null;
        }

        public void Stop() => Calls.Add("stop");

        public int Count(string call) => Calls.FindAll(c => c == call).Count;
    }

    internal sealed class FakeIconPresenter : IIconPresenter
    {
        public event Action Tapped;
        public bool IsVisible { get; private set; }
        public string Path;
        public IconPosition Position;
        public int ShowCount;
        public bool Disposed;

        public void Show(string iconPath, IconPosition position)
        {
            IsVisible = true;
            Path = iconPath;
            Position = position;
            ShowCount++;
        }

        public void Hide()
        {
            IsVisible = false;
            Path = null;
        }

        public void Dispose() => Disposed = true;

        public void Tap() => Tapped?.Invoke();
    }

    internal sealed class MemoryKeyValueStore : IKeyValueStore
    {
        public readonly Dictionary<string, string> Values = new Dictionary<string, string>();

        public string GetString(string key, string fallback) => Values.TryGetValue(key, out var v) ? v : fallback;

        public void SetString(string key, string value) => Values[key] = value;

        public void Save()
        {
        }
    }

    internal sealed class FakeBackend : IPromoBackend
    {
        public readonly List<string> Calls = new List<string>();
        public string AppKey;
        public string ServerUrl;
        public int Level = -1;
        public bool Open;

        public void Configure(string appKey, string serverUrl)
        {
            Calls.Add("configure");
            AppKey = appKey;
            ServerUrl = serverUrl;
        }

        public void OnLevelChanged(int level)
        {
            Calls.Add("level");
            Level = level;
        }

        public bool IsFullscreenOpen => Open;

        public void Shutdown() => Calls.Add("shutdown");
    }

    /// <summary>Saves and restores the real PlayerPrefs keys a test touches, so the editor's values survive.</summary>
    internal sealed class PlayerPrefsGuard
    {
        private readonly Dictionary<string, string> _saved = new Dictionary<string, string>();

        public PlayerPrefsGuard(params string[] keys)
        {
            foreach (var key in keys)
            {
                _saved[key] = PlayerPrefs.HasKey(key) ? PlayerPrefs.GetString(key) : null;
                PlayerPrefs.DeleteKey(key);
            }
        }

        public void Restore()
        {
            foreach (var pair in _saved)
            {
                if (pair.Value == null) PlayerPrefs.DeleteKey(pair.Key);
                else PlayerPrefs.SetString(pair.Key, pair.Value);
            }
            PlayerPrefs.Save();
        }
    }
}
