using System.Collections.Generic;
using NUnit.Framework;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Model;

namespace GameDistrict.Promo.Tests
{
    /// <summary>
    /// Golden values shared with the KMP core (native/domain VariantPickerTest.kt), checked here against
    /// the C# code so both cores assign every player the same variant (spike criterion 8).
    /// </summary>
    public class VariantGoldenTests
    {
        private static readonly Dictionary<string, ulong> Golden = new Dictionary<string, ulong>
        {
            { "", 14695981039346656037UL },
            { "a", 12638187200555641996UL },
            { "player-1:icon_position_test", 6484537796456222990UL },
            { "3f2b8c1e-6a4d-4c1e-9b7a-0d2f5e8a1c34:icon_position_test", 8347431334495429160UL },
            { "joueur-é:exp", 14757257990048914899UL },
            { "玩家:实验", 4706800652041205976UL },
            { "🙂:x", 7814769925846024961UL },
        };

        [Test]
        public void Fnv1aMatchesSharedGoldenValues()
        {
            foreach (var pair in Golden)
                Assert.AreEqual(pair.Value, VariantAssigner.Fnv1a(pair.Key), "Fnv1a(\"" + pair.Key + "\")");
            Assert.AreEqual(VariantAssigner.Fnv1a(""), VariantAssigner.Fnv1a(null));
        }

        [Test]
        public void PickMatchesSharedGoldenAssignments()
        {
            var even = Make("icon_position_test", ("control", 50), ("left", 50));
            var expected = new Dictionary<string, string>
            {
                { "player-1", "left" }, { "player-2", "left" }, { "player-3", "control" },
                { "3f2b8c1e-6a4d-4c1e-9b7a-0d2f5e8a1c34", "left" },
            };
            foreach (var pair in expected)
                Assert.AreEqual(pair.Value, VariantAssigner.Pick(even, pair.Key).Name, pair.Key);

            var oneToThree = Make("w13", ("a", 1), ("b", 3));
            var expected13 = new Dictionary<string, string> { { "p1", "b" }, { "p2", "a" }, { "p3", "b" }, { "p4", "b" } };
            foreach (var pair in expected13)
                Assert.AreEqual(pair.Value, VariantAssigner.Pick(oneToThree, pair.Key).Name, pair.Key);
        }

        private static Experiment Make(string id, params (string name, int weight)[] variants)
        {
            var e = new Experiment { Id = id };
            foreach (var (name, weight) in variants)
                e.Variants.Add(new Variant { Name = name, Weight = weight, IconPosition = IconPosition.TopRight });
            return e;
        }
    }
}
