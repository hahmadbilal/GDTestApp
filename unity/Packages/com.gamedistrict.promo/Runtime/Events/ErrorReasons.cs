using System;
using GameDistrict.Promo.Net;

namespace GameDistrict.Promo.Events
{
    internal static class ErrorReasons
    {
        public const string NoRequest = "no_request";
        public const string Timeout = "timeout";
        public const string Offline = "offline";
        public const string BadAnswer = "bad_answer";
        public const string MissingImages = "missing_images";

        public static string ForFetch(HttpResult result)
        {
            if (result == null) return NoRequest;
            if (result.Ok) return null;
            if (result.Status == 200) return BadAnswer;
            if (result.Status > 0) return "http_" + result.Status;
            var error = result.Error ?? string.Empty;
            return error.IndexOf("timeout", StringComparison.OrdinalIgnoreCase) >= 0
                   || error.IndexOf("timed out", StringComparison.OrdinalIgnoreCase) >= 0
                ? Timeout
                : Offline;
        }
    }
}
