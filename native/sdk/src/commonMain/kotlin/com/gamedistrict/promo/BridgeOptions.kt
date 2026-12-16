package com.gamedistrict.promo

import com.gamedistrict.promo.data.OptionsMessage

/** Parses the `options` message C# passes to `start` (design §3.5). */
class BridgeOptions private constructor(val options: GDPromoOptions, val verbose: Boolean) {
    companion object {
        fun parse(json: String?): BridgeOptions? {
            val p = OptionsMessage.parse(json) ?: return null
            val o = GDPromoOptions().apply {
                host = p.host; playerId = p.player; experimentId = p.experimentId; variant = p.variant
                legacyEventsPath = p.legacyEventsPath; promotedGamesJson = p.promotedGamesJson
            }
            return BridgeOptions(o, p.verbose)
        }
    }
}
