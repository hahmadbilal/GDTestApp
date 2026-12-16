package com.gamedistrict.promo.data

import kotlin.test.Test
import kotlin.test.assertEquals

class JsonWriterTest {
    @Test fun requestBodyHasTheContractKeys() {
        val body = PromoRequestBody.build("key-1", "p\"1", listOf("com.a.b", "com.c.d"), 7, "0.1.0", "android", "unity")
        assertEquals("""{"app_key":"key-1","player":"p\"1","installed":["com.a.b","com.c.d"],"level":7,"sdk_version":"0.1.0","platform":"android","host":"unity","capabilities":{"formats":["icon_fullscreen"],"creatives":["still"]}}""", body)
    }

    @Test fun emptyInstalledListAndEscapes() {
        val body = PromoRequestBody.build("k", "a\\b\n\u0001é", emptyList(), 0, "v", "ios", "native")
        assertEquals("""{"app_key":"k","player":"a\\b\n\u0001é","installed":[],"level":0,"sdk_version":"v","platform":"ios","host":"native","capabilities":{"formats":["icon_fullscreen"],"creatives":["still"]}}""", body)
    }

    @Test fun writtenJsonReadsBack() {
        val body = PromoRequestBody.build("k", "\"\\/\t玩家🙂", listOf("x.y"), 3, "v", "ios", "unity")
        val o = JsonReader.parse(body) as JsonValue.Obj
        assertEquals("\"\\/\t玩家🙂", o.str("player"))
        assertEquals(3L, o.long("level", 0))
    }
}
