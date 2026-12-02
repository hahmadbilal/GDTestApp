using System;
using System.Collections;
using UnityEngine;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Net;

namespace GameDistrict.Promo.Events
{
    internal sealed class EventSender
    {
        public const int TimeoutSeconds = 10;
        private const float BaseRetrySeconds = 5f;
        private const float MaxRetrySeconds = 600f;

        private readonly EventQueue _queue;
        private readonly Func<string> _endpoint;
        private readonly Func<bool> _allowed;
        private readonly System.Random _random = new System.Random();
        private int _failures;
        private float _nextAttemptAt;

        public EventSender(EventQueue queue, Func<string> endpoint, Func<bool> allowed)
        {
            _queue = queue;
            _endpoint = endpoint;
            _allowed = allowed;
        }

        public void RetrySoon()
        {
            _failures = 0;
            _nextAttemptAt = 0f;
        }

        // One event per request, oldest first. An event leaves the queue only after the server
        // accepted it (or rejected it for good), so a lost answer means a resend with the same event_id.
        public IEnumerator Run()
        {
            while (true)
            {
                var e = NextToSend(out var url);
                if (e == null)
                {
                    yield return new WaitForSecondsRealtime(1f);
                    continue;
                }

                HttpResult result = null;
                yield return PromoHttp.PostJson(url, JsonUtility.ToJson(e), TimeoutSeconds, r => result = r);
                HandleResult(e, result);
            }
        }

        private PromoEvent NextToSend(out string url)
        {
            url = null;
            try
            {
                if (_queue.Count == 0 || Time.realtimeSinceStartup < _nextAttemptAt || !_allowed()) return null;
                url = _endpoint();
                return string.IsNullOrEmpty(url) ? null : _queue.Peek();
            }
            catch (Exception ex)
            {
                PromoLog.Warn("event sender: " + ex.Message);
                return null;
            }
        }

        private void HandleResult(PromoEvent e, HttpResult result)
        {
            try
            {
                if (result != null && (result.Ok || result.IsPermanentFailure))
                {
                    if (!result.Ok) PromoLog.Warn("server rejected event " + e.event_id + " with " + result.Status + ", dropping it");
                    _queue.Remove(e.event_id);
                    _failures = 0;
                    return;
                }

                _failures++;
                var delay = Backoff.Delay(BaseRetrySeconds, _failures, MaxRetrySeconds, _random);
                _nextAttemptAt = Time.realtimeSinceStartup + delay;
                PromoLog.Info("event send failed (" + result?.Error + "), retry in " + delay.ToString("0") + "s");
            }
            catch (Exception ex)
            {
                PromoLog.Warn("event sender: " + ex.Message);
            }
        }
    }
}
