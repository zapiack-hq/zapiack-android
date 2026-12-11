package com.zapiack.push

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.view.Gravity
import android.os.Build
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.zapiack.push.core.LayoutTree
import com.zapiack.push.core.Look
import com.zapiack.push.core.Live
import com.zapiack.push.core.PushBlock

/**
 * Draws a push template laid out on the grid. The server cuts the design into rows and stacks; each row shares its width by the
 * columns its parts take (one prebuilt cell per weight, since a notification cannot set a weight in code), and each element gets
 * the height it was given on Android 12 and later. Buttons are drawn where they were placed and work when tapped.
 */
internal object LayoutNotification {
    private val CELLS = intArrayOf(
        R.layout.zapiack_cell_w1, R.layout.zapiack_cell_w2, R.layout.zapiack_cell_w3, R.layout.zapiack_cell_w4, R.layout.zapiack_cell_w5, R.layout.zapiack_cell_w6,
        R.layout.zapiack_cell_w7, R.layout.zapiack_cell_w8, R.layout.zapiack_cell_w9, R.layout.zapiack_cell_w10, R.layout.zapiack_cell_w11, R.layout.zapiack_cell_w12,
        R.layout.zapiack_cell_w13, R.layout.zapiack_cell_w14, R.layout.zapiack_cell_w15, R.layout.zapiack_cell_w16, R.layout.zapiack_cell_w17, R.layout.zapiack_cell_w18,
        R.layout.zapiack_cell_w19, R.layout.zapiack_cell_w20, R.layout.zapiack_cell_w21, R.layout.zapiack_cell_w22, R.layout.zapiack_cell_w23, R.layout.zapiack_cell_w24,
    )
    /** The tallest an opened notification may be. A taller design is scaled to fit rather than cut off. */
    private const val MAX_HEIGHT_DP = 240f
    /** What Android keeps for itself at the sides of an opened notification: margins and the app icon's column. */
    private const val SYSTEM_WIDTH_DP = 128
    /** The card's own padding, left and right. */
    private const val CARD_PADDING_DP = 24

    class Content(
        val title: String,
        val body: String?,
        val live: List<Live>,
        val actions: List<PushBlock.Action>,
        val texts: List<String>,
        /** Buttons' own icons, already fetched, by button number. */
        val icons: Map<Int, Bitmap>,
        val looks: Map<String, Look>,
        val thumbnail: Bitmap?,
        val picture: Bitmap?,
        val background: String?,
        val receivedAt: Long,
        val ended: Boolean,
        /** The tap for the n-th button. */
        val actionIntent: (Int) -> PendingIntent,
    )

    /** Fills in the builder. Returns when a timer ends (ms since 1970) if the notification should be drawn again then. */
    fun apply(context: Context, builder: NotificationCompat.Builder, tree: LayoutTree.Node, content: Content): Long? {
        val now = System.currentTimeMillis()
        val timer = content.live.filterIsInstance<Live.Timer>().firstOrNull()
        val endsAt = timer?.endsAt(content.receivedAt)
        val finished = content.ended || (endsAt != null && endsAt <= now)

        val big = root(context, tree, content, now, endsAt, finished)
        // The designed card is for the opened notification only. Collapsed and dropping down, Android cuts off anything taller
        // than a line or two, and how tall that is differs between phones, so those show a row that is sure to fit.
        val small = compact(context, content, now, endsAt, finished)
        builder
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(small)
            .setCustomHeadsUpContentView(small)
            .setCustomBigContentView(big)
            .setOnlyAlertOnce(true)
        if (endsAt != null && Build.VERSION.SDK_INT >= 26) builder.setTimeoutAfter((endsAt - now).coerceAtLeast(0) + 3_600_000)
        return if (timer != null && endsAt != null && !finished) endsAt else null
    }

    private fun root(context: Context, tree: LayoutTree.Node, c: Content, now: Long, endsAt: Long?, finished: Boolean): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.zapiack_layout_root)
        val bg = c.background?.let { runCatching { Color.parseColor(it) }.getOrNull() }
        if (bg != null) {
            v.setViewVisibility(R.id.zapiack_live_bg, View.VISIBLE)
            v.setInt(R.id.zapiack_live_bg, "setColorFilter", bg)
        }
        val ink = bg?.let { if (StyledNotification.isLight(it)) Color.parseColor("#111827") else Color.WHITE }
        val height = (LayoutTree.rows(tree) * LayoutTree.ROW_DP + 24).toFloat()
        val fit = Fit(
            width = (context.resources.configuration.screenWidthDp - SYSTEM_WIDTH_DP - CARD_PADDING_DP).coerceAtLeast(200).toFloat(),
            scale = (MAX_HEIGHT_DP / height).coerceAtMost(1f),
        )
        v.addView(R.id.zapiack_tree, node(context, tree, c, ink, now, endsAt, finished, fit))
        return v
    }

    /** The room an element has: its width on this screen, and how much the design had to shrink to fit its height. */
    private data class Fit(val width: Float, val scale: Float)

    /** Picture, title, one line, a running timer and the first two buttons, in the design's colours. */
    private fun compact(context: Context, c: Content, now: Long, endsAt: Long?, finished: Boolean): RemoteViews {
        val row = RemoteViews(context.packageName, R.layout.zapiack_compact)
        val bg = c.background?.let { runCatching { Color.parseColor(it) }.getOrNull() }
        if (bg != null) {
            row.setViewVisibility(R.id.zapiack_live_bg, View.VISIBLE)
            row.setInt(R.id.zapiack_live_bg, "setColorFilter", bg)
        }
        val ink = bg?.let { if (StyledNotification.isLight(it)) Color.parseColor("#111827") else Color.WHITE }
        // On a narrow phone the words and the buttons need the room more than the picture does.
        val roomy = context.resources.configuration.screenWidthDp - SYSTEM_WIDTH_DP >= 220
        c.thumbnail?.takeIf { roomy }?.let {
            val shape = c.looks["i"]?.shape
            row.setImageViewBitmap(R.id.zapiack_compact_image, if (shape == "square") it else Pictures.shaped(it, shape == "circle"))
            row.setViewVisibility(R.id.zapiack_compact_image, View.VISIBLE)
        }
        row.setTextViewText(R.id.zapiack_compact_title, c.title)
        (c.looks["t"]?.color?.let { Color.parseColor(it) } ?: ink)?.let { row.setTextColor(R.id.zapiack_compact_title, it) }
        val own = ownBody(c)
        val line = own.ifBlank { c.texts.firstOrNull().orEmpty() }
        if (line.isBlank()) row.setViewVisibility(R.id.zapiack_compact_line, View.GONE) else row.setTextViewText(R.id.zapiack_compact_line, line)
        (c.looks[if (own.isBlank()) "x0" else "b"]?.color?.let { Color.parseColor(it) } ?: ink?.let { soft(it) })?.let { row.setTextColor(R.id.zapiack_compact_line, it) }

        if (endsAt != null && !finished && Build.VERSION.SDK_INT >= 24) {
            row.setChronometer(R.id.zapiack_compact_timer, SystemClock.elapsedRealtime() + (endsAt - now), null, true)
            row.setChronometerCountDown(R.id.zapiack_compact_timer, true)
            row.setViewVisibility(R.id.zapiack_compact_timer, View.VISIBLE)
            ink?.let { row.setTextColor(R.id.zapiack_compact_timer, it) }
        }

        // Only buttons with an icon: a label would not fit beside the writing. All of them show once the notification is opened.
        val slots = intArrayOf(R.id.zapiack_compact_a0, R.id.zapiack_compact_a1)
        var slot = 0
        for ((index, action) in c.actions.withIndex()) {
            if (slot == slots.size) break
            val art = c.icons[index] ?: action.icon?.let { Pictures.ICONS[it] }?.let { Pictures.icon(context, it, colours(action, index, ink).second) } ?: continue
            row.setImageViewBitmap(slots[slot], Pictures.round(art, colours(action, index, ink).first, action.raised))
            row.setContentDescription(slots[slot], action.title)
            row.setViewVisibility(slots[slot], View.VISIBLE)
            row.setOnClickPendingIntent(slots[slot], c.actionIntent(index))
            slot++
        }
        return row
    }

    private fun node(context: Context, n: LayoutTree.Node, c: Content, ink: Int?, now: Long, endsAt: Long?, finished: Boolean, fit: Fit): RemoteViews {
        val v = RemoteViews(context.packageName, if (n.row) R.layout.zapiack_tree_row else R.layout.zapiack_tree_col)
        val total = n.children.sumOf { it.weight }.coerceAtLeast(1)
        for (child in n.children) {
            val own = if (n.row) fit.copy(width = fit.width * child.weight / total) else fit
            val inner: RemoteViews? = when (child) {
                is LayoutTree.Child.Sub -> node(context, child.node, c, ink, now, endsAt, finished, own)
                is LayoutTree.Child.Element -> element(context, child, c, ink, now, endsAt, finished, own)
                is LayoutTree.Child.Space -> if (n.row) null else space(context, child.weight, fit.scale)
            }
            if (n.row) {
                val cell = RemoteViews(context.packageName, CELLS[child.weight.coerceIn(1, CELLS.size) - 1])
                inner?.let { cell.addView(R.id.zapiack_cell, it) }
                v.addView(R.id.zapiack_container, cell)
            } else if (inner != null) {
                v.addView(R.id.zapiack_container, inner)
            }
        }
        return v
    }

    /** Empty rows in a stack: set exactly on Android 12 and later, built from fixed steps before that. */
    private fun space(context: Context, rows: Int, scale: Float): RemoteViews {
        val dp = (rows * LayoutTree.ROW_DP * scale).toInt()
        if (Build.VERSION.SDK_INT >= 31) {
            val s = RemoteViews(context.packageName, R.layout.zapiack_space_8)
            s.setViewLayoutHeight(R.id.zapiack_space, dp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
            return s
        }
        val holder = RemoteViews(context.packageName, R.layout.zapiack_tree_col)
        var left = dp
        for ((size, layout) in listOf(64 to R.layout.zapiack_space_64, 32 to R.layout.zapiack_space_32, 16 to R.layout.zapiack_space_16, 8 to R.layout.zapiack_space_8)) {
            while (left >= size) {
                holder.addView(R.id.zapiack_container, RemoteViews(context.packageName, layout))
                left -= size
            }
        }
        return holder
    }

    private fun element(context: Context, e: LayoutTree.Child.Element, c: Content, ink: Int?, now: Long, endsAt: Long?, finished: Boolean, fit: Fit): RemoteViews? {
        val tall = e.rows * LayoutTree.ROW_DP * fit.scale
        val writing = e.ref == "t" || e.ref == "b" || e.ref.startsWith("x")
        val pkg = context.packageName
        val inner: RemoteViews = when {
            e.ref == "t" -> RemoteViews(pkg, R.layout.zapiack_el_title).apply { write(this, c.title, c.looks["t"], ink, tall, 15) }
            // The body of a push also carries the extra lines, for places that cannot draw a layout; here each has its own place.
            e.ref == "b" -> RemoteViews(pkg, R.layout.zapiack_el_text).apply { write(this, ownBody(c), c.looks["b"], ink?.let { soft(it) }, tall, 14) }
            e.ref.startsWith("x") -> {
                val line = c.texts.getOrNull(e.ref.drop(1).toIntOrNull() ?: return null) ?: return null
                RemoteViews(pkg, R.layout.zapiack_el_text).apply { write(this, line, c.looks[e.ref], ink?.let { soft(it) }, tall, 14) }
            }
            e.ref == "i" || e.ref == "p" -> {
                val bitmap = (if (e.ref == "i") c.thumbnail else c.picture) ?: return null
                val look = c.looks[e.ref]?.shape
                RemoteViews(pkg, R.layout.zapiack_el_image).apply {
                    setImageViewBitmap(R.id.zapiack_image, if (look == null || look == "square") bitmap else Pictures.shaped(bitmap, look == "circle"))
                    // A circle must be shown whole, not cropped to the cell again.
                    if (look == "circle") setInt(R.id.zapiack_image, "setBackgroundColor", Color.TRANSPARENT)
                }
            }
            e.ref.startsWith("a") -> {
                val index = e.ref.drop(1).toIntOrNull() ?: return null
                val action = c.actions.getOrNull(index) ?: return null
                button(context, action, index, c, ink, fit.width - 4, tall)
            }
            e.ref.startsWith("l") -> {
                val live = c.live.getOrNull(e.ref.drop(1).toIntOrNull() ?: return null) ?: return null
                when (live) {
                    is Live.Timer -> RemoteViews(pkg, R.layout.zapiack_el_timer).also { LiveNotification.timer(it, live, now, endsAt, finished, ink) }
                    is Live.Progress -> RemoteViews(pkg, R.layout.zapiack_el_progress).also { LiveNotification.progress(it, live, ink) }
                    is Live.Counter -> RemoteViews(pkg, R.layout.zapiack_el_text).apply {
                        setTextViewText(R.id.zapiack_text, listOf(live.value, live.label).filter { it.isNotBlank() }.joinToString(" "))
                        (live.color?.let { Color.parseColor(it) } ?: ink)?.let { setTextColor(R.id.zapiack_text, it) }
                    }
                    is Live.Badge -> RemoteViews(pkg, R.layout.zapiack_el_badge).apply {
                        setTextViewText(R.id.zapiack_live_badge, live.text)
                        live.color?.let { LiveNotification.tint(this, R.id.zapiack_live_badge, Color.parseColor(it)) }
                    }
                    // Dates arrive written out by the server, in the reader's words.
                    is Live.DateText -> RemoteViews(pkg, R.layout.zapiack_el_text).apply {
                        setTextViewText(R.id.zapiack_text, live.value)
                        ink?.let { setTextColor(R.id.zapiack_text, it) }
                    }
                }
            }
            else -> return null
        }
        val box = RemoteViews(pkg, R.layout.zapiack_el_box)
        box.addView(R.id.zapiack_box, inner)
        if (writing) {
            // Writing takes the height it needs: fixing it would slice letters in half on a phone with larger text.
            val side = (2 * context.resources.displayMetrics.density).toInt()
            box.setViewPadding(R.id.zapiack_box, side, 0, side, 0)
        } else if (Build.VERSION.SDK_INT >= 31) {
            box.setViewLayoutHeight(R.id.zapiack_box, tall, TypedValue.COMPLEX_UNIT_DIP)
        }
        return box
    }

    private fun soft(color: Int) = (color and 0x00FFFFFF) or (0xCC shl 24)

    private fun ownBody(c: Content): String {
        var body = c.body ?: ""
        for (line in c.texts.asReversed()) body = body.removeSuffix(line).removeSuffix("\n")
        return body
    }

    /** Puts writing in a text view with the design's size, colour, weight and alignment, where it gave them. */
    private fun write(v: RemoteViews, text: String, look: Look?, fallback: Int?, tall: Float, usualSize: Int) {
        // As many whole lines as its box holds; the rest ends in "…".
        v.setInt(R.id.zapiack_text, "setMaxLines", (tall / ((look?.size ?: usualSize) * 1.3f)).toInt().coerceIn(1, 4))
        val styled = SpannableString(text)
        val span: Any? = when (look?.weight) {
            "bold" -> StyleSpan(Typeface.BOLD)
            "medium" -> TypefaceSpan("sans-serif-medium")
            "regular" -> TypefaceSpan("sans-serif")
            else -> null
        }
        span?.let { styled.setSpan(it, 0, styled.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE) }
        v.setTextViewText(R.id.zapiack_text, styled)
        (look?.color?.let { Color.parseColor(it) } ?: fallback)?.let { v.setTextColor(R.id.zapiack_text, it) }
        look?.size?.let { v.setTextViewTextSize(R.id.zapiack_text, TypedValue.COMPLEX_UNIT_SP, it.toFloat()) }
        look?.align?.let { v.setInt(R.id.zapiack_text, "setGravity", if (it == "center") Gravity.CENTER_HORIZONTAL else Gravity.END) }
    }

    /** A button's fill and writing colours: the design's own where it gave them. */
    private fun colours(action: PushBlock.Action, index: Int, ink: Int?): Pair<Int, Int> {
        val primary = index == 0
        val chosen = action.fill?.let { Color.parseColor(it) }
        val fill = chosen ?: if (primary) (ink ?: Color.parseColor("#111113")) else Color.argb(36, 127, 127, 127)
        val text = action.textColor?.let { Color.parseColor(it) }
            ?: chosen?.let { if (StyledNotification.isLight(it)) Color.parseColor("#111827") else Color.WHITE }
            ?: if (primary) (if (ink == Color.WHITE) Color.parseColor("#111113") else Color.WHITE) else (ink ?: Color.parseColor("#111113"))
        return fill to text
    }

    /** How wide a label draws at this size, in dp, with the person's own text size taken into account. */
    private fun widthOf(context: Context, label: String, sp: Float): Float {
        val metrics = context.resources.displayMetrics
        val paint = Paint().apply {
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, metrics)
            typeface = Typeface.DEFAULT_BOLD
        }
        return paint.measureText(label) / metrics.density
    }

    /**
     * Fits itself to the room it has: icon beside label, then the same a little smaller, then icon above label where the button is
     * tall enough, and only then the label alone.
     */
    private fun button(context: Context, action: PushBlock.Action, index: Int, c: Content, ink: Int?, width: Float, tall: Float): RemoteViews {
        val (fill, text) = colours(action, index, ink)
        // Their own picture is shown as it is; a built-in icon takes the button's text colour. If their picture could not be
        // fetched, a built-in one named beside it still shows.
        val art = c.icons[index] ?: action.icon?.let { Pictures.ICONS[it] }?.let { Pictures.icon(context, it, text) }

        val v: RemoteViews
        if (action.round && art != null) {
            v = RemoteViews(context.packageName, R.layout.zapiack_el_round_button)
            v.setImageViewBitmap(R.id.zapiack_button, Pictures.round(art, fill, action.raised))
            v.setContentDescription(R.id.zapiack_button, action.title)
        } else if (art != null) {
            val beside = widthOf(context, action.title, 13f) + 16 + 6 + 16
            val smaller = widthOf(context, action.title, 11.5f) + 16 + 6 + 8
            val stacked = beside > width && smaller > width && tall >= 36
            v = RemoteViews(context.packageName, if (stacked) R.layout.zapiack_el_stacked_button else R.layout.zapiack_el_icon_button)
            LiveNotification.tint(v, R.id.zapiack_button, fill)
            v.setImageViewBitmap(R.id.zapiack_button_icon, art)
            v.setTextViewText(R.id.zapiack_button_label, action.title)
            v.setTextColor(R.id.zapiack_button_label, text)
            if (stacked && widthOf(context, action.title, 11f) + 8 > width) v.setTextViewTextSize(R.id.zapiack_button_label, TypedValue.COMPLEX_UNIT_SP, 9.5f)
            if (!stacked && beside > width) {
                val px = (4 * context.resources.displayMetrics.density).toInt()
                v.setViewPadding(R.id.zapiack_button, px, 0, px, 0)
                v.setTextViewTextSize(R.id.zapiack_button_label, TypedValue.COMPLEX_UNIT_SP, 11.5f)
                // Still no room: the words matter more than the picture.
                if (smaller > width) v.setViewVisibility(R.id.zapiack_button_icon, View.GONE)
            }
        } else {
            v = RemoteViews(context.packageName, R.layout.zapiack_el_button)
            v.setTextViewText(R.id.zapiack_button, action.title)
            LiveNotification.tint(v, R.id.zapiack_button, fill)
            v.setTextColor(R.id.zapiack_button, text)
            if (widthOf(context, action.title, 13f) + 20 > width) v.setTextViewTextSize(R.id.zapiack_button, TypedValue.COMPLEX_UNIT_SP, 11.5f)
        }
        v.setOnClickPendingIntent(R.id.zapiack_button, c.actionIntent(index))
        return v
    }
}
