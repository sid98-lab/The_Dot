package com.sidlab.thedot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Dot customization: how the dot looks, where it starts and how its speed changes as
 * it grows. Shared by the real dot (DotService / DotView) and the previews, so they
 * always agree.
 *
 * Free for now. Later this may become an in-app purchase: see [FREE].
 */
object DotLook {

    /** Everything here is free in 1.0.1. Flip this when customization becomes a purchase. */
    const val FREE = true

    // ---------------------------------------------------------------- colour

    /** Black first: the default. */
    val COLORS = intArrayOf(
        Color.BLACK,
        0xFF5B5B5B.toInt(), // graphite
        0xFFE5484D.toInt(), // red
        0xFFF76B15.toInt(), // orange
        0xFFFFC53D.toInt(), // yellow
        0xFF30A46C.toInt(), // green
        0xFF0090FF.toInt(), // blue
        0xFF8E4EC6.toInt(), // purple
    )
    val COLOR_NAMES = listOf("Black", "Graphite", "Red", "Orange", "Yellow", "Green", "Blue", "Purple")

    // ---------------------------------------------------------------- opacity

    /**
     * Five stops from Soft to Solid. The centre always stays fully dark; lower stops
     * fade the edge (a radial gradient), so the dot looks softer.
     */
    val EDGE_ALPHA = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)
    const val OPACITY_STOPS = 5
    const val DEFAULT_OPACITY = 4 // Solid

    // ---------------------------------------------------------------- where it starts

    const val BOTTOM_RIGHT = 0
    const val BOTTOM_LEFT = 1
    const val TOP_RIGHT = 2
    const val TOP_LEFT = 3
    const val CENTRE = 4
    val POSITION_LABELS = listOf("Bottom right", "Bottom left", "Top right", "Top left", "Centre")
    const val DEFAULT_POSITION = BOTTOM_RIGHT

    /** Top corners sit this far down, below the status bar and most apps' top bars. */
    private const val TOP_DP = 96f

    /** Where the dot starts in an area [w] x [h] pixels, with [dp] pixels per dp. */
    fun startPoint(position: Int, w: Float, h: Float, dp: Float): PointF {
        val side = DotService.START_RIGHT_DP * dp
        val bottom = DotService.START_BOTTOM_DP * dp
        val top = TOP_DP * dp
        return when (position) {
            BOTTOM_LEFT -> PointF(side, h - bottom)
            TOP_RIGHT -> PointF(w - side, top)
            TOP_LEFT -> PointF(side, top)
            CENTRE -> PointF(w / 2f, h / 2f)
            else -> PointF(w - side, h - bottom)
        }
    }

    // ---------------------------------------------------------------- growth speed

    /**
     * Speed at the start and near the end, five stops each: Slow, a bit slow, Normal,
     * a bit fast, Fast. Each multiplies the swipes a jump takes (from How fast it
     * grows), blending from the start setting on the first jump to the end setting
     * on the last. Normal / Normal is the 1.0.0 behaviour.
     */
    val SPEED_SWIPES = floatArrayOf(1.6f, 1.3f, 1f, 0.75f, 0.5f)
    const val SPEED_STOPS = 5
    const val DEFAULT_SPEED = 2

    /** Swipes needed for jump number [jump] (0 = the first) when one jump normally takes [base]. */
    fun swipesForJump(base: Int, jump: Int, start: Int, end: Int): Int {
        val t = (jump.toFloat() / (Growth.STEPS - 1)).coerceIn(0f, 1f)
        val a = SPEED_SWIPES[start.coerceIn(0, SPEED_STOPS - 1)]
        val b = SPEED_SWIPES[end.coerceIn(0, SPEED_STOPS - 1)]
        return max(1, (base * (a + (b - a) * t)).roundToInt())
    }

    // ---------------------------------------------------------------- the photo

    /** A photo picked as the dot, copied into The Dot's own private storage. */
    fun imageFile(context: Context): File = File(context.filesDir, "dot_image.jpg")

    private var cachedBitmap: Bitmap? = null
    private var cachedStamp = 0L

    /** The dot's photo, or null. Decoded once and kept while the file doesn't change. */
    fun image(context: Context): Bitmap? {
        if (!Prefs.dotUsesImage(context)) return null
        val file = imageFile(context)
        if (!file.exists()) return null
        val stamp = file.lastModified()
        cachedBitmap?.let { if (stamp == cachedStamp) return it }
        val bmp = try {
            BitmapFactory.decodeFile(file.path)
        } catch (e: Throwable) {
            null
        }
        cachedBitmap = bmp
        cachedStamp = stamp
        return bmp
    }
}

/**
 * Draws the dot in the chosen style: a colour (solid, or fading at the edge) or a
 * photo cropped to a circle. Ghosts, the preview and the real dot all use it.
 */
class DotPainter {

    var color = Color.BLACK
    var image: Bitmap? = null
    /** 1 = solid to the edge; 0 = fades to see-through at the edge. */
    var edge = 1f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    private val matrix = Matrix()

    /** A grey for the drag trail when the dot is a photo. */
    val ghostColor: Int get() = if (image != null) 0xFF444444.toInt() else color

    fun load(context: Context): DotPainter {
        color = DotLook.COLORS[Prefs.dotColor(context).coerceIn(0, DotLook.COLORS.size - 1)]
        image = DotLook.image(context)
        edge = DotLook.EDGE_ALPHA[Prefs.dotOpacity(context).coerceIn(0, DotLook.OPACITY_STOPS - 1)]
        return this
    }

    fun draw(canvas: Canvas, cx: Float, cy: Float, r: Float, alpha: Int = 255) {
        if (r <= 0f) return
        val bmp = image
        if (bmp == null) {
            paint.shader = if (edge >= 0.999f) null else gradient(cx, cy, r, color)
            paint.color = color
            paint.alpha = alpha
            canvas.drawCircle(cx, cy, r, paint)
            paint.shader = null
            return
        }
        // The photo, scaled to cover the circle and centred on it.
        val scale = 2f * r / minOf(bmp.width, bmp.height)
        matrix.reset()
        matrix.setScale(scale, scale)
        matrix.postTranslate(cx - bmp.width * scale / 2f, cy - bmp.height * scale / 2f)
        val shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        shader.setLocalMatrix(matrix)
        if (edge >= 0.999f) {
            paint.shader = shader
            paint.alpha = alpha
            canvas.drawCircle(cx, cy, r, paint)
            paint.shader = null
            return
        }
        // Soft edge on a photo: draw it, then fade its edge with a gradient mask.
        val save = canvas.saveLayer(cx - r, cy - r, cx + r, cy + r, null)
        paint.shader = shader
        paint.alpha = alpha
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null
        mask.shader = gradient(cx, cy, r, Color.BLACK)
        canvas.drawCircle(cx, cy, r, mask)
        mask.shader = null
        canvas.restoreToCount(save)
    }

    /** Solid in the middle, fading to [edge] opacity at the rim. */
    private fun gradient(cx: Float, cy: Float, r: Float, c: Int): RadialGradient {
        val rim = Color.argb((edge * 255).roundToInt(), Color.red(c), Color.green(c), Color.blue(c))
        return RadialGradient(cx, cy, r, intArrayOf(c, c, rim), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    }
}
