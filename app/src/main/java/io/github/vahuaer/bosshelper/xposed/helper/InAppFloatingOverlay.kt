package io.github.vahuaer.bosshelper.xposed.helper

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.WeakHashMap
import kotlin.math.abs

/**
 * 注入到 BOSS 直聘 Activity 顶层 DecorView 的 Material 3 风格悬浮控制面板。
 * 无需申请 SYSTEM_ALERT_WINDOW 权限即可在 BOSS 直聘界面内拖拽、一键启停、查看实时投递统计。
 */
object InAppFloatingOverlay {
    private const val OVERLAY_TAG = "BOSS_AUTO_M3_OVERLAY"

    private data class OverlayViews(
        val root: LinearLayout,
        val headerRow: LinearLayout,
        val statusDot: View,
        val statusText: TextView,
        val statsText: TextView,
        val subText: TextView,
        val actionBtn: TextView,
        val minimizeBtn: TextView,
        val compactView: TextView
    )

    private val attachedOverlays = WeakHashMap<Activity, OverlayViews>()
    private var lastTranslationX = 0f
    private var lastTranslationY = 0f

    // 最小化状态跨 Activity 保持
    private var minimized = false

    fun attachOrUpdate(
        activity: Activity,
        isRunning: Boolean,
        scanCount: Int,
        successCount: Int,
        skipCount: Int,
        statusHint: String,
        onToggleRunning: (Boolean) -> Unit
    ) {
        activity.runOnUiThread {
            val decorView = activity.window?.decorView as? FrameLayout ?: return@runOnUiThread
            var views = attachedOverlays[activity]

            if (views == null || views.root.parent == null) {
                val existing = decorView.findViewWithTag<View>(OVERLAY_TAG)
                if (existing != null) {
                    decorView.removeView(existing)
                }
                views = createOverlayViews(activity, onToggleRunning)
                val params = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    gravity = Gravity.END or Gravity.CENTER_VERTICAL
                    marginEnd = dp(activity, 12f)
                }
                views.root.translationX = lastTranslationX
                views.root.translationY = lastTranslationY
                decorView.addView(views.root, params)
                attachedOverlays[activity] = views
            }

            updateUI(activity, views, isRunning, scanCount, successCount, skipCount, statusHint, onToggleRunning)
        }
    }

    fun detach(activity: Activity) {
        activity.runOnUiThread {
            val decorView = activity.window?.decorView as? FrameLayout ?: return@runOnUiThread
            val existing = decorView.findViewWithTag<View>(OVERLAY_TAG)
            if (existing != null) {
                decorView.removeView(existing)
            }
            attachedOverlays.remove(activity)
        }
    }

    private fun createOverlayViews(
        activity: Activity,
        onToggleRunning: (Boolean) -> Unit
    ): OverlayViews {
        val root = LinearLayout(activity).apply {
            tag = OVERLAY_TAG
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 14f), dp(activity, 12f), dp(activity, 14f), dp(activity, 12f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(activity, 18f).toFloat()
                setColor(Color.parseColor("#F2142626"))
                setStroke(dp(activity, 1f), Color.parseColor("#4D4CDADA"))
            }
            elevation = dp(activity, 8f).toFloat()
        }

        // 顶部状态栏
        val headerRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val statusDot = View(activity).apply {
            layoutParams = LinearLayout.LayoutParams(dp(activity, 8f), dp(activity, 8f)).apply {
                marginEnd = dp(activity, 6f)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#4CDADA"))
            }
        }

        val statusText = TextView(activity).apply {
            text = "BOSS Auto"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTypeface(typeface, Typeface.BOLD)
        }

        val minimizeBtn = TextView(activity).apply {
            text = "—"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#99E0E3E3"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(activity, 8f), 0, 0, 0)
        }

        headerRow.addView(statusDot)
        headerRow.addView(statusText)
        headerRow.addView(minimizeBtn)

        val statsText = TextView(activity).apply {
            text = "扫描 0 | 投递 0 | 跳过 0"
            setTextColor(Color.parseColor("#CCE8E8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, dp(activity, 6f), 0, dp(activity, 2f))
        }

        val subText = TextView(activity).apply {
            text = "就绪"
            setTextColor(Color.parseColor("#99E0E3E3"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            maxLines = 1
            setPadding(0, 0, 0, dp(activity, 8f))
        }

        val actionBtn = TextView(activity).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(activity, 12f), dp(activity, 6f), dp(activity, 12f), dp(activity, 6f))
        }

        val compactView = TextView(activity).apply {
            text = "B"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#003737"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(typeface, Typeface.BOLD)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(activity, 44f), dp(activity, 44f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#4CDADA"))
            }
        }

        root.addView(headerRow)
        root.addView(statsText)
        root.addView(subText)
        root.addView(actionBtn)
        root.addView(compactView)

        val views = OverlayViews(
            root = root,
            headerRow = headerRow,
            statusDot = statusDot,
            statusText = statusText,
            statsText = statsText,
            subText = subText,
            actionBtn = actionBtn,
            minimizeBtn = minimizeBtn,
            compactView = compactView
        )
        minimizeBtn.setOnClickListener {
            minimized = true
            applyMinimizedState(activity, views)
        }
        compactView.setOnClickListener {
            minimized = false
            applyMinimizedState(activity, views)
        }
        applyMinimizedState(activity, views)

        // 支持手指拖拽悬浮窗
        var downRawX = 0f
        var downRawY = 0f
        var startTransX = 0f
        var startTransY = 0f
        var dragging = false

        root.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startTransX = v.translationX
                    startTransY = v.translationY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        dragging = true
                        v.translationX = startTransX + dx
                        v.translationY = startTransY + dy
                        lastTranslationX = v.translationX
                        lastTranslationY = v.translationY
                    }
                    true
                }
                else -> dragging
            }
        }

        return views
    }

    private fun applyMinimizedState(activity: Activity, views: OverlayViews) {
        val contentVisibility = if (minimized) View.GONE else View.VISIBLE
        views.headerRow.visibility = contentVisibility
        views.statsText.visibility = contentVisibility
        views.subText.visibility = contentVisibility
        views.actionBtn.visibility = contentVisibility
        views.compactView.visibility = if (minimized) View.VISIBLE else View.GONE

        val horizontal = if (minimized) dp(activity, 6f) else dp(activity, 14f)
        val vertical = if (minimized) dp(activity, 6f) else dp(activity, 12f)
        views.root.setPadding(horizontal, vertical, horizontal, vertical)
    }

    private fun updateUI(
        activity: Activity,
        views: OverlayViews,
        isRunning: Boolean,
        scanCount: Int,
        successCount: Int,
        skipCount: Int,
        statusHint: String,
        onToggleRunning: (Boolean) -> Unit
    ) {
        (views.statusDot.background as? GradientDrawable)?.setColor(
            if (isRunning) Color.parseColor("#4CDADA") else Color.parseColor("#FFB4AB")
        )
        views.statusText.text = if (isRunning) "BOSS Auto · 运行中" else "BOSS Auto · 已暂停"
        views.statsText.text = "扫描 $scanCount | 成功 $successCount | 跳过 $skipCount"
        views.subText.text = statusHint

        views.actionBtn.text = if (isRunning) "暂停自动投递" else "开始自动投递"
        views.actionBtn.setTextColor(
            if (isRunning) Color.parseColor("#690005") else Color.parseColor("#003737")
        )
        views.actionBtn.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(activity, 12f).toFloat()
            setColor(
                if (isRunning) Color.parseColor("#FFB4AB") else Color.parseColor("#4CDADA")
            )
        }
        views.actionBtn.setOnClickListener {
            onToggleRunning(!isRunning)
        }

        // 最小化气泡颜色跟随运行状态
        views.compactView.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(
                if (isRunning) Color.parseColor("#4CDADA") else Color.parseColor("#FFB4AB")
            )
        }
        views.compactView.setTextColor(
            if (isRunning) Color.parseColor("#003737") else Color.parseColor("#690005")
        )

        applyMinimizedState(activity, views)
    }

    private fun dp(activity: Activity, value: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            activity.resources.displayMetrics
        ).toInt()
    }
}
