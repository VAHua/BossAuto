package io.github.vahuaer.bosshelper.xposed.helper

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import de.robv.android.xposed.XposedBridge
import java.lang.reflect.Method

/**
 * 职位列表滑动辅助器（暴力版）。
 *
 * BOSS 直聘不同版本的职位列表可能是 RecyclerView、自定义滚动容器或 ViewPager2 内嵌列表，
 * 因此这里采用「多策略 + 可验证 + 触底强刷」的方式：
 *   1. 直接 scrollBy 大步长（默认 0.92 屏，同步生效并校验偏移量）
 *   2. 触底后调用 fling 高速惯性滑动
 *   3. 触底后注入多次高速上滑手势，确保触发「加载更多」
 */
object ScrollHelper {

    private const val TAG = "BOSS Auto Scroll"

    enum class Outcome {
        MOVED,      // 成功向下滚动了一屏
        AT_BOTTOM,  // 已到列表底部，已尝试触发加载更多
        NO_TARGET   // 没找到可滚动容器
    }

    /**
     * 向下滚动职位列表（尽量暴力）。
     */
    fun scrollListDown(root: View, fraction: Float = 0.92f): Outcome {
        val target = findVerticalScrollableView(root)
        if (target == null) {
            XposedBridge.log("$TAG no scrollable container found, fallback to root gesture")
            return if (swipeUp(root, strong = true)) Outcome.MOVED else Outcome.NO_TARGET
        }

        val before = safeOffset(target)
        val dy = (target.height * fraction).toInt().coerceIn(400, 4000)

        // 策略 1：直接大步长滚动（RecyclerView 会同步交给 LayoutManager）
        try {
            target.scrollBy(0, dy)
        } catch (t: Throwable) {
            XposedBridge.log("$TAG scrollBy failed: ${t.message}")
        }

        val after = safeOffset(target)
        if (before != after) {
            XposedBridge.log(
                "$TAG moved: $before -> $after (dy=$dy, h=${target.height}, ${target.javaClass.simpleName})"
            )
            return Outcome.MOVED
        }

        // 已到底：先惯性 fling，再用高速手势强刷，确保触发加载更多
        XposedBridge.log("$TAG at bottom (offset=$after), force trigger load more")
        triggerLoadMore(target)
        swipeUp(root, strong = true)
        return Outcome.AT_BOTTOM
    }

    /**
     * 回到列表顶部（预加载完成后从顶部开始筛选）。
     */
    fun scrollListToTop(root: View): Boolean {
        val target = findVerticalScrollableView(root)
        if (target == null) {
            XposedBridge.log("$TAG scrollListToTop: no scrollable container")
            return false
        }

        // 策略 1：LayoutManager.scrollToPosition(0)
        try {
            val layoutManager = invokeNoArg(target, "getLayoutManager")
            if (layoutManager != null) {
                val method = layoutManager.javaClass.methods.firstOrNull {
                    it.name == "scrollToPosition" &&
                        it.parameterTypes.size == 1 &&
                        it.parameterTypes[0] == Int::class.javaPrimitiveType
                }
                method?.invoke(layoutManager, 0)
            }
        } catch (t: Throwable) {
            XposedBridge.log("$TAG scrollToPosition(lm) failed: ${t.message}")
        }

        // 策略 2：RecyclerView.scrollToPosition(0)
        try {
            val method = target.javaClass.methods.firstOrNull {
                it.name == "scrollToPosition" &&
                    it.parameterTypes.size == 1 &&
                    it.parameterTypes[0] == Int::class.javaPrimitiveType
            }
            method?.invoke(target, 0)
        } catch (t: Throwable) {
            XposedBridge.log("$TAG scrollToPosition(rv) failed: ${t.message}")
        }

        // 策略 3：大步长向上滚动兜底
        try {
            target.scrollBy(0, -Math.abs(target.height * 40))
        } catch (t: Throwable) {
            XposedBridge.log("$TAG scrollBy(-) failed: ${t.message}")
        }

        XposedBridge.log("$TAG scrollListToTop executed, offset=${safeOffset(target)}")
        return true
    }

    private fun invokeNoArg(target: Any, name: String): Any? {
        try {
            var clazz: Class<*>? = target.javaClass
            while (clazz != null) {
                val method = clazz.declaredMethods.firstOrNull {
                    it.name == name && it.parameterTypes.isEmpty()
                }
                if (method != null) {
                    method.isAccessible = true
                    return method.invoke(target)
                }
                clazz = clazz.superclass
            }
        } catch (t: Throwable) {
            // ignore
        }
        return null
    }

    /**
     * 触底强刷：fling + 多次高速上滑
     */
    private fun triggerLoadMore(target: View) {
        try {
            val flingMethod = findFlingMethod(target)
            if (flingMethod != null) {
                flingMethod.invoke(target, 0, 20000)
                flingMethod.invoke(target, 0, 14000)
            }
        } catch (t: Throwable) {
            XposedBridge.log("$TAG fling failed: ${t.message}")
        }

        // 连续两次大幅高速上滑，模拟用户“甩”列表
        repeat(2) {
            swipeUp(target, strong = true, durationMs = 100)
        }
    }

    private var cachedFlingMethod: Method? = null
    private var flingMethodResolved = false

    private fun findFlingMethod(view: View): Method? {
        if (flingMethodResolved) return cachedFlingMethod
        flingMethodResolved = true
        cachedFlingMethod = try {
            view.javaClass.methods.firstOrNull {
                it.name == "fling" &&
                    it.parameterTypes.size == 2 &&
                    it.parameterTypes[0] == Int::class.javaPrimitiveType &&
                    it.parameterTypes[1] == Int::class.javaPrimitiveType
            }
        } catch (t: Throwable) {
            null
        }
        return cachedFlingMethod
    }

    /**
     * 在 View 树中找出面积最大的、可垂直滚动的容器（通常就是职位列表 RecyclerView）
     */
    fun findVerticalScrollableView(root: View?): View? {
        val candidates = mutableListOf<View>()
        collectScrollCandidates(root, candidates)
        if (candidates.isEmpty()) return null
        return candidates.maxByOrNull { it.width.toLong() * it.height.toLong() }
    }

    private fun collectScrollCandidates(view: View?, out: MutableList<View>) {
        if (view == null || view.visibility != View.VISIBLE) return
        if (view.tag == "BOSS_AUTO_M3_OVERLAY") return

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

    private val offsetMethod: Method? by lazy {
        try {
            View::class.java.getDeclaredMethod("computeVerticalScrollOffset").apply { isAccessible = true }
        } catch (t: Throwable) {
            null
        }
    }

    private fun safeOffset(view: View): Int {
        return try {
            (offsetMethod?.invoke(view) as? Int) ?: -1
        } catch (t: Throwable) {
            -1
        }
    }

    /**
     * 注入高速上滑手势（坐标为目标 View 本地坐标）
     */
    private fun swipeUp(view: View, strong: Boolean, durationMs: Int = if (strong) 110 else 200): Boolean {
        return try {
            val w = view.width
            val h = view.height
            if (w <= 0 || h <= 0) return false

            val x = w * 0.5f
            val startY = h * (if (strong) 0.90f else 0.78f)
            val endY = h * (if (strong) 0.06f else 0.22f)
            val downTime = SystemClock.uptimeMillis()

            val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, startY, 0)
            down.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN)
            view.dispatchTouchEvent(down)
            down.recycle()

            val steps = if (strong) 6 else 10
            val stepMs = (durationMs / steps).toLong().coerceAtLeast(8L)
            for (i in 1..steps) {
                val eventTime = downTime + i * stepMs
                val progress = i.toFloat() / steps
                val curY = startY + (endY - startY) * progress
                val move = MotionEvent.obtain(downTime, eventTime, MotionEvent.ACTION_MOVE, x, curY, 0)
                move.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN)
                view.dispatchTouchEvent(move)
                move.recycle()
            }

            val up = MotionEvent.obtain(
                downTime,
                downTime + (steps + 1) * stepMs,
                MotionEvent.ACTION_UP,
                x,
                endY,
                0
            )
            up.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN)
            view.dispatchTouchEvent(up)
            up.recycle()
            true
        } catch (t: Throwable) {
            XposedBridge.log("$TAG swipeUp failed: ${t.message}")
            false
        }
    }
}
