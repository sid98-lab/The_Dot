package com.sidlab.thedot

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.min

/**
 * The Dot's colours, dark and light (the same values as the Figma variables).
 * The dot itself is always black, in both themes.
 */
class Palette(
    val dark: Boolean,
    val bg: Int,
    val text: Int,
    val muted: Int,
    val future: Int,
    val divider: Int,
    val surface: Int,
    val screen: Int,
    val statusOn: Int,
    val statusPaused: Int,
    /** The faint dots of the page background. */
    val grid: Int,
) {
    companion object {
        val DARK = Palette(
            dark = true,
            bg = hex("#0B0B0B"), text = hex("#FFFFFF"), muted = hex("#8A8A8A"), future = hex("#3A3A3A"),
            divider = hex("#262626"), surface = hex("#222222"), screen = hex("#EDEDED"),
            statusOn = hex("#3DDC84"), statusPaused = hex("#FFC83D"), grid = hex("#1F1F1F"),
        )
        val LIGHT = Palette(
            dark = false,
            bg = hex("#F7F7F5"), text = hex("#0B0B0B"), muted = hex("#6E6E6E"), future = hex("#D2D2D0"),
            divider = hex("#E3E3E0"), surface = hex("#FFFFFF"), screen = hex("#E8E8E5"),
            statusOn = hex("#1E9E55"), statusPaused = hex("#E0A100"), grid = hex("#E2E2DE"),
        )

        private fun hex(value: String): Int = Color.parseColor(value)

        /** Dark or light: your choice in The Dot, or the phone's own setting until you choose. */
        fun isDark(context: Context): Boolean = when (Prefs.theme(context)) {
            Prefs.THEME_DARK -> true
            Prefs.THEME_LIGHT -> false
            else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }

        fun of(context: Context): Palette = if (isDark(context)) DARK else LIGHT
    }
}

/**
 * Builds The Dot's screens in code, in the current theme: text styles, buttons,
 * rows, icons, centred dialogs and bottom sheets. One per activity.
 */
class Ui(private val activity: Activity) {

    val c: Palette = Palette.of(activity)
    val regular: Typeface = Fonts.inter(activity)
    val bold: Typeface = Fonts.inter(activity, Fonts.SEMIBOLD)

    private val density = activity.resources.displayMetrics.density

    fun dp(value: Int): Int = (value * density).toInt()
    fun dpf(value: Float): Float = value * density

    // ---------------------------------------------------------------- page

    /** Puts [column] on screen in a scrolling page, clear of the status and navigation bars. */
    fun page(column: LinearLayout): ScrollView {
        column.orientation = LinearLayout.VERTICAL
        column.setPadding(dp(24), dp(24), dp(24), dp(32))
        val scroll = ScrollView(activity).apply {
            background = null // the dotted page shows through (see applyWindow)
            isVerticalScrollBarEnabled = false
            addView(column)
        }
        screen(scroll, dotted = true)
        return scroll
    }

    /** Puts [root] on screen, full height, clear of the status and navigation bars (onboarding). */
    fun screen(root: View, dotted: Boolean = false) {
        root.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom,
                )
            }
            insets
        }
        activity.setContentView(root)
        applyWindow(dotted)
    }

    /** Background and system bar icons in the theme's colours. */
    private fun applyWindow(dotted: Boolean = false) {
        val w = activity.window
        // App pages get a faint dotted-notebook grid, so they don't look like phone settings.
        w.setBackgroundDrawable(if (dotted) DotGridDrawable(c.bg, c.grid, activity.resources.displayMetrics.density) else ColorDrawable(c.bg))
        @Suppress("DEPRECATION")
        run {
            w.statusBarColor = c.bg
            w.navigationBarColor = c.bg
        }
        barIcons(c.dark)
    }

    /** Light icons on a dark page, dark icons on a light one. */
    fun barIcons(dark: Boolean) {
        val w = activity.window
        val light = !dark
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            w.insetsController?.setSystemBarsAppearance(if (light) mask else 0, mask)
        } else {
            @Suppress("DEPRECATION")
            val flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            @Suppress("DEPRECATION")
            val now = w.decorView.systemUiVisibility
            @Suppress("DEPRECATION")
            w.decorView.systemUiVisibility = if (light) now or flags else now and flags.inv()
        }
    }

    // ---------------------------------------------------------------- text

    fun params(topDp: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(topDp) }

    fun text(
        value: String,
        sizeSp: Float,
        color: Int = c.text,
        topDp: Int = 0,
        bold: Boolean = false,
    ): TextView = TextView(activity).apply {
        text = value
        textSize = sizeSp
        setTextColor(color)
        typeface = if (bold) this@Ui.bold else regular
        if (bold && sizeSp >= 24f) letterSpacing = -0.02f
        setLineSpacing(0f, 1.25f)
        layoutParams = params(topDp)
    }

    /** Small grey capitals above a section: FRICTION, WHEN IT'S FULL. */
    fun label(value: String, topDp: Int): TextView =
        text(value, 12f, c.muted, topDp).apply { letterSpacing = 0.08f }

    fun title(value: String, topDp: Int = 28): TextView =
        text(value, 28f, c.text, topDp, bold = true)

    fun space(heightDp: Int): View = View(activity).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp))
    }

    fun divider(): View = View(activity).apply {
        setBackgroundColor(c.divider)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
    }

    // ---------------------------------------------------------------- controls

    /** The Dot's button: outlined; the theme's dot fills it from the corner when tapped. */
    fun button(
        label: String,
        topDp: Int = 16,
        icon: Int? = null,
        iconAtEnd: Boolean = false,
        onClick: () -> Unit,
    ): DotButton =
        DotButton(activity).apply {
            text = label
            textSize = 15f
            typeface = regular
            setTextColor(c.text)
            fillColor = c.text
            inkColor = c.bg
            cornerRadius = dpf(8f)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setStroke(dp(1), c.text)
                cornerRadius = dpf(8f)
            }
            onTap(onClick)
            layoutParams = params(topDp)
            if (icon != null) setIcon(icon, iconAtEnd)
        }

    /** A radio button in the theme; onPick runs when it becomes selected. */
    fun radio(label: String, checked: Boolean, onPick: () -> Unit): RadioButton =
        RadioButton(activity).apply {
            id = View.generateViewId()
            text = label
            textSize = 15f
            typeface = regular
            setTextColor(c.text)
            // A 20dp ring with a 10dp dot, 14dp from the label, 6dp in from the edge.
            buttonDrawable = ChoiceMark.states(density, radio = true, ink = c.text, tick = c.bg)
            background = null
            setPadding(dp(14), dp(8), dp(12), dp(8))
            layoutParams = RadioGroup.LayoutParams(
                RadioGroup.LayoutParams.WRAP_CONTENT,
                RadioGroup.LayoutParams.WRAP_CONTENT,
            ).apply { marginStart = dp(6) }
            isChecked = checked
            setOnCheckedChangeListener { _, on -> if (on) onPick() }
        }

    fun checkbox(label: String, checked: Boolean, onChange: (Boolean) -> Unit): CheckBox =
        CheckBox(activity).apply {
            text = label
            textSize = 16f
            typeface = regular
            setTextColor(c.text)
            // A round 20dp box: a ring, or filled with a tick in the page colour.
            buttonDrawable = ChoiceMark.states(density, radio = false, ink = c.text, tick = c.bg)
            background = null
            isChecked = checked
            setPadding(dp(16), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { marginStart = dp(8) }
            setOnCheckedChangeListener { _, on -> onChange(on) }
        }

    fun icon(res: Int, sizeDp: Int = 24, tint: Int = c.text): ImageView =
        ImageView(activity).apply {
            setImageResource(res)
            imageTintList = ColorStateList.valueOf(tint)
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

    /** An icon with a 40dp tap area and no outline: Help (26dp icon), theme (24dp). */
    fun iconButton(res: Int, description: String, iconDp: Int = 24, onClick: () -> Unit): ImageView =
        ImageView(activity).apply {
            setImageResource(res)
            imageTintList = ColorStateList.valueOf(c.text)
            val inset = dp((40 - iconDp) / 2)
            setPadding(inset, inset, inset, inset)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            contentDescription = description
            isClickable = true
            isFocusable = true
            val ripple = TypedValue()
            if (activity.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)) {
                setBackgroundResource(ripple.resourceId)
            }
            setOnClickListener { onClick() }
        }

    /** "← Back" at the top of a page. */
    fun backBar(onBack: () -> Unit): LinearLayout =
        LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), dp(12), dp(6))
            addView(icon(R.drawable.ic_arrow_back, 20))
            addView(
                text("Back", 14f).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { marginStart = dp(8) }
                },
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            isClickable = true
            isFocusable = true
            contentDescription = "Back"
            setOnClickListener { onBack() }
        }

    /** A full-width tappable row: label on the left, arrow on the right, divider below. */
    fun row(label: String, onClick: () -> Unit): LinearLayout =
        LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(18), 0, dp(18))
            addView(
                text(label, 16f).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                },
            )
            addView(text("\u2192", 16f, c.muted).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { marginStart = dp(12) }
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            })
            layoutParams = params()
            isClickable = true
            isFocusable = true
            contentDescription = label
            setOnClickListener { onClick() }
        }

    /** An icon and one line of reassurance (the Accessibility dialog). */
    fun iconLine(res: Int, value: String, topDp: Int = 0): LinearLayout =
        LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = params(topDp)
            addView(icon(res, 22).apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(1) })
            addView(
                text(value, 15f).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        .apply { marginStart = dp(14) }
                },
            )
        }

    /** "1   Tap the button below." */
    fun step(number: Int, value: String, topDp: Int = 8): LinearLayout =
        LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = params(topDp)
            addView(
                text("$number", 15f, c.muted).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(28), LinearLayout.LayoutParams.WRAP_CONTENT)
                },
            )
            addView(
                text(value, 15f).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                },
            )
        }

    /** A section title with its icon: Help's three sections. */
    fun iconTitle(res: Int, value: String, topDp: Int): LinearLayout =
        LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = params(topDp)
            addView(icon(res, 22))
            addView(
                text(value, 16f, bold = true).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        .apply { marginStart = dp(12) }
                },
            )
        }

    /** A small outlined pill: "Your phone: Xiaomi · Android 14". */
    fun chip(value: String, topDp: Int): TextView =
        text(value, 13f, c.muted, topDp).apply {
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                setStroke(dp(1), c.muted)
                cornerRadius = dpf(14f)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(topDp) }
        }

    /** Underlined words that do something when tapped. */
    fun link(value: String, topDp: Int, onClick: () -> Unit): TextView =
        text(value, 14f, c.text, topDp).apply {
            paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
            setPadding(0, dp(6), 0, dp(6))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(topDp) }
        }

    // ---------------------------------------------------------------- dialogs

    /**
     * A small dialog in the middle of the screen. The phone's Back button and a tap
     * outside close it, so it needs no Cancel button of its own.
     */
    fun showDialog(
        radiusDp: Float = 12f,
        bottomDp: Int = 24,
        build: (body: LinearLayout, dialog: Dialog) -> Unit,
    ): Dialog {
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(bottomDp))
            background = GradientDrawable().apply {
                setColor(c.surface)
                cornerRadius = dpf(radiusDp)
            }
        }
        build(body, dialog)
        dialog.setContentView(body)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        dialog.window?.let { w ->
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val screenW = activity.resources.displayMetrics.widthPixels
            w.setLayout(min(dp(312), screenW - dp(48)), WindowManager.LayoutParams.WRAP_CONTENT)
            w.setDimAmount(0.6f)
        }
        return dialog
    }

    /**
     * A sheet that slides up from the bottom. With [scrolls], it opens tall and its
     * content scrolls, with a scroll bar that stays visible so you can tell there's more.
     */
    fun showSheet(scrolls: Boolean, build: (body: LinearLayout, dialog: Dialog) -> Unit): Dialog {
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val outer = SheetFrame(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(c.surface)
                val r = dpf(16f)
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
        }
        // The handle: a small bar at the top that says "pull me down". Its strip is
        // tall enough to grab easily; dragging it moves the whole sheet.
        outer.addView(
            LinearLayout(activity).apply {
                gravity = Gravity.CENTER
                contentDescription = "Drag down to close"
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(28))
                addView(
                    View(activity).apply {
                        background = GradientDrawable().apply {
                            setColor(c.muted)
                            cornerRadius = dpf(2f)
                        }
                        alpha = 0.5f
                        layoutParams = LinearLayout.LayoutParams(dp(36), dp(4))
                    },
                )
            },
        )
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(if (scrolls) 32 else 28))
        }
        build(body, dialog)
        if (scrolls) {
            val scroll = ScrollView(activity).apply {
                isVerticalScrollBarEnabled = true
                isScrollbarFadingEnabled = false
                scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setVerticalScrollbarThumbDrawable(
                        GradientDrawable().apply {
                            setColor(c.muted)
                            alpha = 204 // 80%
                            cornerRadius = dpf(2f)
                            setSize(dp(4), dp(40))
                        },
                    )
                    // A faint track behind the thumb, so the full length reads as "there's more".
                    setVerticalScrollbarTrackDrawable(
                        GradientDrawable().apply {
                            setColor(c.muted)
                            alpha = 38 // 15%
                            cornerRadius = dpf(2f)
                            setSize(dp(4), dp(40))
                        },
                    )
                }
                addView(body)
            }
            outer.scroll = scroll
            outer.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        } else {
            outer.addView(body)
        }
        dialog.setContentView(outer)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(true)
        dialog.window?.setWindowAnimations(android.R.style.Animation_InputMethod)
        dialog.show()
        dialog.window?.let { w ->
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            w.setGravity(Gravity.BOTTOM)
            val height = if (scrolls) {
                (activity.resources.displayMetrics.heightPixels * 0.85f).toInt()
            } else {
                WindowManager.LayoutParams.WRAP_CONTENT
            }
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, height)
            w.setDimAmount(DIM)
            // Pulling the sheet down lightens the dim behind it.
            outer.onPull = { pulled -> w.setDimAmount(DIM * (1f - pulled)) }
        }
        outer.onClosed = {
            // It has already slid off by hand, so close without the slide-down animation.
            dialog.window?.setWindowAnimations(0)
            dialog.dismiss()
        }
        return dialog
    }

    private companion object {
        const val DIM = 0.6f
    }
}
