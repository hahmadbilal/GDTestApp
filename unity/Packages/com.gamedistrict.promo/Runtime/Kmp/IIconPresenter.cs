using System;
using System.IO;
using UnityEngine;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Model;
using GameDistrict.Promo.UI;

namespace GameDistrict.Promo.Kmp
{
    /// <summary>Draws the promo icon for the KMP backend; the native container draws the full-screen.</summary>
    internal interface IIconPresenter
    {
        event Action Tapped;
        bool IsVisible { get; }
        void Show(string iconPath, IconPosition position);
        void Hide();
        void Dispose();
    }

    /// <summary>The uGUI icon of <see cref="PromoView"/> (safe area, sort order, round mask), fed from the core's image file.</summary>
    internal sealed class PromoViewIconPresenter : IIconPresenter
    {
        private readonly PromoView _view;
        private Texture2D _texture;
        private string _texturePath;

        public PromoViewIconPresenter(Transform parent)
        {
            _view = PromoView.Create(parent);
            _view.IconTapped += () => Tapped?.Invoke();
        }

        public event Action Tapped;

        public bool IsVisible => _view != null && _view.IsIconVisible;

        public void Show(string iconPath, IconPosition position)
        {
            if (_view == null) return;
            var texture = LoadTexture(iconPath);
            if (texture == null)
            {
                Hide();
                return;
            }
            _view.ShowIcon(texture, position);
        }

        public void Hide()
        {
            if (_view != null && _view.IsIconVisible) _view.HideIcon();
        }

        public void Dispose()
        {
            ReleaseTexture();
            if (_view != null) DestroyObject(_view.gameObject);
        }

        // The core writes and validates the file before it reports the path; it is read once per new path.
        private Texture2D LoadTexture(string path)
        {
            if (path == _texturePath && _texture != null) return _texture;
            ReleaseTexture();
            try
            {
                var bytes = File.ReadAllBytes(path);
                var texture = new Texture2D(2, 2, TextureFormat.RGBA32, false) { name = "GDPromoIcon" };
                if (!texture.LoadImage(bytes, true))
                {
                    DestroyObject(texture);
                    PromoLog.Warn("icon image could not be decoded: " + path);
                    return null;
                }
                _texture = texture;
                _texturePath = path;
                return texture;
            }
            catch (Exception e)
            {
                PromoLog.Warn("icon image could not be read: " + e.Message);
                return null;
            }
        }

        private void ReleaseTexture()
        {
            if (_texture != null) DestroyObject(_texture);
            _texture = null;
            _texturePath = null;
        }

        private static void DestroyObject(UnityEngine.Object o)
        {
            if (Application.isPlaying) UnityEngine.Object.Destroy(o);
            else UnityEngine.Object.DestroyImmediate(o);
        }
    }
}
