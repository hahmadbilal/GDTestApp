package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.KeyValueStore
/** JVM target exists for fast tests; it has no platform main thread. */
class InMemoryStore : KeyValueStore {
    private val values = HashMap<String, String>()
    override fun getString(key: String) = values[key]
    override fun setString(key: String, value: String) { values[key] = value }
}
