using System.Collections.Generic;
using NUnit.Framework;
using GameDistrict.Promo.Core;
using GameDistrict.Promo.Model;

namespace GameDistrict.Promo.Tests
{
    public class VariantAssignerTests
    {
        private sealed class MemoryStore : IKeyValueStore
        {
            public readonly Dictionary<string, string> Values = new Dictionary<string, string>();

            public string GetString(string key, string fallback) => Values.TryGetValue(key, out var v) ? v : fallback;

            public void SetString(string key, string value) => Values[key] = value;

            public void Save()
            {
            }
        }

        private static Experiment Make(string id, params (string name, int weight)[] variants)
        {
            var e = new Experiment { Id = id };
            foreach (var (name, weight) in variants)
            {
                e.Variants.Add(new Variant { Name = name, Weight = weight, IconPosition = name == "left" ? IconPosition.TopLeft : IconPosition.TopRight });
            }
            return e;
        }

        [Test]
        public void NoExperimentGivesNone()
        {
            var a = new VariantAssigner(new MemoryStore()).Resolve(null, "p");
            Assert.AreSame(Assignment.None, a);
        }

        [Test]
        public void SamePlayerAlwaysGetsSameVariant()
        {
            var e = Make("exp1", ("control", 50), ("left", 50));
            for (var i = 0; i < 200; i++)
            {
                var player = "player-" + i;
                var first = new VariantAssigner(new MemoryStore()).Resolve(e, player).VariantName;
                var second = new VariantAssigner(new MemoryStore()).Resolve(e, player).VariantName;
                Assert.AreEqual(first, second);
            }
        }

        [Test]
        public void StoredVariantSurvivesWeightChanges()
        {
            var store = new MemoryStore();
            var assigner = new VariantAssigner(store);
            var original = assigner.Resolve(Make("exp1", ("control", 50), ("left", 50)), "player-7").VariantName;
            var after = assigner.Resolve(Make("exp1", ("control", 1), ("left", 99)), "player-7").VariantName;
            Assert.AreEqual(original, after);
        }

        [Test]
        public void NewExperimentIdPlacesAgain()
        {
            var store = new MemoryStore();
            var assigner = new VariantAssigner(store);
            assigner.Resolve(Make("exp1", ("control", 50), ("left", 50)), "player-7");
            var a = assigner.Resolve(Make("exp2", ("only", 1)), "player-7");
            Assert.AreEqual("exp2", a.ExperimentId);
            Assert.AreEqual("only", a.VariantName);
            Assert.AreEqual("exp2", store.Values["gdpromo.experiment_id"]);
        }

        [TestCase(50, 50)]
        [TestCase(1, 1)]
        [TestCase(30, 70)]
        [TestCase(10, 30)]
        public void SplitFollowsRelativeWeights(int a, int b)
        {
            var e = Make("split", ("a", a), ("b", b));
            const int players = 20000;
            var countA = 0;
            for (var i = 0; i < players; i++)
            {
                if (VariantAssigner.Pick(e, System.Guid.NewGuid().ToString()).Name == "a") countA++;
            }
            var expected = (double)a / (a + b);
            Assert.AreEqual(expected, (double)countA / players, 0.02);
        }
    }
}
