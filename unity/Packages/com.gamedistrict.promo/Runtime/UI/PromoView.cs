using System;
using UnityEngine;
using UnityEngine.EventSystems;
using UnityEngine.UI;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Model;

namespace GameDistrict.Promo.UI
{
    internal sealed class PromoView : MonoBehaviour
    {
        private const int SortingOrder = 30000;
        private const float IconSize = 168f;
        private const float IconBorder = 8f;
        private const float Margin = 32f;
        private const float CloseSize = 96f;

        private static readonly Color InstallGreen = new Color32(0x2B, 0xB2, 0x4C, 0xFF);

        public event Action IconTapped;
        public event Action InstallTapped;
        public event Action CloseTapped;

        private RectTransform _iconSafeArea;
        private RectTransform _controlsSafeArea;
        private RectTransform _icon;
        private RawImage _iconImage;
        private GameObject _fullscreen;
        private RawImage _creative;
        private AspectRatioFitter _creativeFitter;
        private Button _closeButton;
        private Text _closeLabel;
        private Font _font;
        private Rect _appliedSafeArea;
        private float _closeAvailableAt;
        private int _shownCountdown = -1;
        private IconPosition? _iconPosition;
        private EventSystem _ownEventSystem;
        private float _nextEventSystemCheck;

        public bool IsIconVisible => _icon != null && _icon.gameObject.activeSelf;

        public bool IsFullscreenVisible => _fullscreen != null && _fullscreen.activeSelf;

        public bool CloseAvailable => IsFullscreenVisible && _closeButton.interactable;

        public static PromoView Create(Transform parent)
        {
            var go = new GameObject("GDPromoCanvas", typeof(RectTransform));
            go.transform.SetParent(parent, false);
            var view = go.AddComponent<PromoView>();
            view.Build();
            return view;
        }

        public void ShowIcon(Texture texture, IconPosition position)
        {
            _iconImage.texture = texture;
            if (_iconPosition != position)
            {
                _iconPosition = position;
                PlaceIcon(position);
            }
            if (!_icon.gameObject.activeSelf)
            {
                EnsureEventSystem();
                _icon.gameObject.SetActive(true);
            }
        }

        public void HideIcon()
        {
            if (_icon.gameObject.activeSelf) _icon.gameObject.SetActive(false);
            _iconImage.texture = null;
        }

        public void ShowFullscreen(Texture creative, float closeDelaySeconds)
        {
            EnsureEventSystem();
            _creative.texture = creative;
            _creativeFitter.aspectRatio = creative.height > 0 ? (float)creative.width / creative.height : 1f;
            _closeAvailableAt = Time.realtimeSinceStartup + Mathf.Max(0f, closeDelaySeconds);
            _shownCountdown = -1;
            _closeButton.interactable = false;
            UpdateCloseButton();
            _fullscreen.SetActive(true);
        }

        public void HideFullscreen()
        {
            _fullscreen.SetActive(false);
            _creative.texture = null;
        }

        private void Update()
        {
            ApplySafeArea();
            if (IsFullscreenVisible) UpdateCloseButton();
            if (_ownEventSystem != null && Time.realtimeSinceStartup >= _nextEventSystemCheck) DropOwnEventSystemIfDuplicate();
        }

        private void OnDestroy()
        {
            if (_ownEventSystem != null) Destroy(_ownEventSystem.gameObject);
        }

        private void UpdateCloseButton()
        {
            var remaining = _closeAvailableAt - Time.realtimeSinceStartup;
            if (remaining > 0f)
            {
                var seconds = Mathf.CeilToInt(remaining);
                if (seconds != _shownCountdown)
                {
                    _shownCountdown = seconds;
                    _closeLabel.text = seconds.ToString();
                    _closeLabel.fontSize = 40;
                }
                return;
            }

            if (!_closeButton.interactable)
            {
                _closeButton.interactable = true;
                _closeLabel.text = "X";
                _closeLabel.fontSize = 44;
            }
        }

        private void PlaceIcon(IconPosition position)
        {
            Vector2 corner;
            switch (position)
            {
                case IconPosition.TopLeft: corner = new Vector2(0f, 1f); break;
                case IconPosition.BottomRight: corner = new Vector2(1f, 0f); break;
                case IconPosition.BottomLeft: corner = new Vector2(0f, 0f); break;
                default: corner = new Vector2(1f, 1f); break;
            }

            _icon.anchorMin = corner;
            _icon.anchorMax = corner;
            _icon.pivot = corner;
            _icon.anchoredPosition = new Vector2(corner.x > 0.5f ? -Margin : Margin, corner.y > 0.5f ? -Margin : Margin);
        }

        private void ApplySafeArea()
        {
            var safe = Screen.safeArea;
            if (safe == _appliedSafeArea || Screen.width <= 0 || Screen.height <= 0) return;
            _appliedSafeArea = safe;
            var min = new Vector2(safe.xMin / Screen.width, safe.yMin / Screen.height);
            var max = new Vector2(safe.xMax / Screen.width, safe.yMax / Screen.height);
            foreach (var area in new[] { _iconSafeArea, _controlsSafeArea })
            {
                area.anchorMin = min;
                area.anchorMax = max;
            }
        }

        private void EnsureEventSystem()
        {
            if (EventSystem.current != null || _ownEventSystem != null || FindAny<EventSystem>() != null) return;

            var go = new GameObject("GDPromoEventSystem");
            go.transform.SetParent(transform.parent, false);
            _ownEventSystem = go.AddComponent<EventSystem>();
            AddInputModule(go);
        }

        // Reflection keeps the package free of a hard dependency on the Input System package.
        private static void AddInputModule(GameObject go)
        {
#if ENABLE_LEGACY_INPUT_MANAGER
            go.AddComponent<StandaloneInputModule>();
#else
            var module = Type.GetType("UnityEngine.InputSystem.UI.InputSystemUIInputModule, Unity.InputSystem");
            if (module != null)
            {
                go.AddComponent(module);
            }
            else
            {
                PromoLog.Warn("no EventSystem in the scene and no Input System UI module found; promo taps will not work");
            }
#endif
        }

        private void DropOwnEventSystemIfDuplicate()
        {
            _nextEventSystemCheck = Time.realtimeSinceStartup + 2f;
            var all = FindAll<EventSystem>();
            if (all.Length > 1)
            {
                Destroy(_ownEventSystem.gameObject);
                _ownEventSystem = null;
            }
        }

        private static T FindAny<T>() where T : UnityEngine.Object
        {
#if UNITY_2023_1_OR_NEWER
            return FindAnyObjectByType<T>();
#else
            return FindObjectOfType<T>();
#endif
        }

        private static T[] FindAll<T>() where T : UnityEngine.Object
        {
#if UNITY_6000_6_OR_NEWER
            return FindObjectsByType<T>();
#elif UNITY_2023_1_OR_NEWER
            return FindObjectsByType<T>(FindObjectsSortMode.None);
#else
            return FindObjectsOfType<T>();
#endif
        }

        private void Build()
        {
            _font = LoadFont();

            var canvas = gameObject.AddComponent<Canvas>();
            canvas.renderMode = RenderMode.ScreenSpaceOverlay;
            canvas.sortingOrder = SortingOrder;
            var scaler = gameObject.AddComponent<CanvasScaler>();
            scaler.uiScaleMode = CanvasScaler.ScaleMode.ScaleWithScreenSize;
            scaler.referenceResolution = new Vector2(1080f, 1920f);
            scaler.screenMatchMode = CanvasScaler.ScreenMatchMode.MatchWidthOrHeight;
            scaler.matchWidthOrHeight = 0.5f;
            gameObject.AddComponent<GraphicRaycaster>();

            _iconSafeArea = Stretch(NewRect("IconSafeArea", transform));
            BuildIcon();

            _fullscreen = Stretch(NewRect("Fullscreen", transform)).gameObject;
            var backdrop = _fullscreen.AddComponent<Image>();
            backdrop.color = Color.black;

            var creativeRect = Stretch(NewRect("Creative", _fullscreen.transform));
            _creative = creativeRect.gameObject.AddComponent<RawImage>();
            _creative.raycastTarget = false;
            _creativeFitter = creativeRect.gameObject.AddComponent<AspectRatioFitter>();
            _creativeFitter.aspectMode = AspectRatioFitter.AspectMode.FitInParent;

            _controlsSafeArea = Stretch(NewRect("ControlsSafeArea", _fullscreen.transform));
            BuildInstallButton();
            BuildCloseButton();

            _icon.gameObject.SetActive(false);
            _fullscreen.SetActive(false);
            ApplySafeArea();
        }

        private void BuildIcon()
        {
            _icon = NewRect("Icon", _iconSafeArea);
            _icon.sizeDelta = new Vector2(IconSize, IconSize);
            var frame = _icon.gameObject.AddComponent<Image>();
            frame.sprite = ShapeSprites.Circle;
            frame.color = Color.white;
            var button = _icon.gameObject.AddComponent<Button>();
            button.targetGraphic = frame;
            button.onClick.AddListener(() => Raise(IconTapped));

            var mask = NewRect("Mask", _icon);
            mask.anchorMin = Vector2.zero;
            mask.anchorMax = Vector2.one;
            mask.offsetMin = new Vector2(IconBorder, IconBorder);
            mask.offsetMax = new Vector2(-IconBorder, -IconBorder);
            var maskImage = mask.gameObject.AddComponent<Image>();
            maskImage.sprite = ShapeSprites.Circle;
            maskImage.raycastTarget = false;
            mask.gameObject.AddComponent<Mask>().showMaskGraphic = false;

            var picture = Stretch(NewRect("Picture", mask));
            _iconImage = picture.gameObject.AddComponent<RawImage>();
            _iconImage.raycastTarget = false;
        }

        private void BuildInstallButton()
        {
            var rect = NewRect("Install", _controlsSafeArea);
            rect.anchorMin = rect.anchorMax = rect.pivot = new Vector2(0.5f, 0f);
            rect.sizeDelta = new Vector2(640f, 150f);
            rect.anchoredPosition = new Vector2(0f, 96f);
            var image = rect.gameObject.AddComponent<Image>();
            image.sprite = ShapeSprites.Circle;
            image.type = Image.Type.Sliced;
            image.color = InstallGreen;
            var button = rect.gameObject.AddComponent<Button>();
            button.targetGraphic = image;
            button.onClick.AddListener(() => Raise(InstallTapped));
            AddLabel(rect, "INSTALL", 60, FontStyle.Bold);
        }

        private void BuildCloseButton()
        {
            var rect = NewRect("Close", _controlsSafeArea);
            rect.anchorMin = rect.anchorMax = rect.pivot = new Vector2(1f, 1f);
            rect.sizeDelta = new Vector2(CloseSize, CloseSize);
            rect.anchoredPosition = new Vector2(-Margin, -Margin);
            var image = rect.gameObject.AddComponent<Image>();
            image.sprite = ShapeSprites.Circle;
            image.color = new Color(0f, 0f, 0f, 0.6f);
            _closeButton = rect.gameObject.AddComponent<Button>();
            _closeButton.targetGraphic = image;
            var colors = _closeButton.colors;
            colors.disabledColor = Color.white;
            _closeButton.colors = colors;
            _closeButton.onClick.AddListener(() =>
            {
                if (_closeButton.interactable) Raise(CloseTapped);
            });
            _closeLabel = AddLabel(rect, string.Empty, 40, FontStyle.Bold);
        }

        private Text AddLabel(RectTransform parent, string text, int size, FontStyle style)
        {
            var rect = Stretch(NewRect("Label", parent));
            var label = rect.gameObject.AddComponent<Text>();
            label.font = _font;
            label.text = text;
            label.fontSize = size;
            label.fontStyle = style;
            label.alignment = TextAnchor.MiddleCenter;
            label.color = Color.white;
            label.raycastTarget = false;
            return label;
        }

        private static void Raise(Action action)
        {
            try
            {
                action?.Invoke();
            }
            catch (Exception e)
            {
                PromoLog.Warn("UI handler failed: " + e.Message);
            }
        }

        private static Font LoadFont()
        {
            try
            {
#if UNITY_2022_2_OR_NEWER
                return Resources.GetBuiltinResource<Font>("LegacyRuntime.ttf");
#else
                return Resources.GetBuiltinResource<Font>("Arial.ttf");
#endif
            }
            catch (Exception e)
            {
                PromoLog.Warn("built-in font missing: " + e.Message);
                return null;
            }
        }

        private static RectTransform NewRect(string name, Transform parent)
        {
            var go = new GameObject(name, typeof(RectTransform));
            go.layer = parent.gameObject.layer;
            var rect = (RectTransform)go.transform;
            rect.SetParent(parent, false);
            return rect;
        }

        private static RectTransform Stretch(RectTransform rect)
        {
            rect.anchorMin = Vector2.zero;
            rect.anchorMax = Vector2.one;
            rect.offsetMin = Vector2.zero;
            rect.offsetMax = Vector2.zero;
            return rect;
        }
    }
}
