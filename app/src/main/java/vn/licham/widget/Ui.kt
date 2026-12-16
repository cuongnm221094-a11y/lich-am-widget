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

object Pal {
    val BG = Color.parseColor("#0B1120")
    val CARD = Color.parseColor("#131C31")
    val FIELD = Color.parseColor("#1E293B")
    val BORDER = Color.parseColor("#2A3A57")
    val TEXT = Color.parseColor("#F1F5F9")
    val SUB = Color.parseColor("#94A3B8")
    val ACCENT = Color.parseColor("#38BDF8")
    val AMBER = Color.parseColor("#FBBF24")
    val RED = Color.parseColor("#F87171")
    val GREEN = Color.parseColor("#34D399")
    val INDIGO = Color.parseColor("#6366F1")
}

class DarkAdapter(ctx: Context, items: List<String>) :
    ArrayAdapter<String>(ctx, android.R.layout.simple_spinner_item, items) {

    init {
        setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
    }

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val tv = super.getView(position, convertView, parent) as TextView
        tv.setTextColor(Pal.TEXT)
        tv.textSize = 14f
        return tv
    }

    override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
        val tv = super.getDropDownView(position, convertView, parent) as TextView
        tv.setBackgroundColor(Pal.FIELD)
        tv.setTextColor(Pal.TEXT)
        tv.textSize = 14f
        val p = (12 * context.resources.displayMetrics.density).toInt()
        tv.setPadding(p, p, p, p)
        return tv
    }
}

class Ui(val ctx: Context) {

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
            background = rect(Pal.CARD, 16, Pal.BORDER, 1)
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
        color: Int = Pal.TEXT,
        bold: Boolean = false
    ): TextView = TextView(ctx).apply {
        this.text = text
        textSize = sp
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    fun input(hintText: String, number: Boolean = false, decimal: Boolean = false): EditText = EditText(ctx).apply {
        hint = hintText
        setHintTextColor(Pal.SUB)
        setTextColor(Pal.TEXT)
        textSize = 14f
        background = rect(Pal.FIELD, 10, Pal.BORDER, 1)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        inputType = when {
            decimal -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
            number -> InputType.TYPE_CLASS_NUMBER
            else -> InputType.TYPE_CLASS_TEXT
        }
    }

    fun btn(label: String, bg: Int = Pal.INDIGO, fg: Int = Color.WHITE, onClick: () -> Unit): Button =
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
        setTextColor(Pal.TEXT)
        textSize = 13.5f
        setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
    }

    fun spinner(items: List<String>): Spinner = Spinner(ctx).apply {
        adapter = DarkAdapter(ctx, items)
        background = rect(Pal.FIELD, 10, Pal.BORDER, 1)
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
