package com.gamedistrict.promo.domain

import com.gamedistrict.promo.model.Experiment
import com.gamedistrict.promo.model.Variant

/** Port of VariantAssigner.Pick / Fnv1a (C#). Must give the same variant for the same inputs. SRS FR-56. */
internal object VariantPicker {
    private const val OFFSET = 14695981039346656037UL
    private const val PRIME = 1099511628211UL

    fun fnv1a(value: String?): ULong {
        var hash = OFFSET
        for (b in (value ?: "").encodeToByteArray()) {
            hash = hash xor b.toUByte().toULong()
            hash *= PRIME
        }
        return hash
    }

    /** Weights are relative and already sanitized (> 0). */
    fun pick(experiment: Experiment, playerId: String): Variant {
        val total = experiment.variants.sumOf { it.weight.toLong() }.toULong()
        val bucket = fnv1a("$playerId:${experiment.id}") % total
        var cumulative = 0UL
        for (v in experiment.variants) {
            cumulative += v.weight.toULong()
            if (bucket < cumulative) return v
        }
        return experiment.variants.last()
    }
}
