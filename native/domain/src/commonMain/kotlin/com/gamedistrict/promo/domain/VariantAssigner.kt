package com.gamedistrict.promo.domain

import com.gamedistrict.promo.model.Experiment
import com.gamedistrict.promo.model.IconPosition

data class Assignment(val experimentId: String, val variantName: String, val iconPosition: IconPosition) {
    companion object { val NONE = Assignment("", "", IconPosition.TopRight) }
}

/**
 * Port of VariantAssigner.cs. A stored placement wins over the hash so a player keeps their variant
 * when weights change mid-experiment; a new experiment id places everyone again. Keys match the
 * C# PlayerPrefs keys so the legacy import (SRS FR-70) can copy them as they are.
 */
class VariantAssigner(private val store: KeyValueStore) {
    fun resolve(experiment: Experiment?, playerId: String): Assignment {
        if (experiment == null || experiment.variants.isEmpty()) return Assignment.NONE
        if (store.getString(EXPERIMENT_KEY) == experiment.id) {
            val stored = store.getString(VARIANT_KEY)
            experiment.variants.firstOrNull { it.name == stored }?.let { return Assignment(experiment.id, it.name, it.iconPosition) }
        }
        val picked = VariantPicker.pick(experiment, playerId)
        store.setString(EXPERIMENT_KEY, experiment.id)
        store.setString(VARIANT_KEY, picked.name)
        return Assignment(experiment.id, picked.name, picked.iconPosition)
    }

    companion object {
        const val EXPERIMENT_KEY = "gdpromo.experiment_id"
        const val VARIANT_KEY = "gdpromo.variant"
    }
}
