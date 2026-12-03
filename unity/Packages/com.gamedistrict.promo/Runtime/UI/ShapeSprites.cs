using UnityEngine;

namespace GameDistrict.Promo.UI
{
    // Generated at runtime so the package ships no image assets to import or clash with.
    internal static class ShapeSprites
    {
        private const int Size = 128;

        private static Sprite _circle;

        public static Sprite Circle
        {
            get
            {
                if (_circle == null) _circle = Build();
                return _circle;
            }
        }

        private static Sprite Build()
        {
            var texture = new Texture2D(Size, Size, TextureFormat.RGBA32, false)
            {
                name = "GDPromoCircle",
                wrapMode = TextureWrapMode.Clamp,
                filterMode = FilterMode.Bilinear,
                hideFlags = HideFlags.HideAndDontSave
            };

            var pixels = new Color32[Size * Size];
            var center = (Size - 1) / 2f;
            var radius = Size / 2f;
            for (var y = 0; y < Size; y++)
            {
                for (var x = 0; x < Size; x++)
                {
                    var dx = x - center;
                    var dy = y - center;
                    var distance = Mathf.Sqrt(dx * dx + dy * dy);
                    var alpha = Mathf.Clamp01(radius - distance);
                    pixels[y * Size + x] = new Color32(255, 255, 255, (byte)(alpha * 255));
                }
            }

            texture.SetPixels32(pixels);
            texture.Apply(false, true);

            var half = Size / 2f;
            var sprite = Sprite.Create(texture, new Rect(0, 0, Size, Size), new Vector2(0.5f, 0.5f), 100f, 0,
                SpriteMeshType.FullRect, new Vector4(half - 1, half - 1, half - 1, half - 1));
            sprite.name = "GDPromoCircle";
            sprite.hideFlags = HideFlags.HideAndDontSave;
            return sprite;
        }
    }
}
