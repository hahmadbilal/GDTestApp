using System.Text;
using GameDistrict.Promo.Model;

namespace GameDistrict.Promo.Core
{
    internal sealed class Assignment
    {
        public static readonly Assignment None = new Assignment(string.Empty, string.Empty, IconPosition.TopRight);

        public readonly string ExperimentId;
        public readonly string VariantName;
        public readonly IconPosition IconPosition;

        public Assignment(string experimentId, string variantName, IconPosition iconPosition)
        {
            ExperimentId = experimentId;
            VariantName = variantName;
            IconPosition = iconPosition;
        }
    }

    internal sealed class VariantAssigner
    {
        internal const string ExperimentKey = "gdpromo.experiment_id";
        internal const string VariantKey = "gdpromo.variant";

        private readonly IKeyValueStore _store;

        public VariantAssigner(IKeyValueStore store)
        {
            _store = store;
        }

        // A stored placement wins over the hash so a player keeps their variant even if the
        // weights are edited mid-experiment. A new experiment id places everyone again.
        public Assignment Resolve(Experiment experiment, string playerId)
        {
            if (experiment == null || experiment.Variants.Count == 0) return Assignment.None;

            if (_store.GetString(ExperimentKey, null) == experiment.Id)
            {
                var storedName = _store.GetString(VariantKey, null);
                foreach (var v in experiment.Variants)
                {
                    if (v.Name == storedName) return new Assignment(experiment.Id, v.Name, v.IconPosition);
                }
            }

            var picked = Pick(experiment, playerId);
            _store.SetString(ExperimentKey, experiment.Id);
            _store.SetString(VariantKey, picked.Name);
            _store.Save();
            return new Assignment(experiment.Id, picked.Name, picked.IconPosition);
        }

        // Weights are relative: 50/50, 1/1 and 30/30 all give an even split.
        internal static Variant Pick(Experiment experiment, string playerId)
        {
            long total = 0;
            foreach (var v in experiment.Variants) total += v.Weight;

            var bucket = Fnv1a(playerId + ":" + experiment.Id) % (ulong)total;
            ulong cumulative = 0;
            foreach (var v in experiment.Variants)
            {
                cumulative += (ulong)v.Weight;
                if (bucket < cumulative) return v;
            }
            return experiment.Variants[experiment.Variants.Count - 1];
        }

        // Stable across runs and platforms, unlike string.GetHashCode().
        internal static ulong Fnv1a(string value)
        {
            const ulong offset = 14695981039346656037UL;
            const ulong prime = 1099511628211UL;
            var hash = offset;
            foreach (var b in Encoding.UTF8.GetBytes(value ?? string.Empty))
            {
                hash ^= b;
                hash *= prime;
            }
            return hash;
        }
    }
}
