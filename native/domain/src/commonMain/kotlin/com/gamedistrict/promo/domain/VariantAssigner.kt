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
    fun resolve(experiment: Experiment?, playerId: String, serverVariant: String? = null): Assignment {
        if (experiment == null || experiment.variants.isEmpty()) return Assignment.NONE
        // SRS FR-32: the server's choice wins when it names a variant of this experiment, and is stored.
        experiment.variants.firstOrNull { it.name == serverVariant }?.let {
            store.setString(EXPERIMENT_KEY, experiment.id); store.setString(VARIANT_KEY, it.name)
            return Assignment(experiment.id, it.name, it.iconPosition)
        }
        if (store.getString(EXPERIMENT_KEY) == experiment.id) {
            val stored = store.getString(VARIANT_KEY)
            experiment.variants.firstOrNull { it.name == stored }?.let { return Assignment(experiment.id, it.name, it.iconPosition) }
        }
        val picked = VariantPicker.pick(experiment, playerId)
        store.setString(EXPERIMENT_KEY, experiment.id)
        store.setString(VARIANT_KEY, picked.name)
        return Assignment(experiment.id, picked.name, picked.iconPosition)
    }

    /** SRS FR-70: takes the C# backend's assignment when the core has none stored yet. */
    fun import(experimentId: String?, variant: String?) {
        if (experimentId.isNullOrEmpty() || variant.isNullOrEmpty() || store.getString(EXPERIMENT_KEY) != null) return
        store.setString(EXPERIMENT_KEY, experimentId); store.setString(VARIANT_KEY, variant)
    }

    companion object {
        // Prefixed: Unity's PlayerPrefs share NSUserDefaults on iOS (design §4).
        const val EXPERIMENT_KEY = "gdpromo.core.experiment_id"
        const val VARIANT_KEY = "gdpromo.core.variant"
    }
}
