package com.pengxh.controller.app.extensions

import android.content.Context
import android.widget.Toast

fun String.show(context: Context) {
    Toast.makeText(context, this, Toast.LENGTH_SHORT).show()
}

fun String.hexToBytes(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()

fun String.commandName(): String = when (this) {
    "CLOCK_IN" -> "立即打卡"
    "START_TASK" -> "启动任务"
    "STOP_TASK" -> "停止任务"
    "RECYCLE_ON" -> "开启循环"
    "RECYCLE_OFF" -> "暂停循环"
    "SCREEN_OFF" -> "伪装灭屏"
    "SCREEN_ON" -> "退出灭屏"
    "ATTENDANCE_LOG" -> "考勤记录"
    "STATUS" -> "状态查询"
    "SCREENSHOT" -> "屏幕截图"
    "NOTIFY" -> "通知事件"
    else -> this
}