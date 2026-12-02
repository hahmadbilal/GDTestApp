using System;
using System.Collections.Generic;
using UnityEngine;
using GameDistrict.Promo.Model;

namespace GameDistrict.Promo.Core
{
    internal static class ResponseParser
    {
        public const int DefaultRefreshSeconds = 300;
        public const int DefaultRetrySeconds = 60;
        public const float DefaultCloseDelaySeconds = 3f;
        public const int DefaultMaxFullscreenPerSession = 1;
        public const int MaxItems = 20;

        public static bool TryParse(string json, out PromoSettings settings, out string error)
        {
            settings = null;
            error = null;
            if (string.IsNullOrEmpty(json) || json.TrimStart().Length == 0 || json.TrimStart()[0] != '{')
            {
                error = "body is not a JSON object";
                return false;
            }

            PromoResponseDto dto;
            try
            {
                dto = JsonUtility.FromJson<PromoResponseDto>(json);
            }
            catch (Exception e)
            {
                error = "invalid JSON: " + e.Message;
                return false;
            }

            if (dto == null)
            {
                error = "empty JSON";
                return false;
            }

            settings = Sanitize(dto);
            return true;
        }

        internal static PromoSettings Sanitize(PromoResponseDto dto)
        {
            var config = dto.config ?? new ConfigDto();
            var s = new PromoSettings
            {
                Show = dto.show,
                Enabled = config.enabled,
                RefreshSeconds = dto.refresh_seconds < 0 ? DefaultRefreshSeconds : Mathf.Clamp(dto.refresh_seconds, 30, 86400),
                RetrySeconds = dto.retry_seconds < 0 ? DefaultRetrySeconds : Mathf.Clamp(dto.retry_seconds, 10, 3600),
                IconAfterLevel = Mathf.Max(0, config.icon_after_level),
                CloseDelaySeconds = config.close_delay_seconds < 0f || float.IsNaN(config.close_delay_seconds)
                    ? DefaultCloseDelaySeconds
                    : Mathf.Min(config.close_delay_seconds, 30f),
                MaxFullscreenPerSession = config.max_fullscreen_per_session < 0
                    ? DefaultMaxFullscreenPerSession
                    : Mathf.Min(config.max_fullscreen_per_session, 100),
                Experiment = SanitizeExperiment(config.experiment)
            };

            if (dto.items != null)
            {
                foreach (var item in dto.items)
                {
                    var valid = SanitizeItem(item);
                    if (valid != null)
                    {
                        s.Items.Add(valid);
                        if (s.Items.Count >= MaxItems) break;
                    }
                }
            }

            return s;
        }

        private static Experiment SanitizeExperiment(ExperimentDto dto)
        {
            if (dto == null || string.IsNullOrEmpty(dto.id) || dto.variants == null) return null;

            var experiment = new Experiment { Id = dto.id };
            var names = new HashSet<string>();
            foreach (var v in dto.variants)
            {
                if (v == null || string.IsNullOrEmpty(v.name) || v.weight <= 0 || !names.Add(v.name)) continue;
                experiment.Variants.Add(new Variant
                {
                    Name = v.name,
                    Weight = v.weight,
                    IconPosition = ParsePosition(v.icon_position)
                });
            }

            return experiment.Variants.Count > 0 ? experiment : null;
        }

        private static PromoItem SanitizeItem(ItemDto dto)
        {
            if (dto == null || !IsValidPackageName(dto.store_id) || !IsHttpUrl(dto.icon_url)) return null;

            string creativeUrl = null;
            if (dto.creatives != null)
            {
                foreach (var c in dto.creatives)
                {
                    if (c == null || !IsHttpUrl(c.url)) continue;
                    if (!string.IsNullOrEmpty(c.kind) && !string.Equals(c.kind, "still", StringComparison.OrdinalIgnoreCase)) continue;
                    creativeUrl = c.url;
                    break;
                }
            }

            if (creativeUrl == null) return null;

            return new PromoItem
            {
                Id = dto.id,
                Name = dto.name ?? string.Empty,
                StoreId = dto.store_id,
                StoreUrl = dto.store_url != null && dto.store_url.StartsWith("https://play.google.com/", StringComparison.Ordinal) ? dto.store_url : null,
                AppStoreId = dto.app_store_id > 0 ? dto.app_store_id : 0,
                IconUrl = dto.icon_url,
                CreativeUrl = creativeUrl
            };
        }

        internal static IconPosition ParsePosition(string value)
        {
            switch ((value ?? string.Empty).Trim().ToLowerInvariant())
            {
                case "top_left": return IconPosition.TopLeft;
                case "bottom_right": return IconPosition.BottomRight;
                case "bottom_left": return IconPosition.BottomLeft;
                default: return IconPosition.TopRight;
            }
        }

        internal static bool IsHttpUrl(string url)
        {
            if (string.IsNullOrEmpty(url) || url.Length > 2048) return false;
            return Uri.TryCreate(url, UriKind.Absolute, out var uri) && (uri.Scheme == Uri.UriSchemeHttps || uri.Scheme == Uri.UriSchemeHttp);
        }

        // Same rule as GDPromoNative.isValidPackageName on the Java side.
        internal static bool IsValidPackageName(string name)
        {
            if (string.IsNullOrEmpty(name) || name.Length > 255) return false;
            var parts = name.Split('.');
            if (parts.Length < 2) return false;
            foreach (var part in parts)
            {
                if (part.Length == 0 || !IsAsciiLetter(part[0])) return false;
                foreach (var ch in part)
                {
                    var ok = IsAsciiLetter(ch) || (ch >= '0' && ch <= '9') || ch == '_';
                    if (!ok) return false;
                }
            }
            return true;
        }

        private static bool IsAsciiLetter(char ch) => (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z');
    }
}
