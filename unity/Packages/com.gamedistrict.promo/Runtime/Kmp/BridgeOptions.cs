using System.Collections.Generic;
using System.IO;
using System.Text;
using UnityEngine;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Platform;

namespace GameDistrict.Promo.Kmp
{
    /// <summary>Builds the start options of bridge protocol v1 (contracts/fixtures/valid/bridge-options.json).</summary>
    internal static class BridgeOptions
    {
        public const int MaxPromotedGames = 50;

        private const string PlayerKey = "gdpromo.player_id";

        /// <summary>The C# backend's event queue file; the core imports it at every start (FR-71).</summary>
        public static string LegacyEventsPath => Path.Combine(Application.persistentDataPath, "gdpromo", "events.json");

        /// <summary>Options with the identity PlayerPrefs hold (FR-70); empty values are sent as null.</summary>
        public static string Build(bool verbose, IKeyValueStore prefs, string legacyEventsPath, IList<PromotedGame> games)
        {
            return Build(verbose,
                NullIfEmpty(prefs.GetString(PlayerKey, null)),
                NullIfEmpty(prefs.GetString(VariantAssigner.ExperimentKey, null)),
                NullIfEmpty(prefs.GetString(VariantAssigner.VariantKey, null)),
                legacyEventsPath, games);
        }

        public static string Build(bool verbose, string player, string experimentId, string variant, string legacyEventsPath, IList<PromotedGame> games)
        {
            var sb = new StringBuilder(256);
            sb.Append("{\"v\":1,\"type\":\"options\",\"host\":\"unity\",\"verbose\":").Append(verbose ? "true" : "false");
            sb.Append(",\"player\":");
            BridgeJson.WriteString(sb, player);
            sb.Append(",\"experiment_id\":");
            BridgeJson.WriteString(sb, experimentId);
            sb.Append(",\"variant\":");
            BridgeJson.WriteString(sb, variant);
            sb.Append(",\"legacy_events_path\":");
            BridgeJson.WriteString(sb, legacyEventsPath);
            sb.Append(",\"promoted_games\":[");

            var written = 0;
            if (games != null)
            {
                foreach (var game in games)
                {
                    if (written >= MaxPromotedGames) break;
                    if (!ResponseParser.IsValidPackageName(game.Package)) continue;
                    if (written > 0) sb.Append(',');
                    sb.Append("{\"package\":");
                    BridgeJson.WriteString(sb, game.Package);
                    if (!string.IsNullOrEmpty(game.IosScheme))
                    {
                        sb.Append(",\"ios_scheme\":");
                        BridgeJson.WriteString(sb, game.IosScheme);
                    }
                    sb.Append('}');
                    written++;
                }
            }

            sb.Append("]}");
            return sb.ToString();
        }

        private static string NullIfEmpty(string value) => string.IsNullOrEmpty(value) ? null : value;
    }
}
