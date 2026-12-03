using UnityEngine;

namespace GameDistrict.Promo.Core
{
    internal interface IKeyValueStore
    {
        string GetString(string key, string fallback);
        void SetString(string key, string value);
        void Save();
    }

    internal sealed class PlayerPrefsStore : IKeyValueStore
    {
        public string GetString(string key, string fallback) => PlayerPrefs.GetString(key, fallback);

        public void SetString(string key, string value) => PlayerPrefs.SetString(key, value);

        public void Save() => PlayerPrefs.Save();
    }
}
