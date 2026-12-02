using System;

namespace GameDistrict.Promo.Model
{
    [Serializable]
    internal sealed class PromoRequestDto
    {
        public string app_key;
        public string player;
        public string[] installed;
        public int level;
    }
}
