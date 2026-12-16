package com.pengxh.controller.app.extensions

import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.view.View

/**
 * 给 View 包裹一层 RippleDrawable
 * @param this 目标控件
 * @param color 涟漪颜色 ColorStateList
 */
fun View.addRipple(color: ColorStateList) {
    val originalBg = background ?: return
    val ripple = RippleDrawable(color, originalBg, null)
    background = ripple
}