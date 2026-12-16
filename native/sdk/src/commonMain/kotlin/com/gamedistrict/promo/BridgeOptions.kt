package com.gamedistrict.promo

/** Parses the `options` message C# passes to `start` (design §3.5). */
class BridgeOptions private constructor(val options: GDPromoOptions, val verbose: Boolean) {
    companion object {
        fun parse(json: String?): BridgeOptions? = TODO("S4")
    }
}
