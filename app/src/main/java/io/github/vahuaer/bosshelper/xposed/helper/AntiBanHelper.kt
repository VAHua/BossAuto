package io.github.vahuaer.bosshelper.xposed.helper

import kotlin.random.Random

object AntiBanHelper {
    /**
     * 生成真人随机延迟毫秒数 (带高斯抖动，避免固定间隔被风控识别)
     */
    fun nextRandomDelay(minMs: Long = 2200L, maxMs: Long = 4800L): Long {
        val safeMin = minMs.coerceAtLeast(800L)
        val safeMax = maxMs.coerceAtLeast(safeMin + 500L)
        val base = Random.nextLong(safeMin, safeMax)
        val jitter = Random.nextLong(-200L, 350L)
        return (base + jitter).coerceAtLeast(600L)
    }
}
