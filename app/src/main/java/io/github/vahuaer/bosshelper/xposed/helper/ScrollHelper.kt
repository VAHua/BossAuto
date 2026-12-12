package io.github.vahuaer.bosshelper.xposed.helper

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import de.robv.android.xposed.XposedBridge

/**
 * 职位列表滑动辅助器。
 * BOSS 直聘不同版本的职位列表可能是 RecyclerView、自定义滚动容器或 ViewPager2 内嵌列表，
 * 因此这里采用「多策略 + 可验证」的方式：
 *   1. 直接 scrollBy（同步生效，可验证偏移量是否变化）
 *   2. smoothScrollBy 反射调用
 *   3. 注入真实手指上滑触摸事件（最通用，任何自定义容器都能滚动）
 */
object ScrollHelper {

    private const val TAG = "BOSS Auto Scroll"

    /**
     * 向下滚动职位列表。
     * @return true 表示已成功滚动（或已触达底部无法再滚，需要等待新数据）
     */
    fun scrollListDown(root: View, fraction: Float = 0.62f): Boolean {
        val target = findVerticalScrollableView(root)
        val scrollHeight = target?.height ?: root.height
        val dy = (scrollHeight * fraction).toInt().coerceIn(320, 2600)

        if (target != null) {
            val beforeOffset = safeOffset(target)

            // 策略 1：直接 scrollBy，RecyclerView 会同步调用 LayoutManager 滚动
            try {
                target.scrollBy(0, dy)
            } catch (t: Throwable) {
                XposedBridge.log("$TAG scrollBy failed: ${t.message}")
            }
            val afterOffset = safeOffset(target)
            if (afterOffset != beforeOffset) {
                return true
            }

            // 策略 2：反射调用 smoothScrollBy
            try {
                val method = target.javaClass.methods.firstOrNull {
                    it.name == "smoothScrollBy" && it.parameterTypes.size == 2 &&
                        it.parameterTypes[0] == Int::class.javaPrimitiveType &&
                        it.parameterTypes[1] == Int::class.javaPrimitiveType
                }
                if (method != null) {
                    method.invoke(target, 0, dy)
                    return true
                }
            } catch (t: Throwable) {
                XposedBridge.log("$TAG smoothScrollBy failed: ${t.message}")
            }
        }

        // 策略 3：向真身容器注入手势（成功率最高）
        val gestureTarget = target ?: root
        if (injectSwipeUp(gestureTarget)) {
            return true
        }
        if (gestureTarget !== root && injectSwipeUp(root)) {
            return true
        }
        return false
    }

    /**
     * 在 View 树中找出面积最大的、可垂直滚动的容器（通常就是职位列表 RecyclerView）
     */
    fun findVerticalScrollableView(root: View?): View? {
        val candidates = mutableListOf<View>()
        collectScrollCandidates(root, candidates)
        if (candidates.isEmpty()) return null
        // 面积最大的优先（避免命中卡片里的小型横向列表或局部滚动区）
        return candidates.maxByOrNull { it.width.toLong() * it.height.toLong() }
    }

    private fun collectScrollCandidates(view: View?, out: MutableList<View>) {
        if (view == null || view.visibility != View.VISIBLE) return
        if (view.tag == "BOSS_AUTO_M3_OVERLAY") return
        if (view.width <= 0 || view.height <= 0) {
            // 仍要往下找，尺寸未测量完的父容器里可能已有子列表
        }

        // canScrollVertically 是 public API，可用于判断容器是否可垂直滚动
        val canScrollVertically = try {
            (view.canScrollVertically(1) || view.canScrollVertically(-1)) && view.height > 200
        } catch (t: Throwable) {
            false
        }

        if (canScrollVertically) {
            out.add(view)
        }

        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                collectScrollCandidates(view.getChildAt(i), out)
            }
        }
    }

    /**
     * computeVerticalScrollOffset 在 View 中是 protected，需要通过反射读取
     */
    private fun safeOffset(view: View): Int {
        return try {
            val method = View::class.java.getDeclaredMethod("computeVerticalScrollOffset")
            method.isAccessible = true
            (method.invoke(view) as? Int) ?: -1
        } catch (t: Throwable) {
            -1
        }
    }

    /**
     * 向目标 View 注入一段模拟手指上滑的 MotionEvent 序列。
     * 坐标使用目标 View 的本地坐标系。
     */
    private fun injectSwipeUp(target: View): Boolean {
        return try {
            val w = target.width
            val h = target.height
            if (w <= 0 || h <= 0) return false

            val x = w * 0.5f
            val startY = h * 0.78f
            val endY = h * 0.20f
            val downTime = SystemClock.uptimeMillis()

            val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, startY, 0)
            down.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN)
            target.dispatchTouchEvent(down)
            down.recycle()

            val steps = 12
            for (i in 1..steps) {
                val t = downTime + i * 16L
                val progress = i.toFloat() / steps
                val curY = startY + (endY - startY) * progress
                val move = MotionEvent.obtain(downTime, t, MotionEvent.ACTION_MOVE, x, curY, 0)
                move.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN)
                target.dispatchTouchEvent(move)
                move.recycle()
            }

            val up = MotionEvent.obtain(
                downTime,
                downTime + (steps + 1) * 16L,
                MotionEvent.ACTION_UP,
                x,
                endY,
                0
            )
            up.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN)
            target.dispatchTouchEvent(up)
            up.recycle()
            true
        } catch (t: Throwable) {
            XposedBridge.log("$TAG injectSwipeUp failed: ${t.message}")
            false
        }
    }
}
