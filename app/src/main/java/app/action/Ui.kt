package app.action

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/** Small helpers to build screens in code (no layout XML, no extra libraries). */
object Ui {
    fun dark(ctx: Context): Boolean =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun fg(ctx: Context) = if (dark(ctx)) Color.WHITE else 0xFF1C1C1E.toInt()
    fun muted(ctx: Context) = if (dark(ctx)) 0xFFAEAEB2.toInt() else 0xFF6C6C70.toInt()
    fun cardBg(ctx: Context) = if (dark(ctx)) 0xFF2C2C2E.toInt() else 0xFFF2F2F7.toInt()
    fun sheetBg(ctx: Context) = if (dark(ctx)) 0xFF1C1C1E.toInt() else Color.WHITE

    fun dp(ctx: Context, v: Float): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun rounded(color: Int, radius: Float, stroke: Int? = null, strokeWidth: Int = 0) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
        if (stroke != null) setStroke(strokeWidth, stroke)
    }

    fun vbox(ctx: Context, padDp: Float = 0f): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        val p = dp(ctx, padDp)
        setPadding(p, p, p, p)
    }

    fun hbox(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    fun text(ctx: Context, s: CharSequence, sp: Float = 15f, bold: Boolean = false, color: Int? = null): TextView = TextView(ctx).apply {
        text = s
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(color ?: fg(ctx))
        if (bold) typeface = Typeface.DEFAULT_BOLD
        setLineSpacing(0f, 1.15f)
    }

    fun card(ctx: Context): LinearLayout = vbox(ctx, 16f).apply {
        background = rounded(cardBg(ctx), dp(ctx, 16f).toFloat())
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(ctx, 12f)
        }
    }

    fun chip(ctx: Context, label: String, onClick: () -> Unit): TextView = TextView(ctx).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        gravity = Gravity.CENTER
        setPadding(dp(ctx, 14f), dp(ctx, 8f), dp(ctx, 14f), dp(ctx, 8f))
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(ctx, 6f) }
    }

    fun setChip(ctx: Context, v: TextView, on: Boolean) {
        v.background = rounded(if (on) ORANGE else cardBg(ctx), dp(ctx, 18f).toFloat())
        v.setTextColor(if (on) Color.WHITE else fg(ctx))
        v.typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    fun gap(ctx: Context, hDp: Float): View = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(ctx, hDp))
    }

    fun matchWidth(v: View, topDp: Float = 0f): View {
        v.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(v.context, topDp)
        }
        return v
    }
}
