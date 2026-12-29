package vn.licham.widget

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

data class ThemeColors(
    val isDark: Boolean,
    val bg: Int,
    val card: Int,
    val field: Int,
    val border: Int,
    val text: Int,
    val sub: Int,
    val accent: Int,
    val amber: Int,
    val amberSoft: Int,
    val red: Int,
    val redSoft: Int,
    val green: Int,
    val greenSoft: Int,
    val indigo: Int,
    val indigoSoft: Int
)

object Pal {
    val DARK = ThemeColors(
        isDark = true,
        bg = Color.parseColor("#0B1120"),
        card = Color.parseColor("#131C31"),
        field = Color.parseColor("#1E293B"),
        border = Color.parseColor("#2A3A57"),
        text = Color.parseColor("#F1F5F9"),
        sub = Color.parseColor("#94A3B8"),
        accent = Color.parseColor("#38BDF8"),
        amber = Color.parseColor("#FBBF24"),
        amberSoft = Color.parseColor("#2E2412"),
        red = Color.parseColor("#F87171"),
        redSoft = Color.parseColor("#35171C"),
        green = Color.parseColor("#34D399"),
        greenSoft = Color.parseColor("#0F2D24"),
        indigo = Color.parseColor("#6366F1"),
        indigoSoft = Color.parseColor("#1E2248")
    )

    val LIGHT = ThemeColors(
        isDark = false,
        bg = Color.parseColor("#F1F5F9"),
        card = Color.parseColor("#FFFFFF"),
        field = Color.parseColor("#F8FAFC"),
        border = Color.parseColor("#CBD5E1"),
        text = Color.parseColor("#0F172A"),
        sub = Color.parseColor("#475569"),
        accent = Color.parseColor("#0284C7"),
        amber = Color.parseColor("#B45309"),
        amberSoft = Color.parseColor("#FEF3C7"),
        red = Color.parseColor("#DC2626"),
        redSoft = Color.parseColor("#FEE2E2"),
        green = Color.parseColor("#059669"),
        greenSoft = Color.parseColor("#D1FAE5"),
        indigo = Color.parseColor("#4F46E5"),
        indigoSoft = Color.parseColor("#E0E7FF")
    )

    fun of(ctx: Context): ThemeColors = if (Prefs.isDarkApp(ctx)) DARK else LIGHT
}

class ThemedAdapter(ctx: Context, private val c: ThemeColors, items: List<String>) :
    ArrayAdapter<String>(ctx, android.R.layout.simple_spinner_item, items) {

    init {
        setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
    }

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val tv = super.getView(position, convertView, parent) as TextView
        tv.setTextColor(c.text)
        tv.textSize = 14f
        return tv
    }

    override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
        val tv = super.getDropDownView(position, convertView, parent) as TextView
        tv.setBackgroundColor(c.card)
        tv.setTextColor(c.text)
        tv.textSize = 14f
        val p = (12 * context.resources.displayMetrics.density).toInt()
        tv.setPadding(p, p, p, p)
        return tv
    }
}

class Ui(val ctx: Context) {

    val c: ThemeColors = Pal.of(ctx)

    fun dp(v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun rect(fill: Int, radiusDp: Int = 14, strokeColor: Int = 0, strokeDp: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeColor != 0 && strokeDp > 0) {
                setStroke(dp(strokeDp), strokeColor)
            }
        }

    fun col(): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
    }

    fun row(): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    fun card(parent: LinearLayout): LinearLayout {
        val box = col().apply {
            background = rect(c.card, 16, c.border, 1)
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) }
        parent.addView(box, lp)
        return box
    }

    fun tv(
        text: CharSequence,
        sp: Float = 14f,
        color: Int = c.text,
        bold: Boolean = false
    ): TextView = TextView(ctx).apply {
        this.text = text
        textSize = sp
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    fun pill(text: CharSequence, bg: Int, fg: Int, sp: Float = 11.5f): TextView =
        tv(text, sp, fg, bold = true).apply {
            background = rect(bg, 10)
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }

    fun input(hintText: String, number: Boolean = false, decimal: Boolean = false): EditText = EditText(ctx).apply {
        hint = hintText
        setHintTextColor(c.sub)
        setTextColor(c.text)
        textSize = 14f
        background = rect(c.field, 10, c.border, 1)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        inputType = when {
            decimal -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
            number -> InputType.TYPE_CLASS_NUMBER
            else -> InputType.TYPE_CLASS_TEXT
        }
    }

    fun btn(label: String, bg: Int = c.indigo, fg: Int = Color.WHITE, onClick: () -> Unit): Button =
        Button(ctx).apply {
            text = label
            isAllCaps = false
            textSize = 13f
            setTextColor(fg)
            setTypeface(typeface, Typeface.BOLD)
            background = rect(bg, 10)
            stateListAnimator = null
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { onClick() }
        }

    fun check(label: String, checked: Boolean, onChange: (Boolean) -> Unit): CheckBox = CheckBox(ctx).apply {
        text = label
        isChecked = checked
        setTextColor(c.text)
        textSize = 13.5f
        setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
    }

    fun spinner(items: List<String>): Spinner = Spinner(ctx).apply {
        adapter = ThemedAdapter(ctx, c, items)
        background = rect(c.field, 10, c.border, 1)
        setPadding(dp(10), dp(6), dp(10), dp(6))
    }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    fun lpMatch(topDp: Int = 0, bottomDp: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(topDp)
            bottomMargin = dp(bottomDp)
        }

    fun lpWeight(weight: Float = 1f, rightDp: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight).apply {
            rightMargin = dp(rightDp)
        }
}
