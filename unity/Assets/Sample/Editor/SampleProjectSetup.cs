using System.IO;
using System.Linq;
using UnityEditor;
using UnityEditor.Build;
using UnityEditor.SceneManagement;
using UnityEngine;
using UnityEngine.SceneManagement;

namespace GameDistrict.Promo.Sample.Editor
{
    [InitializeOnLoad]
    public static class SampleProjectSetup
    {
        public const string ScenePath = "Assets/Sample/Scenes/Sample.unity";
        private const string ApplicationId = "com.gamedistrict.promosample";

        static SampleProjectSetup()
        {
            EditorApplication.delayCall += Apply;
        }

        [MenuItem("GDPromo/Apply Sample Project Settings")]
        public static void Apply()
        {
            if (EditorApplication.isPlayingOrWillChangePlaymode) return;
            EnsureScene();
            ApplyPlayerSettings();
        }

        public static void EnsureScene()
        {
            if (!File.Exists(ScenePath))
            {
                Directory.CreateDirectory(Path.GetDirectoryName(ScenePath));
                var scene = EditorSceneManager.NewScene(NewSceneSetup.EmptyScene, NewSceneMode.Single);
                new GameObject("SampleGame").AddComponent<SampleGame>();
                EditorSceneManager.SaveScene(scene, ScenePath);
                Debug.Log("[GDPromo] created " + ScenePath);
            }

            if (!EditorBuildSettings.scenes.Any(s => s.path == ScenePath))
            {
                EditorBuildSettings.scenes = new[] { new EditorBuildSettingsScene(ScenePath, true) }
                    .Concat(EditorBuildSettings.scenes.Where(s => s.path != ScenePath))
                    .ToArray();
            }
        }

        // The fake server is plain HTTP, so cleartext must be allowed in this sample build only.
        private static void ApplyPlayerSettings()
        {
            var android = NamedBuildTarget.Android;
            if (PlayerSettings.GetApplicationIdentifier(android) != ApplicationId)
            {
                PlayerSettings.companyName = "GameDistrictSample";
                PlayerSettings.productName = "GD Promo Sample";
                PlayerSettings.SetApplicationIdentifier(android, ApplicationId);
            }

            if (PlayerSettings.GetApplicationIdentifier(NamedBuildTarget.iOS) != ApplicationId)
                PlayerSettings.SetApplicationIdentifier(NamedBuildTarget.iOS, ApplicationId);

            if (PlayerSettings.insecureHttpOption != InsecureHttpOption.AlwaysAllowed)
                PlayerSettings.insecureHttpOption = InsecureHttpOption.AlwaysAllowed;

            if (PlayerSettings.defaultInterfaceOrientation != UIOrientation.Portrait)
                PlayerSettings.defaultInterfaceOrientation = UIOrientation.Portrait;

            if (PlayerSettings.GetScriptingBackend(android) != ScriptingImplementation.IL2CPP)
                PlayerSettings.SetScriptingBackend(android, ScriptingImplementation.IL2CPP);

            if (PlayerSettings.Android.targetArchitectures != AndroidArchitecture.ARM64)
                PlayerSettings.Android.targetArchitectures = AndroidArchitecture.ARM64;
        }
    }
}
