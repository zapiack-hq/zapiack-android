package com.zapiack.push

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader

/** The bitmaps a laid-out notification is made of: shaped pictures and buttons with icons, drawn here so they look the same on every Android. */
internal object Pictures {
    val ICONS: Map<String, Int> = mapOf(
        "phone" to R.drawable.zapiack_ic_phone, "phone-off" to R.drawable.zapiack_ic_phone_off, "mic" to R.drawable.zapiack_ic_mic,
        "chat" to R.drawable.zapiack_ic_chat, "clock" to R.drawable.zapiack_ic_clock, "check" to R.drawable.zapiack_ic_check,
        "close" to R.drawable.zapiack_ic_close, "play" to R.drawable.zapiack_ic_play, "cart" to R.drawable.zapiack_ic_cart,
        "bell" to R.drawable.zapiack_ic_bell, "heart" to R.drawable.zapiack_ic_heart, "star" to R.drawable.zapiack_ic_star,
    )

    /** Square middle of the picture, with its corners rounded, or cut to a circle. */
    fun shaped(source: Bitmap, circle: Boolean): Bitmap {
        val side = minOf(source.width, source.height)
        val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        val out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        val radius = if (circle) side / 2f else side * 0.18f
        Canvas(out).drawRoundRect(RectF(0f, 0f, side.toFloat(), side.toFloat()), radius, radius, paint)
        return out
    }

    fun icon(context: Context, drawable: Int, color: Int, size: Int = 48): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        draw(context, Canvas(out), drawable, color, 0, size)
        return out
    }

    /** A filled circle with the icon in the middle. A raised one sits on a darker edge, as if it could be pressed. */
    fun round(icon: Bitmap, fill: Int, raised: Boolean): Bitmap {
        val size = 144
        val edge = if (raised) 10 else 0
        val out = Bitmap.createBitmap(size, size + edge, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (raised) {
            paint.color = darker(fill)
            canvas.drawCircle(size / 2f, size / 2f + edge, size / 2f, paint)
        }
        paint.color = fill
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        canvas.drawBitmap(icon, null, RectF(40f, 40f, 104f, 104f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun darker(color: Int) = Color.argb(Color.alpha(color), (Color.red(color) * 0.8f).toInt(), (Color.green(color) * 0.8f).toInt(), (Color.blue(color) * 0.8f).toInt())

    private fun draw(context: Context, canvas: Canvas, drawable: Int, color: Int, offset: Int, size: Int) {
        val d = context.resources.getDrawable(drawable, null).mutate()
        d.setTint(color)
        d.setBounds(offset, offset, offset + size, offset + size)
        d.draw(canvas)
    }
}
