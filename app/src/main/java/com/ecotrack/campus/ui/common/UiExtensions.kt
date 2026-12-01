package com.ecotrack.campus.ui.common

import android.content.Context
import android.content.res.ColorStateList
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.ecotrack.campus.R
import com.ecotrack.campus.model.Challenge

/** "Kartikey Agrawal" -> "KA", "Sneha" -> "S". */
fun initialsOf(name: String): String =
    name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }

/** Pads a view by the status/navigation bar (and keyboard) insets. Needed for edge-to-edge on Android 15. */
fun View.applySystemBarInsets(top: Boolean = true, bottom: Boolean = true) {
    val start = paddingTop
    val end = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
        v.updatePadding(
            top = if (top) start + bars.top else start,
            bottom = if (bottom) end + bars.bottom else end,
        )
        insets
    }
}

/** Colours the category pill on a challenge card. */
fun TextView.bindCategory(category: String) {
    val (fg, bg) = when (category) {
        Challenge.CATEGORY_HEALTH -> R.color.cat_health_fg to R.color.cat_health_bg
        Challenge.CATEGORY_COMMUNITY -> R.color.cat_community_fg to R.color.cat_community_bg
        else -> R.color.cat_green_fg to R.color.cat_green_bg
    }
    text = category
    setTextColor(ContextCompat.getColor(context, fg))
    backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, bg))
}

fun Context.colorList(colorRes: Int): ColorStateList =
    ColorStateList.valueOf(ContextCompat.getColor(this, colorRes))
