package com.pengxh.controller.app.extensions

import android.content.Context
import android.content.Intent
import com.pengxh.controller.app.R

fun Context.stateColor(state: String): Int {
    val colorRes = when (state) {
        "SUCCESS" -> R.color.success_color
        "FAILED", "DENIED" -> R.color.failure_color
        "ACKED", "RUNNING", "发送中" -> R.color.theme_color
        else -> R.color.text_secondary_color
    }
    return getColor(colorRes)
}

/**
 * 状态胶囊底色（浅色），与 [stateColor] 配套。
 */
fun Context.statePillBackground(state: String): Int {
    val colorRes = when (state) {
        "SUCCESS" -> R.color.success_soft_color
        "FAILED", "DENIED" -> R.color.failure_soft_color
        "ACKED", "RUNNING", "发送中" -> R.color.theme_soft_color
        else -> R.color.back_ground_color
    }
    return getColor(colorRes)
}