package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.example.data.preferences.UserPreferences
import com.example.utils.SpeedFormatter
import kotlin.math.roundToInt

class StatusBarOverlayManager(
  private val context: Context,
  private val onFloatingPositionChanged: (Int, Int) -> Unit,
) {
  private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

  private var statusBarView: LinearLayout? = null
  private var statusBarDot: View? = null
  private var statusBarText: TextView? = null
  private var statusBarParams: WindowManager.LayoutParams? = null

  private var floatingView: LinearLayout? = null
  private var floatingDot: View? = null
  private var floatingText: TextView? = null
  private var floatingParams: WindowManager.LayoutParams? = null

  fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

  fun update(
    totalBytesPerSec: Double,
    downBytesPerSec: Double,
    upBytesPerSec: Double,
    prefs: UserPreferences,
    isActive: Boolean,
  ) {
    if (!isActive || !canDrawOverlays()) {
      removeAll()
      return
    }

    if (prefs.statusBarIndicatorEnabled) {
      showOrUpdateStatusBarIndicator(totalBytesPerSec, prefs)
    } else {
      removeStatusBarIndicator()
    }

    if (prefs.floatingOverlayEnabled) {
      showOrUpdateFloatingOverlay(totalBytesPerSec, downBytesPerSec, upBytesPerSec, prefs)
    } else {
      removeFloatingOverlay()
    }
  }

  private fun showOrUpdateStatusBarIndicator(totalBytesPerSec: Double, prefs: UserPreferences) {
    val speedStr = SpeedFormatter.formatSpeed(totalBytesPerSec, prefs.speedUnit).fullText
    if (statusBarView == null) {
      createStatusBarView(prefs)
    }
    statusBarDot?.background = makeDotDrawable(prefs.indicatorColorInt)
    statusBarText?.apply {
      text = speedStr
      setTextColor(prefs.indicatorColorInt)
    }
    statusBarParams?.let { params ->
      val desiredX = computeStatusBarXOffsetPx(prefs.statusBarOffsetDp)
      if (params.x != desiredX) {
        params.x = desiredX
        try {
          windowManager.updateViewLayout(statusBarView, params)
        } catch (_: Exception) {}
      }
    }
  }

  private fun createStatusBarView(prefs: UserPreferences) {
    val density = context.resources.displayMetrics.density
    val container =
      LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(
          (6 * density).roundToInt(),
          (2 * density).roundToInt(),
          (6 * density).roundToInt(),
          (2 * density).roundToInt(),
        )
        background =
          GradientDrawable().apply {
            setColor(0xB80D1012.toInt())
            cornerRadius = 10 * density
          }
      }

    val dotSize = (5 * density).roundToInt()
    val dot =
      View(context).apply {
        layoutParams =
          LinearLayout.LayoutParams(dotSize, dotSize).apply {
            marginEnd = (4 * density).roundToInt()
          }
        background = makeDotDrawable(prefs.indicatorColorInt)
      }

    val textView =
      TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        fontFeatureSettings = "tnum"
        setTextColor(prefs.indicatorColorInt)
        maxLines = 1
        setShadowLayer(2f, 0f, 1f, 0xCC000000.toInt())
      }

    container.addView(dot)
    container.addView(textView)

    val statusBarHeight = getStatusBarHeightPx()
    val pillHeight = (20 * density).roundToInt()
    val topY = ((statusBarHeight - pillHeight) / 2).coerceAtLeast((4 * density).roundToInt())

    val type =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
      }

    val params =
      WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          type,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.START
          x = computeStatusBarXOffsetPx(prefs.statusBarOffsetDp)
          y = topY
        }

    try {
      windowManager.addView(container, params)
      statusBarView = container
      statusBarDot = dot
      statusBarText = textView
      statusBarParams = params
    } catch (_: Exception) {
      statusBarView = null
    }
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun showOrUpdateFloatingOverlay(
    totalBytesPerSec: Double,
    downBytesPerSec: Double,
    upBytesPerSec: Double,
    prefs: UserPreferences,
  ) {
    val totalStr = SpeedFormatter.formatSpeed(totalBytesPerSec, prefs.speedUnit).fullText
    val downStr = SpeedFormatter.formatSpeed(downBytesPerSec, prefs.speedUnit).fullText
    val upStr = SpeedFormatter.formatSpeed(upBytesPerSec, prefs.speedUnit).fullText

    if (floatingView == null) {
      createFloatingView(prefs)
    }

    floatingDot?.background = makeDotDrawable(prefs.indicatorColorInt)
    floatingText?.apply {
      text = "$totalStr  ↓$downStr  ↑$upStr"
      setTextColor(Color.parseColor("#F3F5F7"))
    }
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun createFloatingView(prefs: UserPreferences) {
    val density = context.resources.displayMetrics.density
    val container =
      LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(
          (10 * density).roundToInt(),
          (6 * density).roundToInt(),
          (10 * density).roundToInt(),
          (6 * density).roundToInt(),
        )
        background =
          GradientDrawable().apply {
            setColor(0xE615191C.toInt())
            cornerRadius = 18 * density
            setStroke((1 * density).roundToInt(), 0xFF2B3137.toInt())
          }
        elevation = 6 * density
      }

    val dotSize = (6 * density).roundToInt()
    val dot =
      View(context).apply {
        layoutParams =
          LinearLayout.LayoutParams(dotSize, dotSize).apply {
            marginEnd = (6 * density).roundToInt()
          }
        background = makeDotDrawable(prefs.indicatorColorInt)
      }

    val textView =
      TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
        setTextColor(0xFFF3F5F7.toInt())
        maxLines = 1
      }

    container.addView(dot)
    container.addView(textView)

    val type =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
      }

    val params =
      WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          type,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.START
          x = prefs.floatingOverlayX
          y = prefs.floatingOverlayY
        }

    container.setOnTouchListener(
      object : View.OnTouchListener {
        private var initialX = 0
        private var initialY = 0
        private var touchX = 0f
        private var touchY = 0f

        override fun onTouch(v: View, event: MotionEvent): Boolean {
          when (event.action) {
            MotionEvent.ACTION_DOWN -> {
              initialX = params.x
              initialY = params.y
              touchX = event.rawX
              touchY = event.rawY
              return true
            }
            MotionEvent.ACTION_MOVE -> {
              params.x = initialX + (event.rawX - touchX).roundToInt()
              params.y = initialY + (event.rawY - touchY).roundToInt()
              try {
                windowManager.updateViewLayout(container, params)
              } catch (_: Exception) {}
              return true
            }
            MotionEvent.ACTION_UP -> {
              onFloatingPositionChanged(params.x, params.y)
              return true
            }
          }
          return false
        }
      }
    )

    try {
      windowManager.addView(container, params)
      floatingView = container
      floatingDot = dot
      floatingText = textView
      floatingParams = params
    } catch (_: Exception) {
      floatingView = null
    }
  }

  private fun computeStatusBarXOffsetPx(userOffsetDp: Int): Int {
    val density = context.resources.displayMetrics.density
    // Default position: right next to the Android status bar clock (~66dp from start)
    var basePx = (68 * density).roundToInt()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      try {
        val insets = windowManager.currentWindowMetrics.windowInsets
        val cutout = insets.getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout())
        val displayCutout = insets.displayCutout
        if (displayCutout != null) {
          val screenWidth = windowManager.currentWindowMetrics.bounds.width()
          val leftRect =
            displayCutout.boundingRects.firstOrNull { rect ->
              rect.top < getStatusBarHeightPx() && rect.left < screenWidth / 3
            }
          if (leftRect != null) {
            // Avoid overlapping a left punch-hole camera cutout
            basePx = maxOf(basePx, leftRect.right + (8 * density).roundToInt())
          }
          if (cutout.left > 0) {
            basePx = maxOf(basePx, cutout.left + (64 * density).roundToInt())
          }
        }
      } catch (_: Exception) {}
    }

    return (basePx + (userOffsetDp * density).roundToInt()).coerceAtLeast(0)
  }

  private fun getStatusBarHeightPx(): Int {
    val resourceId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
    return if (resourceId > 0) {
      context.resources.getDimensionPixelSize(resourceId)
    } else {
      (28 * context.resources.displayMetrics.density).roundToInt()
    }
  }

  private fun makeDotDrawable(colorInt: Int): GradientDrawable {
    return GradientDrawable().apply {
      shape = GradientDrawable.OVAL
      setColor(colorInt)
    }
  }

  fun removeStatusBarIndicator() {
    statusBarView?.let {
      try {
        windowManager.removeView(it)
      } catch (_: Exception) {}
    }
    statusBarView = null
    statusBarDot = null
    statusBarText = null
    statusBarParams = null
  }

  fun removeFloatingOverlay() {
    floatingView?.let {
      try {
        windowManager.removeView(it)
      } catch (_: Exception) {}
    }
    floatingView = null
    floatingDot = null
    floatingText = null
    floatingParams = null
  }

  fun removeAll() {
    removeStatusBarIndicator()
    removeFloatingOverlay()
  }
}
