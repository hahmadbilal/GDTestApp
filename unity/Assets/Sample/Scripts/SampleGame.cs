using UnityEngine;
using UnityEngine.EventSystems;
using UnityEngine.UI;

namespace GameDistrict.Promo.Sample
{
    public sealed class SampleGame : MonoBehaviour
    {
        private const string AppKey = "test-key";
        private const string ServerUrlKey = "sample.server_url";
        // Hosted demo stays available when the development machine is offline.
        private const string DefaultServerUrl = "https://gdpromo-demo-ahmad.spiderbyte-s-5860.chatgpt.site";

        private static readonly Color Background = new Color32(0x1E, 0x27, 0x3A, 0xFF);
        private static readonly Color Accent = new Color32(0xF5, 0xA6, 0x23, 0xFF);
        private static readonly Color ButtonColor = new Color32(0x3A, 0x4A, 0x6B, 0xFF);
        private const float KeyboardGap = 40f;

        private Font _font;
        private Canvas _canvas;
        private RectTransform _content;
        private RectTransform _spinner;
        private Text _levelLabel;
        private Text _stateLabel;
        private Text _fpsLabel;
        private InputField _urlField;
        private int _level;
        private float _fpsTimer;
        private int _fpsFrames;

        private void Start()
        {
            Application.targetFrameRate = 60;
            _font = LoadFont();
            EnsureCamera();
            EnsureEventSystem();
            BuildUi();

            GDPromo.VerboseLogging = true;
            GDPromo.OnPromoOpened += PauseGame;
            GDPromo.OnPromoClosed += ResumeGame;

            var url = PlayerPrefs.GetString(ServerUrlKey, DefaultServerUrl);
            _urlField.text = url;
            GDPromo.SetLevel(_level);
            GDPromo.Init(AppKey, url);
        }

        private void OnDestroy()
        {
            GDPromo.OnPromoOpened -= PauseGame;
            GDPromo.OnPromoClosed -= ResumeGame;
        }

        private void Update()
        {
            _spinner.Rotate(0f, 0f, -120f * Time.deltaTime);
            KeepUrlFieldAboveKeyboard();

            _fpsFrames++;
            _fpsTimer += Time.unscaledDeltaTime;
            if (_fpsTimer >= 0.5f)
            {
                _fpsLabel.text = Mathf.RoundToInt(_fpsFrames / _fpsTimer) + " FPS";
                _fpsFrames = 0;
                _fpsTimer = 0f;
            }
        }

        private void PauseGame()
        {
            Time.timeScale = 0f;
            AudioListener.pause = true;
            _stateLabel.text = "Game paused (promo open)";
        }

        private void ResumeGame()
        {
            Time.timeScale = 1f;
            AudioListener.pause = false;
            _stateLabel.text = "Playing";
        }

        // The game view does not resize for the soft keyboard, so the UI is lifted until the field clears it.
        private void KeepUrlFieldAboveKeyboard()
        {
            var lift = 0f;
            if (_urlField.isFocused && TouchScreenKeyboard.isSupported)
            {
                var keyboardHeight = TouchScreenKeyboard.area.height;
                // Some devices report no area while the keyboard animates in; assume a typical keyboard until they do.
                if (keyboardHeight <= 0f) keyboardHeight = Screen.height * 0.42f;
                var field = (RectTransform)_urlField.transform;
                var fieldBottom = field.anchoredPosition.y - field.sizeDelta.y * 0.5f;
                lift = Mathf.Max(0f, keyboardHeight / _canvas.scaleFactor + KeyboardGap - fieldBottom);
            }

            var position = _content.anchoredPosition;
            position.y = Mathf.Lerp(position.y, lift, 1f - Mathf.Exp(-20f * Time.unscaledDeltaTime));
            _content.anchoredPosition = position;
        }

        private void ChangeLevel(int delta)
        {
            _level = Mathf.Max(0, _level + delta);
            _levelLabel.text = "Level " + _level;
            GDPromo.SetLevel(_level);
        }

        private void ApplyServerUrl()
        {
            var url = _urlField.text.Trim();
            PlayerPrefs.SetString(ServerUrlKey, url);
            PlayerPrefs.Save();
            GDPromo.Init(AppKey, url);
            _stateLabel.text = "Server set to " + url;
        }

        private void BuildUi()
        {
            var canvasGo = new GameObject("SampleCanvas", typeof(RectTransform));
            var canvas = canvasGo.AddComponent<Canvas>();
            canvas.renderMode = RenderMode.ScreenSpaceOverlay;
            var scaler = canvasGo.AddComponent<CanvasScaler>();
            scaler.uiScaleMode = CanvasScaler.ScaleMode.ScaleWithScreenSize;
            scaler.referenceResolution = new Vector2(1080f, 1920f);
            scaler.matchWidthOrHeight = 0.5f;
            canvasGo.AddComponent<GraphicRaycaster>();
            _canvas = canvas;
            _content = Rect("Content", canvasGo.transform, Vector2.zero, Vector2.zero, Vector2.zero);
            _content.anchorMax = Vector2.one;
            var root = _content;

            var title = Label(root, "GD Promo sample", 64, new Vector2(0.5f, 1f), new Vector2(0f, -220f), new Vector2(800f, 90f));
            title.color = Accent;
            _levelLabel = Label(root, "Level 0", 56, new Vector2(0.5f, 1f), new Vector2(0f, -330f), new Vector2(800f, 80f));
            _stateLabel = Label(root, "Playing", 36, new Vector2(0.5f, 1f), new Vector2(0f, -410f), new Vector2(1000f, 60f));
            _fpsLabel = Label(root, string.Empty, 32, new Vector2(0.5f, 1f), new Vector2(0f, -470f), new Vector2(400f, 50f));

            _spinner = Rect("Spinner", root, new Vector2(0.5f, 0.5f), new Vector2(0f, 120f), new Vector2(260f, 260f));
            _spinner.gameObject.AddComponent<Image>().color = Accent;

            Button(root, "Level -1", new Vector2(0.5f, 0f), new Vector2(-230f, 560f), new Vector2(400f, 130f), () => ChangeLevel(-1));
            Button(root, "Level +1", new Vector2(0.5f, 0f), new Vector2(230f, 560f), new Vector2(400f, 130f), () => ChangeLevel(1));

            Label(root, "Server URL", 34, new Vector2(0.5f, 0f), new Vector2(0f, 440f), new Vector2(860f, 50f));
            _urlField = UrlField(root, new Vector2(0.5f, 0f), new Vector2(0f, 350f), new Vector2(860f, 110f));
            Button(root, "Apply server URL", new Vector2(0.5f, 0f), new Vector2(0f, 200f), new Vector2(860f, 130f), ApplyServerUrl);
        }

        private Text Label(RectTransform parent, string text, int size, Vector2 anchor, Vector2 position, Vector2 sizeDelta)
        {
            var rect = Rect("Label", parent, anchor, position, sizeDelta);
            var label = rect.gameObject.AddComponent<Text>();
            label.font = _font;
            label.text = text;
            label.fontSize = size;
            label.alignment = TextAnchor.MiddleCenter;
            label.color = Color.white;
            label.raycastTarget = false;
            return label;
        }

        private void Button(RectTransform parent, string text, Vector2 anchor, Vector2 position, Vector2 sizeDelta, UnityEngine.Events.UnityAction onClick)
        {
            var rect = Rect(text, parent, anchor, position, sizeDelta);
            var image = rect.gameObject.AddComponent<Image>();
            image.color = ButtonColor;
            var button = rect.gameObject.AddComponent<Button>();
            button.targetGraphic = image;
            button.onClick.AddListener(onClick);
            var label = Label(rect, text, 44, new Vector2(0.5f, 0.5f), Vector2.zero, sizeDelta);
            label.rectTransform.anchorMin = Vector2.zero;
            label.rectTransform.anchorMax = Vector2.one;
            label.rectTransform.sizeDelta = Vector2.zero;
        }

        private InputField UrlField(RectTransform parent, Vector2 anchor, Vector2 position, Vector2 sizeDelta)
        {
            var rect = Rect("ServerUrl", parent, anchor, position, sizeDelta);
            var image = rect.gameObject.AddComponent<Image>();
            image.color = Color.white;
            var text = Label(rect, string.Empty, 38, new Vector2(0.5f, 0.5f), Vector2.zero, sizeDelta - new Vector2(40f, 0f));
            text.color = Color.black;
            text.alignment = TextAnchor.MiddleLeft;
            text.supportRichText = false;
            var field = rect.gameObject.AddComponent<InputField>();
            field.textComponent = text;
            field.targetGraphic = image;
            field.contentType = InputField.ContentType.Standard;
            field.lineType = InputField.LineType.SingleLine;
            return field;
        }

        private static RectTransform Rect(string name, Transform parent, Vector2 anchor, Vector2 position, Vector2 sizeDelta)
        {
            var go = new GameObject(name, typeof(RectTransform));
            var rect = (RectTransform)go.transform;
            rect.SetParent(parent, false);
            rect.anchorMin = anchor;
            rect.anchorMax = anchor;
            rect.pivot = new Vector2(0.5f, 0.5f);
            rect.anchoredPosition = position;
            rect.sizeDelta = sizeDelta;
            return rect;
        }

        private static void EnsureCamera()
        {
            if (Camera.main != null) return;
            var go = new GameObject("Main Camera");
            go.tag = "MainCamera";
            var camera = go.AddComponent<Camera>();
            camera.clearFlags = CameraClearFlags.SolidColor;
            camera.backgroundColor = Background;
            camera.orthographic = true;
        }

        private static void EnsureEventSystem()
        {
            if (EventSystem.current != null) return;
            var go = new GameObject("EventSystem");
            go.AddComponent<EventSystem>();
            go.AddComponent<StandaloneInputModule>();
        }

        private static Font LoadFont()
        {
#if UNITY_2022_2_OR_NEWER
            return Resources.GetBuiltinResource<Font>("LegacyRuntime.ttf");
#else
            return Resources.GetBuiltinResource<Font>("Arial.ttf");
#endif
        }
    }
}
