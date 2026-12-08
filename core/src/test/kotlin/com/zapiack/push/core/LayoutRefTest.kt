package com.zapiack.push.core

import kotlin.test.Test
import kotlin.test.assertEquals

class LayoutRefTest {
    @Test
    fun keepsEveryKindOfElementTheServerSends() {
        // Exactly what Zapiack sends for a design with extra lines of writing, live elements and six buttons.
        val refs = listOf("t", "b", "i", "p", "x0", "x11", "l0", "a0", "a5")
        val children = refs.joinToString(",") { """{"w":2,"e":"$it","h":2}""" }
        val tree = LayoutTree.fromData(mapOf("zp_layout" to """{"d":"c","c":[$children]}"""))!!
        assertEquals(refs, LayoutTree.refs(tree))
    }
}
