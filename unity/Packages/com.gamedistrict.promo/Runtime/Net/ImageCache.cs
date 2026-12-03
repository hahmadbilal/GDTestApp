using System;
using System.Collections;
using System.Collections.Generic;
using UnityEngine;
using UnityEngine.Networking;
using GameDistrict.Promo.Core;

namespace GameDistrict.Promo.Net
{
    internal sealed class ImageCache
    {
        public const int TimeoutSeconds = 15;
        public const int MaxDimension = 4096;

        private readonly Dictionary<string, Texture2D> _textures = new Dictionary<string, Texture2D>();

        public bool TryGet(string url, out Texture2D texture)
        {
            return _textures.TryGetValue(url, out texture) && texture != null;
        }

        // Calls done with null on any failure: 404, timeout, not an image, or too large.
        public IEnumerator Load(string url, Action<Texture2D> done)
        {
            if (TryGet(url, out var cached))
            {
                done(cached);
                yield break;
            }

            UnityWebRequest request;
            try
            {
                request = UnityWebRequestTexture.GetTexture(url, true);
                request.timeout = TimeoutSeconds;
            }
            catch (Exception e)
            {
                PromoLog.Info("image request failed: " + e.Message);
                done(null);
                yield break;
            }

            using (request)
            {
                yield return request.SendWebRequest();
                done(Store(url, request));
            }
        }

        private Texture2D Store(string url, UnityWebRequest request)
        {
            try
            {
                if (request.result != UnityWebRequest.Result.Success)
                {
                    PromoLog.Info("image " + url + " failed: " + request.error);
                    return null;
                }

                var texture = DownloadHandlerTexture.GetContent(request);
                if (texture == null || texture.width <= 8 || texture.height <= 8 || texture.width > MaxDimension || texture.height > MaxDimension)
                {
                    PromoLog.Info("image " + url + " is not a usable picture");
                    if (texture != null) UnityEngine.Object.Destroy(texture);
                    return null;
                }

                texture.wrapMode = TextureWrapMode.Clamp;
                if (_textures.TryGetValue(url, out var old) && old != null && old != texture) UnityEngine.Object.Destroy(old);
                _textures[url] = texture;
                return texture;
            }
            catch (Exception e)
            {
                PromoLog.Info("image " + url + " failed: " + e.Message);
                return null;
            }
        }

        public void KeepOnly(ICollection<string> urls)
        {
            var drop = new List<string>();
            foreach (var pair in _textures)
            {
                if (!urls.Contains(pair.Key)) drop.Add(pair.Key);
            }
            foreach (var url in drop)
            {
                if (_textures[url] != null) UnityEngine.Object.Destroy(_textures[url]);
                _textures.Remove(url);
            }
        }
    }
}
