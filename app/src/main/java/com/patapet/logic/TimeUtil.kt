package com.patapet.logic

import java.util.Calendar

// 날짜/시간 계산
object TimeUtil {
    // 키운 날짜 (입양한 날 = 1일차)
    fun dayNumber(adoptedAt: Long, now: Long = System.currentTimeMillis()): Int {
        val diff = startOfDay(now) - startOfDay(adoptedAt)
        return Math.round(diff / (24.0 * 60 * 60 * 1000)).toInt() + 1
    }

    // 낮인지 (06~18시)
    fun isDay(now: Long = System.currentTimeMillis()): Boolean {
        val h = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return h in 6..17
    }

    private fun startOfDay(t: Long): Long = Calendar.getInstance().apply {
        timeInMillis = t
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
