package com.sidlab.thedot

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import kotlin.math.max
import kotlin.math.min

/**
 * Dot customization: the dot's colour (or a photo), its opacity, where it starts and
 * how its speed changes as it grows, with a live preview. Free for now (DotLook.FREE).
 */
class CustomizeActivity : Activity() {

    private lateinit var ui: Ui
    private lateinit var preview: PreviewView
    private lateinit var photoNote: TextView
    private lateinit var photoLinks: LinearLayout
    private val swatches = ArrayList<SwatchView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = Ui(this)
        val c = ui.c
        val column = LinearLayout(this)

        column.addView(ui.backBar { finish() })
        column.addView(ui.title("Dot customization"))
        column.addView(
            ui.text(
                "Make the dot yours. Colour and opacity change straight away; where it starts and " +
                    "its speed apply the next time it starts fresh.",
                15f, c.muted, topDp = 12,
            ),
        )

        preview = PreviewView(this).apply {
            setColors(c.text, c.screen)
            intensity = AutoDot.effectiveStop(this@CustomizeActivity)
            layoutParams = LinearLayout.LayoutParams(ui.dp(112), ui.dp(224)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = ui.dp(24)
            }
        }
        column.addView(preview)

        // Colour, or a photo.
        column.addView(ui.label("COLOUR", 36))
        val row = WrapLayout(this).apply {
            gapX = ui.dp(12)
            gapY = ui.dp(12)
            layoutParams = ui.params(12)
        }
        DotLook.COLORS.forEachIndexed { i, color ->
            val s = SwatchView(this, c.text, c.future).apply {
                this.color = color
                contentDescription = DotLook.COLOR_NAMES[i]
                setOnClickListener {
                    Prefs.setDotColor(this@CustomizeActivity, i)
                    showChoice()
                }
            }
            swatches.add(s)
            row.addView(s)
        }
        val photo = SwatchView(this, c.text, c.future).apply {
            icon = getDrawable(R.drawable.ic_image)?.mutate()?.apply { setTint(c.text) }
            contentDescription = "Use a photo"
            setOnClickListener {
                if (DotLook.imageFile(this@CustomizeActivity).exists()) {
                    Prefs.setDotUsesImage(this@CustomizeActivity, true)
                    showChoice()
                } else {
                    pickPhoto()
                }
            }
        }
        swatches.add(photo)
        row.addView(photo)
        column.addView(row)
        photoNote = ui.text("Your photo grows instead of the dot.", 13f, c.muted, topDp = 12)
        column.addView(photoNote)
        photoLinks = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = ui.params(4)
            addView(ui.link("Change photo", 0) { pickPhoto() })
            addView(
                ui.link("Remove photo", 0) {
                    DotLook.imageFile(this@CustomizeActivity).delete()
                    Prefs.setDotUsesImage(this@CustomizeActivity, false)
                    showChoice()
                }.apply {
                    (layoutParams as LinearLayout.LayoutParams).apply {
                        width = LinearLayout.LayoutParams.WRAP_CONTENT
                        marginStart = ui.dp(24)
                    }
                },
            )
            (getChildAt(0).layoutParams as LinearLayout.LayoutParams).width = LinearLayout.LayoutParams.WRAP_CONTENT
        }
        column.addView(photoLinks)

        // Opacity: the centre stays solid, the edge fades.
        column.addView(ui.label("OPACITY", 36))
        column.addView(ui.text("The centre stays solid. Lower it to soften the edge.", 13f, c.muted, topDp = 8))
        column.addView(
            stepper(DotLook.OPACITY_STOPS, Prefs.dotOpacity(this), "Soft", "", "Solid", "Opacity") {
                Prefs.setDotOpacity(this, it)
            },
        )

        // Where it starts.
        column.addView(ui.label("WHERE IT STARTS", 36))
        column.addView(ui.text("You can still drag it anywhere.", 13f, c.muted, topDp = 8))
        val current = Prefs.dotPosition(this)
        val choices = ArrayList<RadioButton>()
        column.addView(
            WrapLayout(this).apply {
                gapX = ui.dp(8)
                setPadding(ui.dp(6), 0, 0, 0)
                layoutParams = ui.params(4)
                DotLook.POSITION_LABELS.forEachIndexed { i, label ->
                    val r = ui.radio(label, i == current) {
                        Prefs.setDotPosition(this@CustomizeActivity, i)
                        choices.forEachIndexed { j, other -> if (j != i) other.isChecked = false }
                        preview.refreshLook()
                    }
                    r.layoutParams = android.view.ViewGroup.MarginLayoutParams(
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                    choices.add(r)
                    addView(r)
                }
            },
        )

        // Growth speed: how fast it grows early on, and once it's big.
        column.addView(ui.label("GROWTH SPEED", 36))
        column.addView(ui.text("How fast it grows at the start, and once it's big.", 13f, c.muted, topDp = 8))
        column.addView(ui.text("At the start", 15f, topDp = 20))
        column.addView(
            stepper(DotLook.SPEED_STOPS, Prefs.speedStart(this), "Slow", "Normal", "Fast", "Speed at the start") {
                Prefs.setSpeedStart(this, it)
            },
        )
        column.addView(ui.text("Near the end", 15f, topDp = 20))
        column.addView(
            stepper(DotLook.SPEED_STOPS, Prefs.speedEnd(this), "Slow", "Normal", "Fast", "Speed near the end") {
                Prefs.setSpeedEnd(this, it)
            },
        )

        column.addView(
            ui.link("Reset to default", 40) {
                Prefs.resetLook(this)
                recreate()
            }.apply { gravity = Gravity.CENTER },
        )

        ui.page(column)
        showChoice()
    }

    private fun stepper(
        stops: Int,
        now: Int,
        start: String,
        mid: String,
        end: String,
        name: String,
        save: (Int) -> Unit,
    ): FrictionStepper {
        val c = ui.c
        return FrictionStepper(this, stops, start, mid, end, name).apply {
            activeColor = c.text
            inactiveColor = c.future
            labelColor = c.muted
            setTypeface(ui.regular)
            stop = now
            onChange = { s ->
                save(s)
                preview.refreshLook()
            }
            layoutParams = ui.params(12)
        }
    }

    /** Marks the chosen colour or the photo, shows the photo links, and refreshes the preview. */
    private fun showChoice() {
        val usesPhoto = Prefs.dotUsesImage(this) && DotLook.imageFile(this).exists()
        val chosen = if (usesPhoto) swatches.size - 1 else Prefs.dotColor(this)
        swatches.forEachIndexed { i, s -> s.chosen = i == chosen }
        swatches.last().photo = if (DotLook.imageFile(this).exists()) DotLook.image(this) ?: thumbnail() else null
        photoNote.visibility = if (usesPhoto) View.VISIBLE else View.GONE
        photoLinks.visibility = if (usesPhoto) View.VISIBLE else View.GONE
        preview.refreshLook()
    }

    /** The photo even when a colour is chosen (DotLook.image only loads it when in use). */
    private fun thumbnail(): Bitmap? = try {
        BitmapFactory.decodeFile(DotLook.imageFile(this).path)
    } catch (e: Throwable) {
        null
    }

    // ---------------------------------------------------------------- the photo

    private fun pickPhoto() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*")
        } else {
            Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, PICK_PHOTO)
        } catch (e: Exception) {
            photoNote.text = "No photo picker found on this phone."
            photoNote.visibility = View.VISIBLE
        }
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PICK_PHOTO || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        Thread {
            val ok = savePhoto(uri)
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (ok) {
                    Prefs.setDotUsesImage(this, true)
                    photoNote.text = "Your photo grows instead of the dot."
                } else {
                    photoNote.text = "That photo couldn't be used. Try another one."
                    photoNote.visibility = View.VISIBLE
                }
                showChoice()
            }
        }.start()
    }

    /**
     * Copies the photo into The Dot's own private storage as a centred square,
     * 768 px across. It never leaves the phone.
     */
    private fun savePhoto(uri: Uri): Boolean = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIZE) sample *= 2
        val full = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IllegalStateException("no image")
        val side = min(full.width, full.height)
        val square = Bitmap.createBitmap(full, (full.width - side) / 2, (full.height - side) / 2, side, side)
        val out = Bitmap.createScaledBitmap(square, min(SIZE, side), min(SIZE, side), true)
        DotLook.imageFile(this).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        true
    } catch (e: Throwable) {
        false
    }

    companion object {
        private const val PICK_PHOTO = 7
        private const val SIZE = 768
    }
}

/** A 40dp round colour swatch (or the photo choice), with a ring when it's chosen. */
class SwatchView(context: Context, private val ringColor: Int, private val outline: Int) : View(context) {

    var color = Color.BLACK
    var icon: android.graphics.drawable.Drawable? = null
    var photo: Bitmap? = null
        set(value) { field = value; invalidate() }
    var chosen = false
        set(value) {
            field = value
            isSelected = value
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()

    init {
        isClickable = true
        isFocusable = true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val s = (40 * density).toInt()
        setMeasuredDimension(s, s)
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val outer = min(width, height) / 2f
        val inner = outer - 5f * density
        paint.shader = null
        paint.style = Paint.Style.FILL
        val bmp = photo
        when {
            bmp != null -> {
                val scale = 2f * inner / min(bmp.width, bmp.height)
                matrix.reset()
                matrix.setScale(scale, scale)
                matrix.postTranslate(cx - bmp.width * scale / 2f, cy - bmp.height * scale / 2f)
                paint.shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
                canvas.drawCircle(cx, cy, inner, paint)
                paint.shader = null
            }
            icon != null -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1f * density
                paint.color = outline
                canvas.drawCircle(cx, cy, inner, paint)
                val s = (20 * density).toInt()
                icon?.setBounds((cx - s / 2).toInt(), (cy - s / 2).toInt(), (cx + s / 2).toInt(), (cy + s / 2).toInt())
                icon?.draw(canvas)
            }
            else -> {
                paint.color = color
                canvas.drawCircle(cx, cy, inner, paint)
                // A hairline so black stays visible on the dark page.
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1f * density
                paint.color = outline
                canvas.drawCircle(cx, cy, inner, paint)
            }
        }
        if (chosen) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f * density
            paint.color = ringColor
            canvas.drawCircle(cx, cy, outer - 1f * density, paint)
        }
    }

    override fun onInitializeAccessibilityNodeInfo(info: android.view.accessibility.AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.isCheckable = true
        info.isChecked = chosen
    }
}
