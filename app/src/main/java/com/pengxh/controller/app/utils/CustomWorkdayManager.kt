package com.pengxh.controller.app.utils

import java.time.DayOfWeek
import kotlin.text.orEmpty

object CustomWorkdayManager {
    private val dayNameMap = mapOf(
        DayOfWeek.MONDAY to "周一",
        DayOfWeek.TUESDAY to "周二",
        DayOfWeek.WEDNESDAY to "周三",
        DayOfWeek.THURSDAY to "周四",
        DayOfWeek.FRIDAY to "周五",
        DayOfWeek.SATURDAY to "周六",
        DayOfWeek.SUNDAY to "周日"
    )

    fun getDayLabel(dayOfWeek: DayOfWeek): String {
        return dayNameMap[dayOfWeek].orEmpty()
    }
}
