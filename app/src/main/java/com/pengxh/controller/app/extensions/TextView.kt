package com.pengxh.controller.app.extensions

import android.content.res.ColorStateList
import android.widget.TextView
import androidx.core.widget.TextViewCompat
import com.pengxh.controller.app.R

/**
 * 状态胶囊：浅色底 + 同色圆点 + 深色文字（对应原型 .pill）。
 * 背景色取状态软色，文字与圆点取状态主色。
 */
fun TextView.bindStatePill(state: String) {
    val background = context.statePillBackground(state)
    val foreground = context.stateColor(state)
    backgroundTintList = ColorStateList.valueOf(background)
    setTextColor(foreground)
    setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.dot_state, 0, 0, 0)
    compoundDrawablePadding = resources.getDimensionPixelSize(R.dimen.margin_half)
    TextViewCompat.setCompoundDrawableTintList(this, ColorStateList.valueOf(foreground))
}

/**
 * 状态圆点 + 文字（对应原型 .link-status / .cmd-state-dot）：只有圆点，无胶囊底。
 */
fun TextView.bindStateDot(state: String) {
    val foreground = context.stateColor(state)
    setTextColor(foreground)
    setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.dot_state, 0, 0, 0)
    compoundDrawablePadding = resources.getDimensionPixelSize(R.dimen.margin_half)
    TextViewCompat.setCompoundDrawableTintList(this, ColorStateList.valueOf(foreground))
}
