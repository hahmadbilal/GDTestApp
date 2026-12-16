package com.gamedistrict.promo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Slice S4/S5: options JSON from C# (design §3.5; contracts/schemas/bridge-message.schema.json). */
class BridgeOptionsTest {
    @Test fun readsEveryField() {
        val o = BridgeOptions.parse("""{"v":1,"type":"options","host":"unity","verbose":true,"player":"$PLAYER",
            "experiment_id":"icon_position_test","variant":"left","legacy_events_path":"/data/x/events.json",
            "promoted_games":[{"package":"com.example.game2","ios_scheme":"gdgame2"}],"later":{"x":1}}""")!!
        assertEquals("unity", o.options.host)
        assertTrue(o.verbose)
        assertEquals(PLAYER, o.options.playerId)
        assertEquals("icon_position_test", o.options.experimentId)
        assertEquals("left", o.options.variant)
        assertEquals("/data/x/events.json", o.options.legacyEventsPath)
        assertEquals("""[{"package":"com.example.game2","ios_scheme":"gdgame2"}]""", o.options.promotedGamesJson)
    }

    @Test fun defaultsForMissingFields() {
        val o = BridgeOptions.parse("""{"v":1,"type":"options"}""")!!
        assertEquals("unity", o.options.host)
        assertFalse(o.verbose)
        assertNull(o.options.playerId)
    }

    @Test fun refusesAnotherMajorVersionOrType() {
        assertNull(BridgeOptions.parse("""{"v":2,"type":"options"}"""))
        assertNull(BridgeOptions.parse("""{"v":1,"type":"state"}"""))
        assertNull(BridgeOptions.parse("not json"))
        assertNull(BridgeOptions.parse(null))
    }
}
