package com.zapiack.push.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * How the parts of a laid-out notification are styled (`zp_look`), and its extra lines of writing (`zp_text`). Everything is
 * checked here, so what reaches the drawing code is always safe to use.
 */
data class Look(
    val size: Int? = null,
    val color: String? = null,
    val weight: String? = null,
    val align: String? = null,
    /** A picture's shape: square, rounded or circle. */
    val shape: String? = null,
) {
    companion object {
        private val COLOUR = Regex("^#[0-9A-Fa-f]{6}$")

        /** Looks by element name, such as `t` for the title or `x0` for the first extra line. */
        fun fromData(data: Map<String, String?>): Map<String, Look> {
            val raw = data["zp_look"] ?: return emptyMap()
            val all = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
            return all.keys().asSequence().mapNotNull { ref ->
                val o = all.optJSONObject(ref) ?: return@mapNotNull null
                ref to Look(
                    size = o.optInt("s", 0).takeIf { it in 10..32 },
                    color = o.optString("c").takeIf { COLOUR.matches(it) },
                    weight = o.optString("w").takeIf { it == "regular" || it == "medium" || it == "bold" },
                    align = o.optString("a").takeIf { it == "center" || it == "right" },
                    shape = o.optString("r").takeIf { it == "square" || it == "rounded" || it == "circle" },
                )
            }.toMap()
        }

        fun texts(data: Map<String, String?>): List<String> {
            val raw = data["zp_text"] ?: return emptyList()
            val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
            return (0 until array.length()).map { array.optString(it) }
        }
    }
}
