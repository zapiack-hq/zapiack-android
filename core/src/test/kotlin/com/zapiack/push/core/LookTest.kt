package com.zapiack.push.core

import kotlin.test.Test
import kotlin.test.assertEquals

class LookTest {
    @Test
    fun readsLooksAndExtraLinesAndDropsWhatCannotBeDrawn() {
        val data = mapOf(
            "zp_look" to """{"t":{"s":18,"c":"#FFFFFF","w":"bold"},"x0":{"s":99,"c":"red","a":"center"},"i":{"r":"circle"}}""",
            "zp_text" to """["Weekly check-in"]""",
        )
        val looks = Look.fromData(data)
        assertEquals(Look(size = 18, color = "#FFFFFF", weight = "bold"), looks["t"])
        assertEquals(Look(align = "center"), looks["x0"])
        assertEquals("circle", looks["i"]?.shape)
        assertEquals(listOf("Weekly check-in"), Look.texts(data))
        assertEquals(emptyMap<String, Look>(), Look.fromData(mapOf("zp_look" to "not json")))
    }
}
