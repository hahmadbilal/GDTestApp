using System;
using System.Collections.Generic;

namespace GameDistrict.Promo.Events
{
    internal static class EventTypes
    {
        public const string Seen = "seen";
        public const string Tapped = "tapped";
        public const string Closed = "closed";
        public const string Error = "error";
    }

    internal static class Placements
    {
        public const string Icon = "icon";
        public const string Fullscreen = "fullscreen";
    }

    // Field names are the JSON keys sent to POST /v1/events.
    [Serializable]
    internal sealed class PromoEvent
    {
        public string app_key;
        public string player;
        public string type;
        public long target_id;
        public string experiment_id;
        public string variant;
        public string event_id;
        public long ts;
        public string placement;
        public string reason;
    }

    [Serializable]
    internal sealed class PromoEventList
    {
        public List<PromoEvent> events = new List<PromoEvent>();
    }
}
