using System;

namespace GameDistrict.Promo.Model
{
    // Initializers are the values used when a key is missing; unknown keys are ignored by JsonUtility.
    [Serializable]
    internal sealed class PromoResponseDto
    {
        public bool show;
        public int refresh_seconds = -1;
        public int retry_seconds = -1;
        public ConfigDto config;
        public ClientDto client;
        public ItemDto[] items;
    }

    [Serializable]
    internal sealed class ClientDto
    {
        public bool legacy_backend;
    }

    [Serializable]
    internal sealed class ConfigDto
    {
        public bool enabled = true;
        public int icon_after_level;
        public float close_delay_seconds = -1f;
        public int max_fullscreen_per_session = -1;
        public ExperimentDto experiment;
    }

    [Serializable]
    internal sealed class ExperimentDto
    {
        public string id;
        public VariantDto[] variants;
    }

    [Serializable]
    internal sealed class VariantDto
    {
        public string name;
        public int weight;
        public string icon_position;
    }

    [Serializable]
    internal sealed class ItemDto
    {
        public long id;
        public string name;
        public string store_id;
        public string store_url;
        public long app_store_id;
        public string icon_url;
        public CreativeDto[] creatives;
    }

    [Serializable]
    internal sealed class CreativeDto
    {
        public string url;
        public string kind;
    }
}
